package rule11;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Java types whose structure is derived from the structure and wording of Federal Rule of Civil Procedure 11.
 * Every type carries @Provision(ids) naming the phrases of the rule it comes from (rule11-outline.tsv).
 *
 * Kinds used: INTERFACE (an abstraction with several implementors, sealed where the rule gives a closed
 * alternative), CLASS (identity, lifecycle, or a closed vocabulary: enum), RECORD (immutable data),
 * OBJECT (a fixed instance whose value the rule text gives).
 *
 * Nothing here performs an act that the rule assigns to a court, a movant or a signer. The system records
 * data and refuses to construct incomplete structures; it never certifies, signs, judges or sanctions.
 */
public final class Rule11 {
  private Rule11() {}

  // =============================================================================================
  // INTERFACES
  // =============================================================================================

  /** A certification regime. Rule 11 is ONE implementation; regimes are non-exclusive. */
  @Provision({"t.title", "d.s1"})
  public interface Regime {
    String id();
    ImproperPurposeScope improperPurposeScope();
    Wording wording();
    Period safeHarbor();
    Set<PaperCategory> excludedCategories();
    SourceStatus sourceStatus();
  }

  /** Who signs: an attorney of record, or a party personally if unrepresented. */
  @Provision({"a.s1.signed", "a.s1.unrep", "b.lead.certifier"})
  public sealed interface Signer permits AttorneyOfRecord, UnrepresentedParty {
    String name();
    ContactDetails contact();
  }

  /** A pleading need not be verified unless a rule or statute specifically says so. */
  @Provision("a.s3")
  public sealed interface Verification permits NotRequired, Verified {}

  /** The state of a paper: an unsigned paper, or a signed one. */
  @Provision({"a.s1.signed", "a.s4.unsigned"})
  public sealed interface State permits Unsigned, Signed {}

  /** Claims, defenses, and other legal contentions. */
  @Provision("b.2.contentions")
  public sealed interface LegalContention extends Challengeable permits Claim, Defense, OtherLegalContention {
    String id();
    int seq();
    String heading();
    String text();
    NonEmpty<Warrant> warrants();
  }

  /** Warranted by existing law, or by a nonfrivolous argument. */
  @Provision({"b.2.existing", "b.2.argument"})
  public sealed interface Warrant permits ExistingLaw, NonfrivolousArgument {}

  /** Evidentiary support, or, if specifically so identified, anticipated support. */
  @Provision({"b.3.support", "b.3.identified", "b.3.anticipated"})
  public sealed interface FactSupport permits Evidenced, Anticipated {}

  /** Warranted on the evidence, or, if specifically so identified, based on belief or lack of information. */
  @Provision({"b.4.warranted", "b.4.identified", "b.4.belief"})
  public sealed interface DenialBasis permits WarrantedOnEvidence, BeliefOrLackOfInformation {}

  /** The challenged paper, claim, defense, contention, or denial: the units that can be withdrawn or corrected. */
  @Provision("c.2.s2.units")
  public sealed interface Challengeable permits Paper, LegalContention, FactualContention, Denial {}

  // =============================================================================================
  // CLASSES
  // =============================================================================================

  /** The paper: identity and lifecycle. S is a phantom state parameter; R is the regime it is presented under. */
  @Provision({"a.s1.paper", "b.lead.presenting"})
  public static final class Paper<R extends Regime, S extends State> implements Challengeable {
    private final R regime;
    private final Header header;
    private final Body body;
    private final Signature signature;

    private Paper(R regime, Header header, Body body, Signature signature) {
      this.regime = regime; this.header = header; this.body = body; this.signature = signature;
    }

