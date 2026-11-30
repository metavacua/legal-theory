package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.compose.PaperRecipe.Field;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.DocumentWalk;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Origin;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.shared.NonEmpty;

/**
 * Where each piece of text comes from. Every span that is the author's text or a value formatted from the record has an origin, an owner and a path, and
 * {@code spec/xhtml-format.md} lists the forms of origin that are in use. The composer and the specification must agree: every origin the composer makes is
 * one of the specified forms for its owner, every specified form is made by the composer for some paper, and for a paper whose every text is known, each
 * origin names the text that it should.
 */
class ComposerOriginsTest {

  /** Who owns the origin: the paper, or a legal contention, a factual contention or a denial of it. */
  private enum Owner { PAPER, LEGAL, FACT, DENIAL }

  /** One form of the specification: who owns it, how the specification writes it, and the pattern that a path of that form matches. */
  private record Form(Owner owner, String written, Pattern pattern) { }

  private static final List<Form> FORMS = readForms();

  private static List<Form> readForms() {
    String spec;
    try (InputStream in = ComposerOriginsTest.class.getResourceAsStream("/xhtml-format.md")) {
      if (in == null) throw new IllegalStateException("the test classpath has no /xhtml-format.md (the pom puts spec/ on it)");
      spec = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    int at = spec.indexOf("The forms in use are:");
    if (at < 0) throw new IllegalStateException("the specification no longer says 'The forms in use are:'");
    int open = spec.indexOf("```", at);
    int close = spec.indexOf("```", open + 3);
    List<Form> forms = new ArrayList<>();
    for (String line : spec.substring(open + 3, close).lines().toList()) {
      for (String token : line.strip().split("\\s+")) {
        if (token.isEmpty()) continue;
        if (token.startsWith("<contention>/")) forms.add(new Form(Owner.LEGAL, token, regex(token.substring("<contention>/".length()))));
        else if (token.startsWith("<fact>/")) forms.add(new Form(Owner.FACT, token, regex(token.substring("<fact>/".length()))));
        else if (token.startsWith("<denial>/")) forms.add(new Form(Owner.DENIAL, token, regex(token.substring("<denial>/".length()))));
        else forms.add(new Form(Owner.PAPER, token, regex(token)));
      }
    }
    return List.copyOf(forms);
  }

  /** A form such as {@code warrant[i]/authorities/<authority>} as a pattern: [i] is a number in brackets, and a name in angle brackets is an identifier. */
  private static Pattern regex(String form) {
    StringBuilder sb = new StringBuilder();
    for (String part : form.split("(?=\\[i\\]|<authority>|<evidence>)|(?<=\\[i\\]|<authority>|<evidence>)")) {
      switch (part) {
        case "[i]" -> sb.append("\\[\\d+\\]");
        case "<authority>", "<evidence>" -> sb.append("[A-Za-z0-9][A-Za-z0-9._-]*");
        default -> sb.append(Pattern.quote(part));
      }
    }
    return Pattern.compile(sb.toString());
  }

  private static List<Origin> originsOf(Document<? extends SignaturePart> document) {
    List<Origin> origins = new ArrayList<>();
    for (Span s : new DocumentWalk(document).spans()) {
      if (s instanceof Content c) origins.add(c.origin());
      if (s instanceof Datum d) origins.add(d.origin());
    }
    return origins;
  }

  private static Set<String> idsOf(Document<? extends SignaturePart> document, Class<?>... kinds) {
    Set<String> ids = new HashSet<>();
    for (Node n : new DocumentWalk(document).nodes()) for (Class<?> kind : kinds) if (kind.isInstance(n)) ids.add(n.id());
    return ids;
  }

  /** Who owns an origin of this document: the paper, or the contention, fact or denial whose id it names; empty if it names nothing of the document. */
  private static java.util.Optional<Owner> ownerOf(Document<? extends SignaturePart> d, Origin o) {
    if (o.owner().equals(d.id())) return java.util.Optional.of(Owner.PAPER);
    if (idsOf(d, LegalContentionParagraph.class).contains(o.owner())) return java.util.Optional.of(Owner.LEGAL);
    if (idsOf(d, SupportedParagraph.class, IdentifiedParagraph.class).contains(o.owner())) return java.util.Optional.of(Owner.FACT);
    if (idsOf(d, WarrantedDenialParagraph.class, BeliefDenialParagraph.class).contains(o.owner())) return java.util.Optional.of(Owner.DENIAL);
    return java.util.Optional.empty();
  }

  @Test
  void theSpecificationListsTwentyNineFormsOfOriginAndTheyAreTheOnesThisTestKnows() {
    assertEquals(29, FORMS.size(), FORMS.toString());
    assertEquals(15, FORMS.stream().filter(f -> f.owner() == Owner.PAPER).count());
    assertEquals(5, FORMS.stream().filter(f -> f.owner() == Owner.LEGAL).count());
    assertEquals(6, FORMS.stream().filter(f -> f.owner() == Owner.FACT).count());
    assertEquals(3, FORMS.stream().filter(f -> f.owner() == Owner.DENIAL).count());
  }

  @TestFactory
  Stream<DynamicTest> everyOriginIsOneOfTheSpecifiedFormsForItsOwner() {
    return TestPapers.documents().entrySet().stream().map(e -> dynamicTest(e.getKey(), () -> {
      Document<? extends SignaturePart> d = e.getValue();
      for (Origin o : originsOf(d)) {
        Owner owner = ownerOf(d, o).orElseThrow(() -> new AssertionError("the origin " + o + " names nothing of the document"));
        assertTrue(FORMS.stream().anyMatch(f -> f.owner() == owner && f.pattern().matcher(o.path()).matches()),
            "the origin " + o + " is not a form that the specification lists for " + owner);
      }
    }));
  }

  @Test
  void everyFormTheSpecificationListsIsMadeByTheComposerForSomePaper() {
    Set<Form> made = new HashSet<>();
    for (Document<? extends SignaturePart> d : TestPapers.documents().values()) {
      for (Origin o : originsOf(d)) {
        Owner owner = ownerOf(d, o).orElseThrow();
        for (Form f : FORMS) if (f.owner() == owner && f.pattern().matcher(o.path()).matches()) made.add(f);
      }
    }
    List<String> never = FORMS.stream().filter(f -> !made.contains(f)).map(Form::written).toList();
    assertEquals(List.of(), never, "forms that the specification lists and the composer never makes");
  }

  @Test
  void forAPaperWhoseEveryTextIsKnownEachOriginNamesTheTextItShould() {
    PaperRecipe r = PaperRecipe.base();
    Map<String, String> expected = new TreeMap<>();
    expected.put("RC1/title", r.get(Field.TITLE));
    expected.put("RC1/court", r.get(Field.COURT));
    expected.put("RC1/proponent", r.get(Field.PROPONENT));
    expected.put("RC1/matter", r.get(Field.MATTER));
    expected.put("RC1/date", "1 January 2000");
    expected.put("RC1/purpose", r.get(Field.PURPOSE));
    expected.put("RC1/affidavit/declarant", r.get(Field.AFFIDAVIT_DECLARANT));
    expected.put("RC1/affidavit/text", r.get(Field.AFFIDAVIT_TEXT));
    expected.put("RC-L1/heading", r.get(Field.LEGAL_HEADING));
    expected.put("RC-L1/text", r.get(Field.LEGAL_TEXT));
    expected.put("RC-L1/warrant[1]/authorities/RC-AU1", r.get(Field.STATUTE_CITATION));
    expected.put("RC-L1/warrant[1]/authorities/RC-AU2", r.get(Field.CASE_CITATION));
    expected.put("RC-L1/warrant[2]/argument", r.get(Field.ARGUMENT_TEXT));
    expected.put("RC-L1/warrant[2]/anchors/RC-AU3", r.get(Field.ANCHOR_CITATION));
    expected.put("RC-F1/text", r.get(Field.FACT_TEXT));
    expected.put("RC-F1/support/RC-EV1", r.get(Field.EVIDENCE_DESCRIPTION) + " (" + r.get(Field.EVIDENCE_RETRIEVED) + ", SHA-256 " + r.get(Field.EVIDENCE_DIGEST) + "…)");
    expected.put("RC-F1/identification[1]/what", r.get(Field.FURTHER_WHAT));
    expected.put("RC-F1/identification[1]/why", r.get(Field.FURTHER_WHY));
    expected.put("RC-F1/identification[1]/plan", r.get(Field.FURTHER_PLAN));
    expected.put("RC-F2/text", r.get(Field.ANTICIPATED_TEXT));
    expected.put("RC-F2/identification[1]/what", r.get(Field.ANTICIPATED_WHAT));
    expected.put("RC-F2/identification[1]/why", r.get(Field.ANTICIPATED_WHY));
    expected.put("RC-F2/identification[1]/plan", r.get(Field.ANTICIPATED_PLAN));
    expected.put("RC-F2/source", r.get(Field.SOURCE_LABEL));
    expected.put("RC-D1/denies", r.get(Field.DENIAL_WARRANTED_TEXT));
    expected.put("RC-D1/support/RC-EV2", r.get(Field.DENIAL_EVIDENCE_DESCRIPTION));
    expected.put("RC-D2/denies", r.get(Field.DENIAL_BELIEF_TEXT));
    expected.put("RC-D2/identification/what", r.get(Field.BELIEF_WHAT));

    Map<String, String> found = new TreeMap<>();
    for (Span s : new DocumentWalk(new Rule11Composer().compose(r.unsigned())).spans()) {
      if (s instanceof Content c) found.put(c.origin().toString(), c.text());
      if (s instanceof Datum d) found.put(d.origin().toString(), d.text());
    }
    assertEquals(expected, found);
  }

  @Test
  void aSignedPaperAddsTheOriginsOfItsSignersAndItsSignatureAndAnUnsignedOneHasNoneOfThose() {
    PaperRecipe r = PaperRecipe.base();
    Map<String, String> signed = new LinkedHashMap<>();
    for (Span s : new DocumentWalk(new Rule11Composer().compose(r.signedOverItsOwnContent())).spans()) {
      if (s instanceof Datum d) signed.put(d.origin().toString(), d.text());
    }
    assertEquals(r.get(Field.SIGNER_NAME), signed.get("RC1/signer[1]/name"));
    assertEquals(r.get(Field.SIGNER_ADDRESS), signed.get("RC1/signer[1]/contact/address"));
    assertEquals(r.get(Field.SIGNER_EMAIL), signed.get("RC1/signer[1]/contact/email"));
    assertEquals(r.get(Field.SIGNER_TELEPHONE), signed.get("RC1/signer[1]/contact/telephone"));
    assertEquals("3 January 2000", signed.get("RC1/signature/date"));
    assertTrue(signed.get("RC1/signature/digest").startsWith("sha256:") && signed.get("RC1/signature/digest").length() == "sha256:".length() + 64);
    for (Span s : new DocumentWalk(new Rule11Composer().compose(r.unsigned())).spans()) {
      if (s instanceof Datum d) assertTrue(!d.origin().path().startsWith("signer[") && !d.origin().path().startsWith("signature/"), "an unsigned paper has the origin " + d.origin());
    }
  }

  @Test
  void theOriginOfAnAuthorityIsTheWarrantThatCitesItSoTheSameAuthorityCitedTwiceHasTwoOrigins() {
    var statute = Samples.authority("AU1", "A statute (a placeholder)");
    var law = new ExistingLaw(NonEmpty.of(statute));
    var paper = Samples.pleading(Samples.bodyOfLegal(Samples.legal("L1", 1, "One (a placeholder).", law, law), Samples.legal("L2", 2, "Two (a placeholder).", law)));
    List<String> origins = originsOf(new Rule11Composer().compose(paper)).stream().map(Origin::toString).filter(o -> o.contains("authorities")).toList();
    assertEquals(List.of("L1/warrant[1]/authorities/AU1", "L1/warrant[2]/authorities/AU1", "L2/warrant[1]/authorities/AU1"), origins);
  }
}
