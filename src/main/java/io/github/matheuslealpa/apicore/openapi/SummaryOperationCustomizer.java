package io.github.matheuslealpa.apicore.openapi;

import java.util.List;

import io.github.matheuslealpa.apicore.summary.SummaryRequest;
import io.github.matheuslealpa.apicore.summary.SummaryRequestArgumentResolver;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.springdoc.core.customizers.OperationCustomizer;

import org.springframework.core.MethodParameter;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents a {@link SummaryRequest} parameter as the {@code groupBy}, {@code sum}, {@code avg}, {@code min} and
 * {@code max} query parameters, with the fields allowed in each. Those without any allowed field are left out.
 */
public class SummaryOperationCustomizer implements OperationCustomizer {

    private final SummaryRequestArgumentResolver resolver;

    public SummaryOperationCustomizer(SummaryRequestArgumentResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            if (resolver.supportsParameter(parameter)) {
                SummaryRequest allowed = resolver.allowedFields(parameter);
                add(operation, "groupBy", "Counts by value of each field.", allowed.groupBy());
                add(operation, "sum", "Fields to sum.", allowed.sum());
                add(operation, "avg", "Fields to average.", allowed.avg());
                add(operation, "min", "Fields to get the lowest value of.", allowed.min());
                add(operation, "max", "Fields to get the highest value of.", allowed.max());
            }
        }
        return operation;
    }

    private static void add(Operation operation, String name, String description, List<String> allowed) {
        if (!allowed.isEmpty()) {
            StringSchema field = new StringSchema();
            field.setEnum(allowed);
            operation.addParametersItem(new Parameter().in("query").name(name).required(false)
                    .description(description + " Repeat for several fields.")
                    .schema(new ArraySchema().items(field)));
        }
    }
}