    /** An unsigned paper. Rule 11(d): a paper of a discovery category is outside this regime. */
    public static <R extends Regime> Paper<R, Unsigned> draft(R regime, Header header, Body body) {
      Objects.requireNonNull(regime); Objects.requireNonNull(header); Objects.requireNonNull(body);
      if (regime.excludedCategories().contains(header.category())) {
        throw new IllegalArgumentException("outside the scope of " + regime.id() + " (Rule 11(d)): " + header.category());
      }
      body.checkReferentialIntegrity();
      return new Paper<>(regime, header, body, null);
    }

    /** Binding a paper to a signature that a person supplied. The system never produces the Signature. */
    public static <R extends Regime> Paper<R, Signed> sign(Paper<R, Unsigned> p, Signature s) {
      return new Paper<>(p.regime, p.header, p.body, Objects.requireNonNull(s));
    }

    public R regime() { return regime; }
    public Header header() { return header; }
    public Body body() { return body; }
    public Signature signature() { return signature; }
  }

  /** Phantom state classes: never instantiated. */
  @Provision("a.s4.unsigned")
  public static final class Unsigned implements State { private Unsigned() {} }

  @Provision("a.s1.signed")
  public static final class Signed implements State { private Signed() {} }

  /** The categories of paper: the three that Rule 11 governs and the five discovery categories it excludes. */
  @Provision({"a.s1.paper", "d.s1"})
  public enum PaperCategory {
    PLEADING, WRITTEN_MOTION, OTHER_PAPER,
    DISCLOSURE, DISCOVERY_REQUEST, DISCOVERY_RESPONSE, DISCOVERY_OBJECTION, DISCOVERY_MOTION
  }

  /** The four acts that count as presenting. */
  @Provision("b.lead.acts")
  public enum PresentingAct { SIGNING, FILING, SUBMITTING, LATER_ADVOCATING }

  /** The three attitudes of the epistemic standard. */
  @Provision("b.lead.standard")
  public enum Attitude { KNOWLEDGE, INFORMATION, BELIEF }

  /** The rule's examples of an improper purpose. */
  @Provision("b.1.examples")
  public enum ImproperPurposeExample { HARASS, CAUSE_UNNECESSARY_DELAY, NEEDLESSLY_INCREASE_COST }

  /** 'any improper purpose' (Rule 11) versus 'primarily for an improper purpose' (a regime parameter). */
  @Provision("b.1.purpose")
  public enum ImproperPurposeScope { ANY, PRIMARILY }

  /** The four modes of a nonfrivolous argument. */
  @Provision("b.2.modes")
  public enum ArgumentMode { EXTEND, MODIFY, REVERSE, ESTABLISH_NEW_LAW }

  /** The kinds of legal authority a warrant may rest on (not from the rule text; a vocabulary of the model). */
  public enum AuthorityKind { CONSTITUTION, STATUTE, RULE, CASE, SECONDARY }

  /** The kinds of evidence item recorded by the model (not from the rule text). */
  public enum EvidenceKind { WEB_PAGE, DOCUMENT_EXCERPTS, RECORD_ARCHIVE, COMPILED_FINDINGS, AUTHOR_POSITION, SECONDARY_STATEMENT }

  /** How a contention-to-fact link was established (a vocabulary of the model). */
  public enum EdgeBasis { SHARED_SOURCE, AUTHOR_STATED, PROPOSED }

  /** Whether the wording of a regime was read from a primary source in this build. */
  public enum SourceStatus { PRIMARY_TEXT, SECONDARY_ONLY }

  // =============================================================================================
  // RECORDS
  // =============================================================================================

  @Provision({"a.s1.signed", "a.s2"})
  public record AttorneyOfRecord(String name, ContactDetails contact, String barNumber) implements Signer {
    public AttorneyOfRecord { name = req(name, "name"); Objects.requireNonNull(contact); }
  }

  @Provision({"a.s1.unrep", "a.s2"})
  public record UnrepresentedParty(String name, ContactDetails contact) implements Signer {
    public UnrepresentedParty { name = req(name, "name"); Objects.requireNonNull(contact); }
  }

