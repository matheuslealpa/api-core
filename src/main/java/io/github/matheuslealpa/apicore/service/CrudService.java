package io.github.matheuslealpa.apicore.service;

import io.github.matheuslealpa.apicore.exception.PreconditionFailedException;
import io.github.matheuslealpa.apicore.exception.ResourceNotFoundException;
import io.github.matheuslealpa.apicore.jpa.AuditableEntity;
import io.github.matheuslealpa.apicore.jpa.BaseRepository;
import io.github.matheuslealpa.apicore.jpa.SummaryResponse;
import io.github.matheuslealpa.apicore.summary.SummaryExecutor;
import io.github.matheuslealpa.apicore.summary.SummaryRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ClassUtils;

import java.util.function.Consumer;

/**
 * Base service with CRUD operations. Reads run in read-only transactions; missing ids raise
 * {@link ResourceNotFoundException} (404). Override the {@code before*} hooks to add business rules.
 *
 * <pre>{@code
 * @Service
 * public class UserService extends CrudService<User, UUID, UserRepository> {
 *     public UserService(UserRepository repository) {
 *         super(repository);
 *     }
 * }
 * }</pre>
 *
 * @param <T>  entity type
 * @param <ID> id type
 * @param <R>  repository type, exposed to subclasses as {@link #repository}
 */
@Transactional(readOnly = true)
public abstract class CrudService<T, ID, R extends BaseRepository<T, ID>> {

    protected final R repository;

    private @Nullable SummaryExecutor summaryExecutor;

    protected CrudService(R repository) {
        this.repository = repository;
    }

    // A setter, so the constructors of existing services do not change.
    @Autowired(required = false)
    public void setSummaryExecutor(SummaryExecutor summaryExecutor) {
        this.summaryExecutor = summaryExecutor;
    }

    public Page<T> findAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    /**
     * Lists entities matching the specification, e.g. one resolved from {@code @RsqlFilter}.
     */
    public Page<T> findAll(Specification<T> specification, Pageable pageable) {
        return repository.findAll(specification, pageable);
    }

    /**
     * Counts, sums and averages the entities matching the specification. Does not go through
     * {@link #findAll(Specification, Pageable)}: a service that overrides it to restrict what can be read must
     * override this method too.
     */
    @SuppressWarnings("unchecked")
    public SummaryResponse summarize(Specification<T> specification, SummaryRequest request) {
        if (summaryExecutor == null) {
            throw new IllegalStateException("No SummaryExecutor available: check api-core.summary.enabled, or declare "
                    + "one if the application has more than one EntityManagerFactory");
        }
        Class<?> entityType = ResolvableType.forClass(ClassUtils.getUserClass(this)).as(CrudService.class)
                .resolveGeneric(0);
        if (entityType == null) {
            throw new IllegalStateException("Cannot resolve the entity type of " + ClassUtils.getUserClass(this));
        }
        return summaryExecutor.summarize((Class<T>) entityType, specification, request);
    }

    public T findById(ID id) {
        return repository.findByIdOrThrow(id);
    }

    public boolean existsById(ID id) {
        return repository.existsById(id);
    }

    @Transactional
    public T create(T entity) {
        beforeCreate(entity);
        return repository.save(entity);
    }

    /**
     * Loads the entity, applies the changes and saves it.
     */
    @Transactional
    public T update(ID id, Consumer<? super T> changes) {
        return update(id, null, changes);
    }

    /**
     * Loads the entity, checks that it is still at {@code expectedVersion}, applies the changes and saves it.
     * Prevents lost updates between clients: the version is the one the client read, e.g. from an {@code ETag}.
     *
     * @param expectedVersion version the client read; {@code null} skips the check
     * @throws PreconditionFailedException if the entity is at another version (412)
     */
    @Transactional
    public T update(ID id, @Nullable Long expectedVersion, Consumer<? super T> changes) {
        T entity = findById(id);
        if (expectedVersion != null && !expectedVersion.equals(versionOf(entity))) {
            throw new PreconditionFailedException("The resource has changed since it was read.");
        }
        changes.accept(entity);
        beforeUpdate(entity);
        return repository.save(entity);
    }

    @Transactional
    public void delete(ID id) {
        T entity = findById(id);
        beforeDelete(entity);
        repository.delete(entity);
    }

    /**
     * Optimistic locking version of the entity, used as its {@code ETag}. Defaults to {@link AuditableEntity#getVersion()};
     * {@code null} when the entity is not versioned.
     */
    public @Nullable Long versionOf(T entity) {
        return entity instanceof AuditableEntity auditable ? auditable.getVersion() : null;
    }

    /**
     * Runs before saving a new entity. Throw {@code BusinessException} to reject it.
     */
    protected void beforeCreate(T entity) {
    }

    /**
     * Runs after the changes are applied and before saving. Throw {@code BusinessException} to reject it.
     */
    protected void beforeUpdate(T entity) {
    }

    /**
     * Runs before deleting. Throw {@code BusinessException} to reject it.
     */
    protected void beforeDelete(T entity) {
    }
}
