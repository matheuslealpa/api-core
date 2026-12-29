package io.github.matheuslealpa.apicore.summary;

import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import io.github.matheuslealpa.apicore.jpa.SummaryResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import org.jspecify.annotations.Nullable;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ClassUtils;

/**
 * Computes counts, sums, averages, minimums and maximums over the entities matching a {@code Specification}.
 * Everything runs in the database: one query for the totals and one for each {@code groupBy} field.
 *
 * <p>Checks that the fields support the operation, not that the client may read them: that is done by
 * {@link Summary} when the {@link SummaryRequest} comes from a controller parameter.
 *
 * <pre>{@code
 * @GetMapping("/stats")
 * SummaryResponse stats(Specification<Product> filter, @Summary(sum = "price") SummaryRequest request) {
 *     return executor.summarize(Product.class, filter, request);
 * }
 * }</pre>
 */
public class SummaryExecutor {

    private final EntityManager entityManager;

    private final int maxGroups;

    /**
     * @param maxGroups most groups a {@code groupBy} field may have; above it, the request is rejected
     */
    public SummaryExecutor(EntityManager entityManager, int maxGroups) {
        this.entityManager = entityManager;
        this.maxGroups = maxGroups;
    }

    /**
     * @throws InvalidSummaryException if a field does not exist, does not support the operation or has too many
     *                                 groups (400)
     */
    @Transactional(readOnly = true)
    public <T> SummaryResponse summarize(Class<T> entityType, Specification<T> specification, SummaryRequest request) {
        ManagedType<T> type = entityManager.getMetamodel().managedType(entityType);
        request.groupBy().forEach(field -> check(type, field, "groupBy", javaType -> true));
        request.sum().forEach(field -> check(type, field, "sum", SummaryExecutor::isNumeric));
        request.avg().forEach(field -> check(type, field, "avg", SummaryExecutor::isNumeric));
        request.min().forEach(field -> check(type, field, "min", SummaryExecutor::isOrdered));
        request.max().forEach(field -> check(type, field, "max", SummaryExecutor::isOrdered));

        Tuple totals = totals(entityType, specification, request);
        int index = 0;
        long total = totals.get(index++, Long.class);
        Map<String, Number> sum = new LinkedHashMap<>();
        for (String field : request.sum()) {
            Number value = (Number) totals.get(index++);
            sum.put(field, value == null ? 0 : value);
        }
        Map<String, @Nullable Number> avg = new LinkedHashMap<>();
        for (String field : request.avg()) {
            avg.put(field, (Number) totals.get(index++));
        }
        Map<String, @Nullable Object> min = new LinkedHashMap<>();
        for (String field : request.min()) {
            min.put(field, totals.get(index++));
        }
        Map<String, @Nullable Object> max = new LinkedHashMap<>();
        for (String field : request.max()) {
            max.put(field, totals.get(index++));
        }
        Map<String, Map<String, Long>> groups = new LinkedHashMap<>();
        for (String field : request.groupBy()) {
            groups.put(field, groups(entityType, specification, field));
        }
        return new SummaryResponse(total, groups, sum, avg, min, max);
    }

    @SuppressWarnings("unchecked")
    private <T> Tuple totals(Class<T> entityType, Specification<T> specification, SummaryRequest request) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = builder.createTupleQuery();
        Root<T> root = matching(entityType, specification, query, builder);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(builder.count(root));
        request.sum().forEach(field -> selections.add(sum(builder, root.get(field))));
        request.avg().forEach(field -> selections.add(builder.avg(root.<Number>get(field))));
        request.min().forEach(field -> selections.add(builder.least((Expression<String>) (Expression<?>) root.get(field))));
        request.max().forEach(field -> selections.add(builder.greatest((Expression<String>) (Expression<?>) root.get(field))));
        query.multiselect(selections);
        return entityManager.createQuery(query).getSingleResult();
    }

    // Criteria types a sum like its field, so adding up an int column would overflow.
    @SuppressWarnings("unchecked")
    private static Expression<? extends Number> sum(CriteriaBuilder builder, Path<?> path) {
        Class<?> type = ClassUtils.resolvePrimitiveIfNecessary(path.getJavaType());
        if (type == Integer.class || type == Short.class || type == Byte.class) {
            return builder.sumAsLong((Expression<Integer>) path);
        }
        if (type == Float.class) {
            return builder.sumAsDouble((Expression<Float>) path);
        }
        return builder.sum((Expression<Number>) path);
    }

    private <T> Map<String, Long> groups(Class<T> entityType, Specification<T> specification, String field) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = builder.createTupleQuery();
        Root<T> root = matching(entityType, specification, query, builder);
        Path<?> path = root.get(field);
        query.multiselect(path, builder.count(root)).groupBy(path);
        // One more than the limit is enough to know it was exceeded, without reading every group.
        List<Tuple> rows = entityManager.createQuery(query).setMaxResults(maxGroups + 1).getResultList();
        if (rows.size() > maxGroups) {
            throw new InvalidSummaryException(field,
                    "Property '" + field + "' has more than " + maxGroups + " groups.");
        }
        Map<String, Long> counts = new HashMap<>();
        // Merged, because a null value and the text "null" share the same key.
        rows.forEach(row -> counts.merge(key(row.get(0)), row.get(1, Long.class), Long::sum));
        Map<String, Long> sorted = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        return sorted;
    }

    /**
     * Restricts the query to the specification and returns the root to aggregate. Counts the same rows as the total
     * of a page: joins repeat an entity, unless the specification asks for {@code distinct}. In that case it moves to
     * a subquery, since {@code select distinct sum(...)} would still add up the repeated rows.
     */
    private static <T> Root<T> matching(Class<T> entityType, Specification<T> specification, CriteriaQuery<Tuple> query,
            CriteriaBuilder builder) {
        CriteriaQuery<Tuple> probe = builder.createTupleQuery();
        specification.toPredicate(probe.from(entityType), probe, builder);

        Root<T> root = query.from(entityType);
        jakarta.persistence.criteria.Predicate restriction;
        if (probe.isDistinct()) {
            Subquery<T> subquery = query.subquery(entityType);
            Root<T> candidate = subquery.from(entityType);
            restriction = specification.toPredicate(candidate, query, builder);
            subquery.select(candidate);
            if (restriction != null) {
                subquery.where(restriction);
            }
            restriction = root.in(subquery);
        }
        else {
            restriction = specification.toPredicate(root, query, builder);
        }
        if (restriction != null) {
            query.where(restriction);
        }
        // Set by the specification for a listing; they do not apply to aggregates.
        query.distinct(false);
        query.orderBy(List.of());
        return root;
    }

    private static void check(ManagedType<?> type, String field, String operation, Predicate<Class<?>> supported) {
        for (Attribute<?, ?> attribute : type.getAttributes()) {
            if (attribute.getName().equals(field)
                    && attribute.getPersistentAttributeType() == Attribute.PersistentAttributeType.BASIC
                    && supported.test(ClassUtils.resolvePrimitiveIfNecessary(attribute.getJavaType()))) {
                return;
            }
        }
        throw new InvalidSummaryException(field, "Property '" + field + "' does not support '" + operation + "'.");
    }

    private static boolean isNumeric(Class<?> type) {
        return Number.class.isAssignableFrom(type);
    }

    private static boolean isOrdered(Class<?> type) {
        return isNumeric(type) || type == String.class || Temporal.class.isAssignableFrom(type)
                || Date.class.isAssignableFrom(type);
    }

    private static String key(@Nullable Object value) {
        return value instanceof Enum<?> constant ? constant.name() : String.valueOf(value);
    }
}