  /** The signer's address, e-mail address, and telephone number. */
  @Provision("a.s2")
  public record ContactDetails(String address, String email, String telephone) {
    public ContactDetails { address = req(address, "address"); email = req(email, "e-mail address"); telephone = req(telephone, "telephone number"); }
  }

  /** At least one signer signs, by a human act that this system records and never performs. */
  @Provision({"a.s1.signed", "a.s1.unrep"})
  public record Signature(NonEmpty<Signer> signers, LocalDate date, String contentSha256) {
    public Signature {
      Objects.requireNonNull(signers); Objects.requireNonNull(date);
      if (contentSha256 == null || !contentSha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("a signature binds a SHA-256 of the signed content");
    }
  }

  @Provision("a.s3")
  public record Verified(Affidavit affidavit) implements Verification { public Verified { Objects.requireNonNull(affidavit); } }

  @Provision("a.s3")
  public record NotRequired() implements Verification {}

  @Provision("a.s3")
  public record Affidavit(String declarant, String text) {
    public Affidavit { declarant = req(declarant, "declarant"); text = req(text, "text"); }
  }

  /** The court to which a paper is presented. */
  @Provision("b.lead.presenting")
  public record Court(String name) { public Court { name = req(name, "court name"); } }

  /** One act of presenting a paper to a court (signing, filing, submitting, or later advocating it). */
  @Provision({"b.lead.presenting", "b.lead.acts"})
  public record Presentation(PresentingAct act, Court court, LocalDate date, String contentSha256) {}

  /** The certification as the human act it is: recorded, never performed by the system. */
  @Provision({"b.lead.certifier", "b.lead.standard", "b.lead.inquiry"})
  public record Certification<R extends Regime>(R regime, Signer certifier, Presentation presentation, Set<Attitude> standard, Inquiry inquiry, PurposeStatement purpose) {}

  /** An inquiry reasonable under the circumstances: the facts a reviewer would weigh, recorded as data. */
  @Provision("b.lead.inquiry")
  public record Inquiry(List<String> sourcesConsulted, String timeAvailable, String relianceOnOthers, String view, LocalDate date) {}

  /** The signer's declared purpose (the representation that the paper is not presented for an improper purpose). */
  @Provision({"b.1.purpose", "b.1.examples"})
  public record PurposeStatement(String text) { public PurposeStatement { text = req(text, "purpose statement"); } }

  @Provision("b.2.contentions")
  public record Claim(String id, int seq, String heading, String text, NonEmpty<Warrant> warrants) implements LegalContention {
    public Claim { id = req(id, "id"); text = req(text, "text"); Objects.requireNonNull(warrants); }
  }

  @Provision("b.2.contentions")
  public record Defense(String id, int seq, String heading, String text, NonEmpty<Warrant> warrants) implements LegalContention {
    public Defense { id = req(id, "id"); text = req(text, "text"); Objects.requireNonNull(warrants); }
  }

  @Provision("b.2.contentions")
  public record OtherLegalContention(String id, int seq, String heading, String text, NonEmpty<Warrant> warrants) implements LegalContention {
    public OtherLegalContention { id = req(id, "id"); text = req(text, "text"); Objects.requireNonNull(warrants); }
  }

  @Provision("b.2.existing")
  public record ExistingLaw(NonEmpty<Authority> authorities) implements Warrant { public ExistingLaw { Objects.requireNonNull(authorities); } }

  @Provision({"b.2.argument", "b.2.modes"})
  public record NonfrivolousArgument(ArgumentMode mode, String argument, List<Authority> anchors) implements Warrant {
    public NonfrivolousArgument { Objects.requireNonNull(mode); argument = req(argument, "argument"); anchors = List.copyOf(anchors); }
  }

  /** A legal authority: the stuff 'existing law' is made of. Its treatment is not recorded unless a person records it. */
  @Provision("b.2.existing")
  public record Authority(String id, AuthorityKind kind, String citation, String url) {
    public Authority { id = req(id, "id"); Objects.requireNonNull(kind); citation = req(citation, "citation"); }
  }

