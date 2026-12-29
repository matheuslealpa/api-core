package io.github.matheuslealpa.apicore.jpa;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * Totals over every entity matching a filter, for REST responses. Sections that were not requested are left out of
 * the JSON.
 *
 * @param total  number of entities
 * @param groups count by value for each grouped field, largest first; the key {@code "null"} holds the entities
 *               without a value
 * @param sum    sum by field; 0 when there are no values
 * @param avg    average by field; {@code null} when there are no values
 * @param min    lowest value by field; {@code null} when there are no values
 * @param max    highest value by field; {@code null} when there are no values
 */
public record SummaryResponse(
        long total,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Map<String, Long>> groups,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Number> sum,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, @Nullable Number> avg,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, @Nullable Object> min,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, @Nullable Object> max) {
}
