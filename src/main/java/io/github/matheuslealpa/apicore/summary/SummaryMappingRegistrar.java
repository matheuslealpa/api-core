package io.github.matheuslealpa.apicore.summary;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Predicate;

import io.github.matheuslealpa.apicore.web.CrudController;
import org.jspecify.annotations.Nullable;

import org.springframework.aop.scope.ScopedProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Controller;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Maps {@code GET /summary} for the {@link CrudController} beans annotated with {@link Summary}. A
 * {@code @GetMapping} on the base class would reach every subclass: it would publish data nobody opted in to, take
 * over {@code GET /{id}} for the id {@code summary} and clash with a {@code /summary} the application already has.
 */
class SummaryMappingRegistrar implements SmartInitializingSingleton {

    private static final Method SUMMARY = ClassUtils.getMethod(CrudController.class, "summary",
            Specification.class, SummaryRequest.class);

    private final ConfigurableListableBeanFactory beanFactory;

    private final RequestMappingHandlerMapping handlerMapping;

    SummaryMappingRegistrar(ConfigurableListableBeanFactory beanFactory, RequestMappingHandlerMapping handlerMapping) {
        this.beanFactory = beanFactory;
        this.handlerMapping = handlerMapping;
    }

    @Override
    public void afterSingletonsInstantiated() {
        for (String beanName : beanFactory.getBeanNamesForType(CrudController.class, true, false)) {
            Class<?> beanType = beanFactory.getType(beanName);
            if (beanType == null || ScopedProxyUtils.isScopedTarget(beanName)) {
                continue;
            }
            Class<?> controllerType = ClassUtils.getUserClass(beanType);
            Method method = ClassUtils.getMostSpecificMethod(SUMMARY, controllerType);
            if (AnnotatedElementUtils.hasAnnotation(controllerType, Controller.class)
                    && AnnotatedElementUtils.hasAnnotation(controllerType, Summary.class)
                    // An override with its own mapping was already registered by Spring MVC.
                    && !AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                handlerMapping.registerMapping(mapping(controllerType), beanName,
                        AopUtils.selectInvocableMethod(method, beanType));
            }
        }
    }

    // Same steps as RequestMappingHandlerMapping: path prefix + class mapping + method mapping.
    private RequestMappingInfo mapping(Class<?> controllerType) {
        RequestMappingInfo.BuilderConfiguration options = handlerMapping.getBuilderConfiguration();
        RequestMappingInfo mapping = RequestMappingInfo.paths("/summary").methods(RequestMethod.GET)
                .options(options).build();
        RequestMapping classMapping = AnnotatedElementUtils.findMergedAnnotation(controllerType, RequestMapping.class);
        if (classMapping != null) {
            RequestMappingInfo.Builder builder = RequestMappingInfo.paths(resolve(classMapping.path()))
                    .methods(classMapping.method())
                    .params(classMapping.params())
                    .headers(classMapping.headers())
                    .consumes(classMapping.consumes())
                    .produces(classMapping.produces());
            if (StringUtils.hasText(classMapping.version())) {
                builder.version(classMapping.version());
            }
            mapping = builder.options(options).build().combine(mapping);
        }
        for (Map.Entry<String, Predicate<Class<?>>> prefix : handlerMapping.getPathPrefixes().entrySet()) {
            if (prefix.getValue().test(controllerType)) {
                return RequestMappingInfo.paths(resolve(prefix.getKey())).options(options).build().combine(mapping);
            }
        }
        return mapping;
    }

    private String[] resolve(String... paths) {
        return Arrays.stream(paths).map(this::resolvePlaceholders).toArray(String[]::new);
    }

    private String resolvePlaceholders(String path) {
        @Nullable String resolved = beanFactory.resolveEmbeddedValue(path);
        return resolved == null ? path : resolved;
    }
}