  @Provision("b.3.contentions")
  public record FactualContention(String id, int seq, String topic, String text, FactSupport support) implements Challengeable {
    public FactualContention { id = req(id, "id"); text = req(text, "text"); Objects.requireNonNull(support); }
  }

  /** Evidentiary support: at least one evidence item (and optionally further items identified as anticipated). */
  @Provision("b.3.support")
  public record Evidenced(NonEmpty<EvidenceLink> evidence, List<Identification> furtherIdentified) implements FactSupport {
    public Evidenced { Objects.requireNonNull(evidence); furtherIdentified = List.copyOf(furtherIdentified); }
  }

  /** Anticipated support: specifically so identified, at least once. */
  @Provision({"b.3.identified", "b.3.anticipated"})
  public record Anticipated(NonEmpty<Identification> identifications) implements FactSupport { public Anticipated { Objects.requireNonNull(identifications); } }

  /** 'Specifically so identified': what, why it is likely, and the plan; each non-blank, or explicitly 'not stated'. */
  @Provision({"b.3.identified", "b.4.identified"})
  public record Identification(String what, String whyLikely, String plan, String sourceRef, String sourceHref) {
    public static final String NOT_STATED = "not stated in the source";
    public Identification { what = req(what, "what"); whyLikely = req(whyLikely, "why likely"); plan = req(plan, "plan"); sourceRef = sourceRef == null ? "" : sourceRef; sourceHref = sourceHref == null ? "" : sourceHref; }
    public boolean isFullySpecific() { return !NOT_STATED.equals(whyLikely) && !NOT_STATED.equals(plan); }
  }

  /** An item of evidence; the query (if any) is the derivation by which it supports one contention. */
  @Provision("b.3.support")
  public record EvidenceItem(String id, EvidenceKind kind, String description, String source, String locator, LocalDate retrieved, String sha256, boolean heldInRepository) {
    public EvidenceItem {
      id = req(id, "id"); Objects.requireNonNull(kind); description = req(description, "description"); source = req(source, "source");
      if (sha256 != null && !sha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("sha256 must be 64 hex characters");
    }
  }

  /** An evidence item as used by one contention, with the derivation (for example a query) if any. */
  @Provision("b.3.support")
  public record EvidenceLink(EvidenceItem item, String derivation) { public EvidenceLink { Objects.requireNonNull(item); derivation = derivation == null ? "" : derivation; } }

  @Provision("b.4.denials")
  public record Denial(String id, String denies, DenialBasis basis) implements Challengeable {
    public Denial { id = req(id, "id"); denies = req(denies, "denies"); Objects.requireNonNull(basis); }
  }

  @Provision("b.4.warranted")
  public record WarrantedOnEvidence(NonEmpty<EvidenceLink> evidence) implements DenialBasis { public WarrantedOnEvidence { Objects.requireNonNull(evidence); } }

  @Provision({"b.4.identified", "b.4.belief"})
  public record BeliefOrLackOfInformation(Identification identification) implements DenialBasis { public BeliefOrLackOfInformation { Objects.requireNonNull(identification); } }

  /** 'Claims, defenses, and other ...' and 'at least one attorney': a list that cannot be empty. */
  @Provision({"b.2.contentions", "a.s1.signed"})
  public record NonEmpty<T>(T head, List<T> tail) implements Iterable<T> {
    public NonEmpty { Objects.requireNonNull(head); tail = List.copyOf(tail); }
    public static <T> NonEmpty<T> ofList(List<T> items) {
      if (items == null || items.isEmpty()) throw new IllegalArgumentException("a non-empty list is required");
      return new NonEmpty<>(items.get(0), items.subList(1, items.size()));
    }
    public List<T> toList() { List<T> l = new ArrayList<>(); l.add(head); l.addAll(tail); return l; }
    @Override public Iterator<T> iterator() { return toList().iterator(); }
  }

