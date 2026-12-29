package io.github.matheuslealpa.apicore.tenancy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.matheuslealpa.apicore.jpa.BaseEntity;
import io.github.matheuslealpa.apicore.jpa.BaseRepository;
import io.github.matheuslealpa.apicore.jpa.SummaryResponse;
import io.github.matheuslealpa.apicore.summary.SummaryExecutor;
import io.github.matheuslealpa.apicore.summary.SummaryRequest;
import jakarta.persistence.Entity;
import org.hibernate.annotations.TenantId;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Own package and application: a {@code @TenantId} entity makes Hibernate require a tenant for every session.
 */
@SpringBootTest(properties = {"api-core.security.enabled=false", "spring.threads.virtual.enabled=false"})
class SummaryTenancyTests {

    private static final ThreadLocal<String> TENANT = ThreadLocal.withInitial(() -> "nenhum");

    @Autowired
    InvoiceRepository repository;

    @Autowired
    SummaryExecutor executor;

    @AfterEach
    void limpa() {
        TENANT.remove();
    }

    @Test
    void agregaSoOTenantAtual() {
        salvar("a", 10);
        salvar("a", 20);
        salvar("b", 500);

        TENANT.set("a");
        SummaryResponse summary = executor.summarize(Invoice.class, Specification.unrestricted(),
                new SummaryRequest(List.of("amount"), List.of("amount"), List.of(), List.of(), List.of()));

        assertThat(summary.total()).isEqualTo(2);
        assertThat(summary.sum()).isEqualTo(Map.of("amount", 30L));
        assertThat(summary.groups().get("amount")).containsOnlyKeys("10", "20");
    }

    private void salvar(String tenant, int amount) {
        TENANT.set(tenant);
        Invoice invoice = new Invoice();
        invoice.amount = amount;
        repository.save(invoice);
    }

    @Entity
    static class Invoice extends BaseEntity {

        @TenantId
        String tenant;

        int amount;
    }

    interface InvoiceRepository extends BaseRepository<Invoice, UUID> {
    }

    @SpringBootApplication
    @EnableJpaRepositories(considerNestedRepositories = true)
    static class TenancyApplication {

        @Bean
        HibernatePropertiesCustomizer tenantResolver() {
            return properties -> properties.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER,
                    new CurrentTenantIdentifierResolver<String>() {
                        @Override
                        public String resolveCurrentTenantIdentifier() {
                            return TENANT.get();
                        }

                        @Override
                        public boolean validateExistingCurrentSessions() {
                            return false;
                        }
                    });
        }
    }
}
