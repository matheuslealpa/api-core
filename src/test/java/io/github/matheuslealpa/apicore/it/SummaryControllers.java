package io.github.matheuslealpa.apicore.it;

import java.util.Map;

import io.github.matheuslealpa.apicore.jpa.SummaryResponse;
import io.github.matheuslealpa.apicore.rsql.RsqlFilter;
import io.github.matheuslealpa.apicore.summary.Summary;
import io.github.matheuslealpa.apicore.summary.SummaryExecutor;
import io.github.matheuslealpa.apicore.summary.SummaryRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controllers covering the ways of exposing (or not) a summary.
 */
final class SummaryControllers {

    private SummaryControllers() {
    }

    // "sum = name" is a mistake on purpose: it is allowed, but not numeric.
    @RestController
    @RequestMapping("${test.summarized-path:/summarized}")
    @RsqlFilter(allow = {"name", "price", "status"})
    @Summary(groupBy = {"status", "name"}, sum = {"price", "name"}, avg = "price",
            min = {"price", "name", "createdAt", "id"}, max = {"price", "tags"})
    static class Summarized extends PatchableCatalogController {

        Summarized(ProductService service) {
            super(service);
        }
    }

    // Overrides without a mapping: the inherited endpoint is kept, only the access rule is added.
    @RestController
    @RequestMapping("/summarized-admin")
    @Summary
    static class Secured extends PatchableCatalogController {

        Secured(ProductService service) {
            super(service);
        }

        @Override
        @PreAuthorize("hasRole('ADMIN')")
        public SummaryResponse summary(Specification<Product> filter, SummaryRequest request) {
            return super.summary(filter, request);
        }
    }

    // Written before api-core had a summary: must keep working, untouched.
    @RestController
    @RequestMapping("/own-summary")
    static class OwnSummary extends PatchableCatalogController {

        OwnSummary(ProductService service) {
            super(service);
        }

        @GetMapping("/summary")
        Map<String, String> summary() {
            return Map.of("from", "application");
        }
    }

    @RestController
    static class Standalone {

        private final SummaryExecutor executor;

        Standalone(SummaryExecutor executor) {
            this.executor = executor;
        }

        @GetMapping("/products-stats")
        SummaryResponse stats(@RsqlFilter(allow = "*", distinct = true) Specification<Product> filter,
                @Summary(sum = "price") SummaryRequest request) {
            return executor.summarize(Product.class, filter, request);
        }

        @GetMapping("/products-stats-closed")
        SummaryResponse closed(Specification<Product> filter, SummaryRequest request) {
            return executor.summarize(Product.class, filter, request);
        }
    }
}