  /** A link from a legal contention to a factual contention on which it relies, with how it was established. */
  public record SupportsEdge(String legalId, String factId, EdgeBasis basis) {}

  /** The regime's own words for the representations, read from the rule text. */
  @Provision({"b.lead.presenting", "b.lead.acts", "b.lead.certifier", "b.lead.standard", "b.lead.inquiry",
              "b.1.purpose", "b.1.examples", "b.2.contentions", "b.3.contentions", "b.4.denials"})
  public record Wording(String lead, String purpose, String legal, String factual, String denials) {}

  @Provision({"a.s1.paper", "b.lead.presenting"})
  public record Header(String id, PaperCategory category, String title, Court court, String matter, String proponent, LocalDate date, String provenanceNote) {
    public Header { id = req(id, "id"); Objects.requireNonNull(category); title = req(title, "title"); Objects.requireNonNull(court); matter = req(matter, "matter"); proponent = req(proponent, "proponent"); Objects.requireNonNull(date); provenanceNote = provenanceNote == null ? "" : provenanceNote; }
  }

  @Provision({"b.1.purpose", "b.2.contentions", "b.3.contentions", "b.4.denials", "a.s3"})
  public record Body(List<LegalContention> legal, List<FactualContention> facts, List<Denial> denials, String denialsStatement,
                     List<SupportsEdge> edges, PurposeStatement purpose, Verification verification) {
    public Body {
      legal = List.copyOf(legal); facts = List.copyOf(facts); denials = List.copyOf(denials); edges = List.copyOf(edges);
      Objects.requireNonNull(purpose); Objects.requireNonNull(verification);
      denialsStatement = denialsStatement == null ? "" : denialsStatement;
    }
    void checkReferentialIntegrity() {
      Set<String> ids = new HashSet<>();
      for (LegalContention c : legal) if (!ids.add(c.id())) throw new IllegalArgumentException("duplicate id " + c.id());
      for (FactualContention f : facts) if (!ids.add(f.id())) throw new IllegalArgumentException("duplicate id " + f.id());
      for (Denial d : denials) if (!ids.add(d.id())) throw new IllegalArgumentException("duplicate id " + d.id());
      Set<Integer> seqs = new HashSet<>();
      for (LegalContention c : legal) if (!seqs.add(c.seq())) throw new IllegalArgumentException("duplicate legal sequence number " + c.seq());
      seqs.clear();
      for (FactualContention f : facts) if (!seqs.add(f.seq())) throw new IllegalArgumentException("duplicate factual sequence number " + f.seq());
      Set<String> legalIds = new HashSet<>(); for (LegalContention c : legal) legalIds.add(c.id());
      Set<String> factIds = new HashSet<>(); for (FactualContention f : facts) factIds.add(f.id());
      for (SupportsEdge e : edges) {
        if (!legalIds.contains(e.legalId())) throw new IllegalArgumentException("edge refers to unknown legal contention " + e.legalId());
        if (!factIds.contains(e.factId())) throw new IllegalArgumentException("edge refers to unknown factual contention " + e.factId());
      }
    }
  }

  /** The Rule 11(a) event 'the omission is promptly corrected': recorded as data, inert. */
  @Provision("a.s4.corrected")
  public record SignatureCorrection(LocalDate calledToAttention, LocalDate corrected) {}

  /** Service of a sanctions motion under Rule 5: recorded as data, inert. */
  @Provision("c.2.s2.service")
  public record Service(LocalDate served, String method) {}

  /** A withdrawal of a challenged paper, claim, defense, contention, or denial: recorded as data, inert. */
  @Provision("c.2.s2.events")
  public record Withdrawal(String targetId, LocalDate date) {}

  /** An appropriate correction of a challenged unit: recorded as data, inert. */
  @Provision("c.2.s2.events")
  public record Correction(String targetId, LocalDate date, String description) {}

