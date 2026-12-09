package io.github.metavacua.rule11.rule;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Says that a type of the document has no phrase of Rule 11 behind it, and why. {@link Provision} names the phrases that ask for a part, a section, a paragraph or a
 * sentence of a document; this is its counterpart for the few that nothing in the rule asks for: the title, the proponent, the date and the matter of the paper, the
 * digest that binds a signature to what it signs, the means by which a figure is derived, the signer's account of the inquiry. A document is derived from the rule, so a
 * type of it that carries neither annotation fails the build, and a type that carries this one is listed, with its reason, in {@code mapping.md}: an exception is stated.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface NotInRule {

  /** One sentence: why the rule does not ask for it, and what it is for. */
  String value();
}
