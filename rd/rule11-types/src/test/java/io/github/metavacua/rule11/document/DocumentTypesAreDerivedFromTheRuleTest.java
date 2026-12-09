package io.github.metavacua.rule11.document;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.architecture.MainClasses;
import io.github.metavacua.rule11.rule.NotInRule;
import io.github.metavacua.rule11.rule.Provision;

/**
 * A document is derived from the rule: every part, section, subsection, paragraph and sentence of it is there because a phrase of Rule 11 asks for it, and the type that
 * is the node or the sentence names that phrase ({@code @Provision}); or the rule does not ask for it, and the type says so and why ({@code @NotInRule}). A type that
 * says neither is a part of a document that nothing accounts for, and fails here. The exceptions are listed, with their reasons, in {@code mapping.md}.
 */
class DocumentTypesAreDerivedFromTheRuleTest {

  private static final String DOCUMENT = MainClasses.ROOT + ".document";

  /** The concrete types, among these, that are a node or a sentence of a document and carry neither annotation, by name. */
  static List<String> underived(Collection<Class<?>> types) {
    return nodesAndSentences(types).stream().filter(c -> !c.isAnnotationPresent(Provision.class) && !c.isAnnotationPresent(NotInRule.class)).map(Class::getName).sorted().toList();
  }

  /** The concrete types, among these, that are a node or a sentence of a document. */
  static List<Class<?>> nodesAndSentences(Collection<Class<?>> types) {
    return types.stream()
        .filter(c -> !c.isInterface() && !c.isAnnotation() && !Modifier.isAbstract(c.getModifiers()) && !c.isAnonymousClass() && !c.isSynthetic())
        .filter(c -> Node.class.isAssignableFrom(c) || Sentence.class.isAssignableFrom(c))
        .toList();
  }

  @Test
  void everyNodeAndEverySentenceOfADocumentNamesThePhraseOfTheRuleThatAsksForItOrSaysWhyNoPhraseDoes() {
    List<Class<?>> found = nodesAndSentences(MainClasses.in(DOCUMENT));
    assertTrue(found.size() >= 40, "the types of a document are found: " + found.size());
    assertEquals(List.of(), underived(MainClasses.in(DOCUMENT)));
  }

  @Test
  void aTypeThatIsDerivedFromNothingAndSaysNothingFailsTheRuleAndTheOnesThatSaySomethingPass() {
    assertEquals(List.of(Underived.class.getName()), underived(List.of(Underived.class)), "the rule finds a sentence that carries neither annotation");
    assertEquals(List.of(UnderivedNode.class.getName()), underived(List.of(UnderivedNode.class)), "and a node");
    assertEquals(List.of(), underived(List.of(Derived.class, NotAskedFor.class)));
    assertEquals(List.of(Underived.class.getName(), UnderivedNode.class.getName()).stream().sorted().toList(),
        underived(List.of(Underived.class, Derived.class, NotAskedFor.class, UnderivedNode.class, String.class, Node.class, Sentence.class)),
        "interfaces and what is neither a node nor a sentence are not the rule's concern");
  }

  @Test
  void aReasonIsASentenceThatSaysWhyTheRuleDoesNotAskForTheTypeAndWhatItIsFor() {
    for (Class<?> c : nodesAndSentences(MainClasses.in(DOCUMENT))) {
      NotInRule not = c.getAnnotation(NotInRule.class);
      if (not == null) continue;
      String reason = not.value();
      assertTrue(reason.length() >= 60, c.getSimpleName() + " gives a reason that says little: " + reason);
      assertTrue(Character.isUpperCase(reason.charAt(0)) && reason.endsWith("."), c.getSimpleName() + " gives a reason that is not a sentence: " + reason);
      assertFalse(c.isAnnotationPresent(Provision.class), c.getSimpleName() + " is derived from a phrase of the rule, or it is not");
    }
  }

  @Test
  void theTypesThatTheRuleDoesNotAskForAreTheOnesTheFindingsNamed() {
    List<String> declared = nodesAndSentences(MainClasses.in(DOCUMENT)).stream().filter(c -> c.isAnnotationPresent(NotInRule.class)).map(Class::getSimpleName).sorted().toList();
    assertEquals(List.of("DateSentence", "DerivationSentence", "IdentifiedAtSentence", "InquiryAccountSentence", "MatterSentence", "NoDenialsParagraph", "ProponentSentence", "SignedSentence"),
        declared, "an exception is stated, and a new one is a decision that this list records");
  }

  // ---- samples: a sentence and a node with no annotation, and ones with each

  private record Underived(String text) implements Sentence {
    @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); }
  }

  private record UnderivedNode(String id) implements Paragraph {
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }

  @Provision(B_3_SUPPORT)
  private record Derived(String text) implements Sentence {
    @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); }
  }

  @NotInRule("The rule asks for nothing of the kind; this sample is there to show that a type that says why it is not derived passes the rule.")
  private record NotAskedFor(String text) implements Sentence {
    @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); }
  }
}
