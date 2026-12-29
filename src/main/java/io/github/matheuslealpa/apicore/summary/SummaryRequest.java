package io.github.matheuslealpa.apicore.summary;

import java.util.List;

/**
 * Fields to aggregate. As a controller parameter, it is resolved from the {@code groupBy}, {@code sum},
 * {@code avg}, {@code min} and {@code max} request parameters, already checked against {@link Summary}.
 */
public record SummaryRequest(
        List<String> groupBy,
        List<String> sum,
        List<String> avg,
        List<String> min,
        List<String> max) {

    public SummaryRequest {
        groupBy = List.copyOf(groupBy);
        sum = List.copyOf(sum);
        avg = List.copyOf(avg);
        min = List.copyOf(min);
        max = List.copyOf(max);
    }
}
