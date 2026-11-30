package io.github.metavacua.rule11.compose;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.domain.factual.SourceRef;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * Small papers, each built to put one alternative of the model, or one edge, through the composer. The shared fixtures have one paper with every kind
 * of node; these have the cases that the fixtures lack: an evidenced fact whose further identification is its own sentence, identifications
 * whose details the signer does not state, denials of one kind only, contentions out of order, items of evidence with and without a date and a digest.
 */
public final class TestPapers {

  private TestPapers() { }

  private static Statement s(String text) { return Statement.of(text); }

  private static EvidenceItem item(String id, String description) { return Samples.evidence(id, description); }

  private static Evidenced evidencedBy(String id) { return Samples.evidenced(item(id, "item " + id + " (a placeholder)")); }

  private static final Optional<Statement> NOT_STATED = Optional.empty();

  private static Optional<Statement> stated(String text) { return Optional.of(s(text)); }

  /** Two evidenced facts, and nothing under (b)(2) and (b)(4): only the first subsection of (b)(3). */
  public static UnsignedPaper<Frcp11> onlySupportedFacts() {
    return Samples.pleading(Samples.bodyOfFacts(
        Samples.fact("F1", 1, "The first fact is a placeholder.", evidencedBy("EV1")),
        Samples.fact("F2", 2, "The second fact is a placeholder.", evidencedBy("EV2"))));
  }

  /** One anticipated fact with no source: only the second subsection of (b)(3), and no sentence for where the identification is made. */
  public static UnsignedPaper<Frcp11> onlyAnticipatedFacts() {
    return Samples.pleading(Samples.bodyOfFacts(
        Samples.fact("F1", 1, "The expected fact is a placeholder.", new Anticipated(List.of(Identification.of(s("the log"))), Optional.empty()))));
  }

  /** The paper says that it denies no factual contention. */
  public static UnsignedPaper<Frcp11> denialsNoneStated() {
    return Samples.pleading(Samples.body(List.of(), List.of(), new Denials.NoneStated(s("The paper denies no factual contention (a placeholder).")), List.of(), new io.github.metavacua.rule11.domain.signature.NotRequired()));
  }

  /** Two denials, both on the evidence: only the first subsection of (b)(4). */
  public static UnsignedPaper<Frcp11> denialsOnTheEvidenceOnly() {
    return Samples.pleading(Samples.bodyOfDenials(
        Samples.denial("D1", "The first denial is a placeholder.", new WarrantedOnEvidence(List.of(EvidenceLink.of(item("EV1", "a first item (a placeholder)"))))),
        Samples.denial("D2", "The second denial is a placeholder.", new WarrantedOnEvidence(List.of(EvidenceLink.of(item("EV2", "a second item (a placeholder)")))))));
  }

  /** One denial, on belief: only the second subsection of (b)(4). */
  public static UnsignedPaper<Frcp11> denialsOnBeliefOnly() {
    return Samples.pleading(Samples.bodyOfDenials(
        Samples.denial("D1", "The denial is a placeholder.", new BeliefOrLackOfInformation(s("a lack of information (a placeholder)")))));
  }

  /** Three denials in the order belief, evidence, belief: the numbers follow the order of the denials across both subsections. */
  public static UnsignedPaper<Frcp11> denialsOnBothInTheOrderBeliefEvidenceBelief() {
    Denial d1 = Samples.denial("D1", "The first denial is a placeholder.", new BeliefOrLackOfInformation(s("a first belief (a placeholder)")));
    Denial d2 = Samples.denial("D2", "The second denial is a placeholder.", new WarrantedOnEvidence(List.of(EvidenceLink.of(item("EV2", "a second item (a placeholder)")))));
    Denial d3 = Samples.denial("D3", "The third denial is a placeholder.", new BeliefOrLackOfInformation(s("a third belief (a placeholder)")));
    return Samples.pleading(Samples.bodyOfDenials(d1, d2, d3));
  }

