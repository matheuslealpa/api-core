package io.github.matheuslealpa.apicore.summary;

import java.util.List;

import io.github.matheuslealpa.apicore.config.ApiCoreProperties;
import jakarta.persistence.EntityManagerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Summaries (counts, sums, averages) over filtered entities; see {@link Summary} and {@link SummaryExecutor}.
 */
@AutoConfiguration(after = {HibernateJpaAutoConfiguration.class, WebMvcAutoConfiguration.class})
@ConditionalOnBooleanProperty(name = "api-core.summary.enabled", matchIfMissing = true)
@EnableConfigurationProperties(ApiCoreProperties.class)
public class ApiCoreSummaryAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnSingleCandidate(EntityManagerFactory.class)
    public SummaryExecutor summaryExecutor(EntityManagerFactory entityManagerFactory, ApiCoreProperties properties) {
        return new SummaryExecutor(SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory),
                properties.summary().maxGroups());
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(WebMvcConfigurer.class)
    static class WebConfiguration {

        @Bean
        @ConditionalOnMissingBean
        SummaryRequestArgumentResolver summaryRequestArgumentResolver() {
            return new SummaryRequestArgumentResolver();
        }

        @Bean
        WebMvcConfigurer apiCoreSummaryWebMvcConfigurer(SummaryRequestArgumentResolver resolver) {
            return new WebMvcConfigurer() {
                @Override
                public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
                    resolvers.add(resolver);
                }
            };
        }

        @Bean
        @ConditionalOnMissingBean
        SummaryExceptionHandler summaryExceptionHandler() {
            return new SummaryExceptionHandler();
        }

        @Bean
        @ConditionalOnBean(name = "requestMappingHandlerMapping")
        SummaryMappingRegistrar summaryMappingRegistrar(ConfigurableListableBeanFactory beanFactory,
                @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping) {
            return new SummaryMappingRegistrar(beanFactory, handlerMapping);
        }
    }
}
