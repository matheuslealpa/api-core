package io.github.matheuslealpa.apicore.summary;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fields a client may aggregate. On a {@code CrudController} subclass, it also exposes {@code GET /summary},
 * which does not exist without this annotation; on a {@link SummaryRequest} parameter, it applies to that endpoint.
 *
 * <pre>{@code
 * @RestController
 * @RequestMapping("/products")
 * @Summary(groupBy = "status", sum = "price", avg = "price")
 * public class ProductController extends CrudController<...> { }
 * // GET /products/summary?filter=name==key*&groupBy=status&sum=price
 * }</pre>
 *
 * <p>The {@code @RsqlFilter} whitelist does not apply here: grouping returns every distinct value of the field at
 * once, so do not allow names, documents or other identifying fields. Only basic attributes of the entity are
 * supported, not associations or collections. Without attributes, only the total is available.
 */
@Target({ElementType.PARAMETER, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Summary {

    /**
     * Fields that can be grouped by, counting the rows of each value.
     */
    String[] groupBy() default {};

    /**
     * Numeric fields that can be summed.
     */
    String[] sum() default {};

    /**
     * Numeric fields that can be averaged.
     */
    String[] avg() default {};

    /**
     * Number, date or text fields whose lowest value can be read.
     */
    String[] min() default {};

    /**
     * Number, date or text fields whose highest value can be read.
     */
    String[] max() default {};
}