  /** Legal contentions numbered 2 and 1, listed in that order; facts numbered 3 (evidenced), 1 (anticipated) and 2 (evidenced): the document puts each in the order of its number. */
  public static UnsignedPaper<Frcp11> contentionsListedOutOfOrder() {
    ExistingLaw law = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));
    return Samples.pleading(Samples.body(
        List.of(Samples.legal("L2", 2, "The second legal contention is a placeholder.", law), Samples.legal("L1", 1, "The first legal contention is a placeholder.", law)),
        List.of(Samples.fact("F3", 3, "The third fact is a placeholder.", evidencedBy("EV3")),
            Samples.fact("F1", 1, "The first fact is a placeholder.", new Anticipated(List.of(Identification.of(s("a record (a placeholder)"))), Optional.empty())),
            Samples.fact("F2", 2, "The second fact is a placeholder.", evidencedBy("EV2"))),
        new Denials.None(), List.of(), new io.github.metavacua.rule11.domain.signature.NotRequired()));
  }

  /**
   * F1 is evidenced, and what it identifies further is its own sentence (but for the final full stop): nothing of the identification is said again, so no
   * sentence for it. F2 is evidenced, what it identifies is its own sentence (but for the final full stop, which this time the text lacks), and the signer states
   * why it is likely and how it will be pursued: only those two sentences, and not "what". F3 is evidenced, and what it identifies is a part of its text, which
   * is not its sentence: it is said.
   */
  public static UnsignedPaper<Frcp11> evidencedFactsWhoseFurtherIdentificationIsTheContentionsOwnSentence() {
    FactualContention f1 = Samples.fact("F1", 1, "The transcript exists.",
        new Evidenced(List.of(EvidenceLink.of(item("EV1", "a transcript (a placeholder)"))),
            List.of(new Identification(s("The transcript exists"), NOT_STATED, NOT_STATED))));
    FactualContention f2 = Samples.fact("F2", 2, "The log exists",
        new Evidenced(List.of(EvidenceLink.of(item("EV2", "a log (a placeholder)"))),
            List.of(new Identification(s("The log exists."), stated("the log was kept"), stated("a subpoena is served")))));
    FactualContention f3 = Samples.fact("F3", 3, "The record says that the minutes exist.",
        new Evidenced(List.of(EvidenceLink.of(item("EV3", "the minutes (a placeholder)"))),
            List.of(new Identification(s("that the minutes exist"), NOT_STATED, NOT_STATED))));
    return Samples.pleading(Samples.bodyOfFacts(f1, f2, f3));
  }

  /**
   * One anticipated fact with four identifications, in this order: only what is stated (no why, no plan); what and why; what is the fact's own sentence, with
   * nothing else stated (no group at all); what and the plan, and not why.
   */
  public static UnsignedPaper<Frcp11> identificationsWhoseDetailsAreNotStated() {
    FactualContention f1 = Samples.fact("F1", 1, "The record is expected to say that the memo exists.", new Anticipated(List.of(
        new Identification(s("the report"), NOT_STATED, NOT_STATED),
        new Identification(s("the log"), stated("it was kept"), NOT_STATED),
        new Identification(s("The record is expected to say that the memo exists"), NOT_STATED, NOT_STATED),
        new Identification(s("the minutes"), NOT_STATED, stated("a subpoena is served"))), Optional.empty()));
    return Samples.pleading(Samples.bodyOfFacts(f1));
  }

  /** One item of evidence in each form: with only a description; with a date that the description lacks; with a date that it has; with a digest; with both. */
  public static UnsignedPaper<Frcp11> evidenceInEveryForm() {
    LocalDate day = LocalDate.of(2000, 1, 2);
    Sha256 digest = new Sha256("abcdef01".repeat(8));
    Evidenced support = Samples.evidenced(
        Samples.evidence("EV1", "a plain item (a placeholder)"),
        Samples.evidence("EV2", "an item with a date (a placeholder)", Optional.of(day), Optional.empty()),
        Samples.evidence("EV3", "an item read on 2000-01-02 (a placeholder)", Optional.of(day), Optional.empty()),
        Samples.evidence("EV4", "an item with a digest (a placeholder)", Optional.empty(), Optional.of(digest)),
        Samples.evidence("EV5", "an item with both (a placeholder)", Optional.of(day), Optional.of(digest)));
    return Samples.pleading(Samples.bodyOfFacts(Samples.fact("F1", 1, "The fact is a placeholder.", support)));
  }

  /** One legal contention for each mode of argument, each with an argument that has a final full stop or has not, and with or without anchors; and a heading on one. */
  public static UnsignedPaper<Frcp11> warrantsInEveryMode() {
    var statute = Samples.authority("AU1", "A statute (a placeholder)");
    var caseLaw = Samples.linkedAuthority("AU2", "A case (a placeholder)", "https://example.invalid/case");
    LegalContention extend = new LegalContention(new io.github.metavacua.rule11.domain.legal.ContentionId("L1"), 1, io.github.metavacua.rule11.domain.legal.ContentionKind.CLAIM,
        Optional.of(s("A heading (a placeholder)")), s("Extend (a placeholder)."),
        List.of(new NonfrivolousArgument(ArgumentMode.EXTEND, s("an argument for extending the statute"), List.of(statute, caseLaw))));
    LegalContention modify = Samples.legal("L2", 2, "Modify (a placeholder).", new NonfrivolousArgument(ArgumentMode.MODIFY, s("an argument for modifying the statute."), List.of()));
    LegalContention reverse = Samples.legal("L3", 3, "Reverse (a placeholder).", new NonfrivolousArgument(ArgumentMode.REVERSE, s("an argument for reversing the case"), List.of(caseLaw)));
    LegalContention establish = Samples.legal("L4", 4, "Establish (a placeholder).", new ExistingLaw(List.of(statute, caseLaw)),
        new NonfrivolousArgument(ArgumentMode.ESTABLISH_NEW_LAW, s("an argument for establishing new law"), List.of()));
    return Samples.pleading(Samples.bodyOfLegal(extend, modify, reverse, establish));
  }

  /** One anticipated fact with a source that links, and one with a source that does not. */
  public static UnsignedPaper<Frcp11> sourcesOfIdentifications() {
    return Samples.pleading(Samples.bodyOfFacts(
        Samples.fact("F1", 1, "The first expected fact is a placeholder.", new Anticipated(List.of(Identification.of(s("a first record"))), Optional.of(new SourceRef("position 6", Optional.of("evidence/position-6.md"))))),
        Samples.fact("F2", 2, "The second expected fact is a placeholder.", new Anticipated(List.of(Identification.of(s("a second record"))), Optional.of(new SourceRef("position 7", Optional.empty()))))));
  }

  /** Every paper above, and the fixtures, by name, in a fixed order. */
  public static Map<String, UnsignedPaper<Frcp11>> all() {
    Map<String, UnsignedPaper<Frcp11>> all = new LinkedHashMap<>();
    all.put("fixtures every kind", Fixtures.everyKind());
    all.put("fixtures smallest", Fixtures.smallest());
    all.put("recipe base", PaperRecipe.base().unsigned());
    all.put("only supported facts", onlySupportedFacts());
    all.put("only anticipated facts", onlyAnticipatedFacts());
    all.put("denials none stated", denialsNoneStated());
    all.put("denials on the evidence only", denialsOnTheEvidenceOnly());
    all.put("denials on belief only", denialsOnBeliefOnly());
    all.put("denials on both, belief evidence belief", denialsOnBothInTheOrderBeliefEvidenceBelief());
    all.put("contentions listed out of order", contentionsListedOutOfOrder());
    all.put("evidenced facts whose further identification is the contention's own sentence", evidencedFactsWhoseFurtherIdentificationIsTheContentionsOwnSentence());
    all.put("identifications whose details are not stated", identificationsWhoseDetailsAreNotStated());
    all.put("evidence in every form", evidenceInEveryForm());
    all.put("warrants in every mode", warrantsInEveryMode());
    all.put("sources of identifications", sourcesOfIdentifications());
    return all;
  }

  /** The documents of {@link #all()}: each paper unsigned, and signed over the digest of its own content by the fixtures' two signers. */
  public static Map<String, Document<? extends SignaturePart>> documents() {
    Rule11Composer composer = new Rule11Composer();
    Map<String, Document<? extends SignaturePart>> documents = new LinkedHashMap<>();
    all().forEach((name, paper) -> {
      documents.put(name + " (unsigned)", composer.compose(paper));
      documents.put(name + " (signed)", composer.compose(Fixtures.signed(paper)));
    });
    return documents;
  }
}
