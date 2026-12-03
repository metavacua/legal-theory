package io.github.metavacua.rule11.support;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.SourceRef;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.AuthorityId;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.Affidavit;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Test fixtures: papers that are not any real matter. Every name, address and e-mail address is a placeholder (the e-mail domain is the reserved
 * {@code .invalid}) and every text says that it is a fixture. They are built through the same constructors as any paper, and they use every alternative
 * of every sealed type of the model, so that every kind of node of a document is made by the same composer and checked by the same tests as the real paper.
 */
public final class Fixtures {

  private Fixtures() { }

  private static Statement s(String text) { return Statement.of(text); }

  public static final Authority STATUTE = new Authority(new AuthorityId("AU-FX1"), AuthorityKind.STATUTE, "Fixture Code section 1 (a placeholder)", Optional.empty());
  public static final Authority CASE = new Authority(new AuthorityId("AU-FX2"), AuthorityKind.CASE, "Fixture v. Fixture, 1 F. Supp. 1 (a placeholder)", Optional.of(URI.create("https://example.invalid/fixture-v-fixture")));
  public static final EvidenceItem PAGE = new EvidenceItem(new EvidenceId("EV-FX1"), EvidenceKind.WEB_PAGE, s("the fixture web page"), URI.create("https://example.invalid/page"), Optional.empty(),
      Optional.of(LocalDate.of(2000, 1, 2)), Optional.empty(), false);
  public static final EvidenceItem EXCERPTS = new EvidenceItem(new EvidenceId("EV-FX2"), EvidenceKind.DOCUMENT_EXCERPTS, s("the fixture excerpts"), URI.create("https://example.invalid/excerpts"), Optional.empty(),
      Optional.empty(), Optional.of(new Sha256("f".repeat(64))), false);

  /** An answer with a verification, an account of the inquiry, two legal contentions, three factual contentions and two denials. */
  public static UnsignedPaper<Frcp11> everyKind() {
    LegalContention c1 = new LegalContention(new ContentionId("FX-L1"), 1, ContentionKind.CLAIM, Optional.of(s("The fixture claim is warranted.")),
        s("The fixture claim is a claim that exists only to be typed."),
        List.of(new ExistingLaw(List.of(STATUTE)),
            new NonfrivolousArgument(ArgumentMode.EXTEND, s("a nonfrivolous argument for extending the fixture statute to the fixture facts."), List.of(CASE))));
    LegalContention c2 = new LegalContention(new ContentionId("FX-L2"), 2, ContentionKind.DEFENSE, Optional.empty(),
        s("The fixture defense is a defense that exists only to be typed."),
        List.of(new NonfrivolousArgument(ArgumentMode.ESTABLISH_NEW_LAW, s("a nonfrivolous argument for establishing new law in the fixture jurisdiction"), List.of())));

    FactualContention f1 = new FactualContention(new FactId("FX-F1"), 1, s("The fixture fact is a fact that exists only to be typed."),
        new Evidenced(List.of(EvidenceLinks.of(PAGE), new EvidenceLink(EXCERPTS, Optional.of(s("Queries:\nSELECT count(*) FROM fixture_table;\nSELECT * FROM fixture_table WHERE fixture = 'a `quoted` word';"))))));
    FactualContention f2 = new FactualContention(new FactId("FX-F2"), 2, s("The fixture expectation is expected to have support."),
        new Anticipated(Optional.of(s("the fixture report")), Optional.of(s("the fixture expert has been retained")), Optional.of(s("a fixture report is requested")),
            Optional.of(new SourceRef("position 6", Optional.of(URI.create("docs/court-record/matters/platform-tos-constitutional-limits/evidence/fixture.md"))))));
    FactualContention f3 = new FactualContention(new FactId("FX-F3"), 3, s("That the fixture states its own identification."),
        new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()));

    Denial d1 = new Denial(new DenialId("FX-D1"), s("The fixture denies the first fixture allegation."), new WarrantedOnEvidence(List.of(new EvidenceLink(PAGE, Optional.of(s("Query: SELECT 1 AS fixture;"))))));
    Denial d2 = new Denial(new DenialId("FX-D2"), s("The fixture denies the second fixture allegation."),
        new BeliefOrLackOfInformation(s("the second fixture allegation is outside what the fixture can know")));

