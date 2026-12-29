package io.github.matheuslealpa.apicore.summary;

import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves {@link SummaryRequest} controller parameters, rejecting fields not listed in {@link Summary}.
 * Without the annotation on the parameter or on the controller class, no field is allowed.
 */
public class SummaryRequestArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == SummaryRequest.class;
    }

    @Override
    public SummaryRequest resolveArgument(MethodParameter parameter, @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, @Nullable WebDataBinderFactory binderFactory) {
        SummaryRequest allowed = allowedFields(parameter);
        return new SummaryRequest(
                fields(webRequest, "groupBy", allowed.groupBy()),
                fields(webRequest, "sum", allowed.sum()),
                fields(webRequest, "avg", allowed.avg()),
                fields(webRequest, "min", allowed.min()),
                fields(webRequest, "max", allowed.max()));
    }

    /**
     * Fields that can be requested for the given {@link SummaryRequest} parameter.
     */
    public SummaryRequest allowedFields(MethodParameter parameter) {
        Summary summary = parameter.getParameterAnnotation(Summary.class);
        if (summary == null) {
            summary = AnnotatedElementUtils.findMergedAnnotation(parameter.getContainingClass(), Summary.class);
        }
        if (summary == null) {
            return new SummaryRequest(List.of(), List.of(), List.of(), List.of(), List.of());
        }
        return new SummaryRequest(List.of(summary.groupBy()), List.of(summary.sum()), List.of(summary.avg()),
                List.of(summary.min()), List.of(summary.max()));
    }

    // Repeated (sum=a&sum=b) or comma-separated (sum=a,b).
    private static List<String> fields(NativeWebRequest webRequest, String param, List<String> allowed) {
        String[] values = webRequest.getParameterValues(param);
        if (values == null) {
            return List.of();
        }
        List<String> fields = Arrays.stream(values)
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(field -> !field.isEmpty())
                .distinct()
                .toList();
        for (String field : fields) {
            if (!allowed.contains(field)) {
                throw new InvalidSummaryException(field,
                        "Property '" + field + "' is not allowed in '" + param + "'.");
            }
        }
        return fields;
    }
}