  /** The content a sanctions motion must carry: a separate paper describing the specific conduct. */
  @Provision("c.2.s1")
  public record SanctionsMotion(String id, String targetPaperId, String specificConductDescribed, Service service) {
    public SanctionsMotion { id = req(id, "id"); targetPaperId = req(targetPaperId, "target paper"); specificConductDescribed = req(specificConductDescribed, "the specific conduct"); Objects.requireNonNull(service); }
  }

  /** The content an order imposing a sanction must carry, if one is recorded as data. */
  @Provision("c.6.s1")
  public record SanctionOrder(String id, String sanctionedConductDescribed, String basisExplained) {
    public SanctionOrder { id = req(id, "id"); sanctionedConductDescribed = req(sanctionedConductDescribed, "the sanctioned conduct"); basisExplained = req(basisExplained, "the basis"); }
  }

  /** A range of rules, for the scope exclusion. */
  @Provision("d.s1")
  public record RuleRange(int from, int to) {}

  /** Regime: the Federal Rules of Civil Procedure, Rule 11 (wording read from the rule text). */
  @Provision({"t.title", "b.1.purpose", "c.2.s2.period", "d.s1"})
  public record Frcp11() implements Regime {
    @Override public String id() { return "FRCP 11"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Wording wording() { return Outline.frcp11Wording(); }
    @Override public Period safeHarbor() { return SAFE_HARBOR_21_DAYS; }
    @Override public Set<PaperCategory> excludedCategories() { return DISCOVERY_CATEGORIES; }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  /** Regime: California Code of Civil Procedure section 128.7. Its wording is not loaded: no primary text was read in this build. */
  @Provision({"t.title", "b.1.purpose", "c.2.s2.period", "d.s1"})
  public record Ccp1287() implements Regime {
    @Override public String id() { return "CCP 128.7"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
    @Override public Wording wording() { String n = "(wording of CCP 128.7 not loaded: no primary text was read in this build)"; return new Wording(n, n, n, n, n); }
    @Override public Period safeHarbor() { return SAFE_HARBOR_21_DAYS; }
    @Override public Set<PaperCategory> excludedCategories() { return DISCOVERY_CATEGORIES; }
    @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  }

  // =============================================================================================
  // OBJECTS (fixed instances whose values the rule text gives)
  // =============================================================================================

  /** The rule as a regime instance. */
  @Provision("t.title")
  public static final Regime FRCP_11 = new Frcp11();

  /** A second regime instance, to show that regimes are non-exclusive. */
  @Provision("t.title")
  public static final Regime CCP_128_7 = new Ccp1287();

  /** '21 days after service' (c)(2). */
  @Provision("c.2.s2.period")
  public static final Period SAFE_HARBOR_21_DAYS = Period.ofDays(21);

  /** The default verification of a pleading: not required. */
  @Provision("a.s3")
  public static final Verification NOT_REQUIRED = new NotRequired();

  /** 'knowledge, information, and belief'. */
  @Provision("b.lead.standard")
  public static final Set<Attitude> KNOWLEDGE_INFORMATION_BELIEF = EnumSet.allOf(Attitude.class);

  /** 'Rules 26 through 37'. */
  @Provision("d.s1")
  public static final RuleRange RULES_26_THROUGH_37 = new RuleRange(26, 37);

  /** The categories outside the rule's scope. */
  @Provision("d.s1")
  public static final Set<PaperCategory> DISCOVERY_CATEGORIES = EnumSet.of(PaperCategory.DISCLOSURE, PaperCategory.DISCOVERY_REQUEST,
      PaperCategory.DISCOVERY_RESPONSE, PaperCategory.DISCOVERY_OBJECTION, PaperCategory.DISCOVERY_MOTION);

  static String req(String s, String what) {
    if (s == null || s.isBlank()) throw new IllegalArgumentException(what + " must not be blank");
    return s;
  }
}
