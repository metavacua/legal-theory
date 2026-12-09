package io.github.metavacua.rule11.rule;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Names the phrases of Rule 11 from which a type, a constant or a field is derived. The mapping report reads these by reflection and
 * the architecture tests check them: no element may be derived from an external act of a court or a party.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface Provision {
  ProvisionId[] value();
}
