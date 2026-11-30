package rule11;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Links a Java element to the Rule 11 text it is derived from. Each value is an id in
 * rule11-outline.tsv, whose phrases are verified verbatim against the rule text.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD, ElementType.METHOD, ElementType.RECORD_COMPONENT})
public @interface Provision {
  String[] value();
}