    Body body = new Body(new PurposeStatement(s("This paper is a test fixture. It makes no representation about any real matter.")), List.of(c1, c2), List.of(f1, f2, f3),
        new Denials.Some(List.of(d1, d2)), List.of(), new Verified(new Affidavit("A. Declarant (a placeholder)", s("The declarant states that this is a test fixture."))),
        Optional.of(s("The signer made the fixture inquiry of the fixture records and of the fixture witness (a placeholder).")), Set.of());
    Header header = new Header(new PaperId("FX1"), PaperCategory.PLEADING, s("A fixture answer in a matter that does not exist"), Optional.of(new Court("The fixture court (a placeholder)")),
        s("Example v. Example (a placeholder)"), s("A. Fixture, attorney of record (a placeholder)"), LocalDate.of(2000, 1, 1));
    return UnsignedPaper.draft(new Frcp11(), header, body);
  }

  /** A paper with nothing under (b)(2), (b)(3) and (b)(4): the smallest paper there is. */
  public static UnsignedPaper<Frcp11> smallest() { return withPurpose("This paper is a test fixture."); }

  /** The smallest paper, with this text, whatever characters it holds, as its purpose. */
  public static UnsignedPaper<Frcp11> withPurpose(String purpose) {
    Body body = new Body(new PurposeStatement(s(purpose)), List.of(), List.of(), new Denials.None(), List.of(), new NotRequired());
    Header header = new Header(new PaperId("FX0"), PaperCategory.OTHER_PAPER, s("The smallest fixture"), Optional.empty(),
        s("Example v. Example (a placeholder)"), s("An unrepresented fixture (a placeholder)"), LocalDate.of(2000, 1, 1));
    return UnsignedPaper.draft(new Frcp11(), header, body);
  }

  /** The smallest paper, with one factual contention whose one item of evidence is at this source, whatever characters it holds: the link of a datum. */
  public static UnsignedPaper<Frcp11> withEvidenceAt(String source) {
    EvidenceItem item = new EvidenceItem(new EvidenceId("EV-FX3"), EvidenceKind.WEB_PAGE, s("the fixture item"), URI.create(source), Optional.empty(), Optional.empty(), Optional.empty(), false);
    FactualContention fact = new FactualContention(new FactId("FX-F4"), 1, s("The fixture fact is a fact that exists only to be typed."), new Evidenced(List.of(EvidenceLinks.of(item))));
    Body body = new Body(new PurposeStatement(s("This paper is a test fixture.")), List.of(), List.of(fact), new Denials.None(), List.of(), new NotRequired());
    return UnsignedPaper.draft(new Frcp11(), smallest().header(), body);
  }

  /** The two placeholder signers: an attorney of record and an unrepresented party. */
  public static List<Signer> signers() {
    return List.of(
        new AttorneyOfRecord("A. Fixture (a placeholder)", new ContactDetails("1 Fixture Way, Fixtureville (not an address)", "attorney@example.invalid", "+0 000 000 0001")),
        new UnrepresentedParty("B. Fixture (a placeholder)", new ContactDetails("2 Fixture Way, Fixtureville (not an address)", "party@example.invalid", "+0 000 000 0002")));
  }

  /** The paper signed over the digest of its own content, as a signer's tool computes it. */
  public static SignedPaper<Frcp11> signed(UnsignedPaper<Frcp11> paper) {
    Sha256 digest = new Rule11Composer().compose(paper).contentDigest();
    return paper.sign(new Signature(signers(), LocalDate.of(2000, 1, 3), digest));
  }

  /** Whether the digest in the paper's signature is the digest of the content of its document: a mechanical test of the binding, not a judgement of the signature. */
  public static boolean signatureBinds(SignedPaper<Frcp11> paper) { return new Rule11Composer().compose(paper).contentDigest().equals(paper.signature().contentDigest()); }

  /** The same paper signed over a digest that is not the digest of its content. */
  public static SignedPaper<Frcp11> signedOverOtherContent(UnsignedPaper<Frcp11> paper) {
    return paper.sign(new Signature(signers(), LocalDate.of(2000, 1, 3), new Sha256("0".repeat(64))));
  }

  /** The ids of the factual contentions of a paper. */
  public static Set<FactId> factIds(UnsignedPaper<Frcp11> p) { return p.body().facts().stream().map(FactualContention::id).collect(java.util.stream.Collectors.toSet()); }
}
