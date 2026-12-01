package io.github.metavacua.rule11.compose;

import java.net.URI;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * A paper that has a value for every text of the model that a document can show, each of which can be changed on its own. It is for the questions that
 * ask of every text separately: does a change in this text change what a signature binds; does a change in it after signing break the binding. The paper
 * has one legal contention with both kinds of warrant, an evidenced fact, an anticipated fact that states everything it can and has a source, a denial on the
 * evidence and a denial on belief, an affidavit, and one signer; every identifier is distinct, so that an origin names the object it belongs to.
 */
public final class PaperRecipe {

  /** The texts of the paper, and what each is for. Those in {@link #signed()} are in subdivision (a); the rest are in the identity or in subdivision (b). */
  public enum Field {
    TITLE("The title (a placeholder)", "The other title (a placeholder)", false),
    CATEGORY("PLEADING", "WRITTEN_MOTION", false),
    COURT("The placeholder court", "The other placeholder court", false),
    MATTER("Example v. Example (a placeholder)", "Example v. Other (a placeholder)", false),
    PROPONENT("A. Proponent (a placeholder)", "B. Proponent (a placeholder)", false),
    DATE("2000-01-01", "2000-01-02", false),
    PURPOSE("The purpose is a placeholder.", "The purpose is another placeholder.", false),
    INQUIRY("The inquiry is a placeholder.", "The inquiry is another placeholder.", false),
    LEGAL_HEADING("A heading (a placeholder)", "Another heading (a placeholder)", false),
    LEGAL_TEXT("The legal contention is a placeholder.", "The legal contention is another placeholder.", false),
    STATUTE_CITATION("A statute (a placeholder)", "Another statute (a placeholder)", false),
    CASE_CITATION("A case (a placeholder)", "Another case (a placeholder)", false),
    ARGUMENT_TEXT("an argument for extending (a placeholder)", "an argument for reversing (a placeholder)", false),
    ANCHOR_CITATION("An anchor (a placeholder)", "Another anchor (a placeholder)", false),
    FACT_TEXT("The fact is a placeholder.", "The fact is another placeholder.", false),
    EVIDENCE_DESCRIPTION("an item of evidence (a placeholder)", "another item of evidence (a placeholder)", false),
    EVIDENCE_RETRIEVED("2000-01-02", "2000-01-03", false),
    EVIDENCE_DIGEST("aaaaaaaa", "bbbbbbbb", false),
    EVIDENCE_DERIVATION("Query:\nSELECT 1 AS a_placeholder;", "Query:\nSELECT 2 AS another_placeholder;", false),
    ANTICIPATED_TEXT("The expectation is a placeholder.", "The expectation is another placeholder.", false),
    ANTICIPATED_WHAT("a report (a placeholder)", "another report (a placeholder)", false),
    ANTICIPATED_WHY("an expert was retained (a placeholder)", "no expert was retained (a placeholder)", false),
    ANTICIPATED_PLAN("a report is requested (a placeholder)", "a report is not requested (a placeholder)", false),
    SOURCE_LABEL("position 6", "position 7", false),
    DENIAL_WARRANTED_TEXT("The denial on the evidence is a placeholder.", "The denial on the evidence is another placeholder.", false),
    DENIAL_EVIDENCE_DESCRIPTION("a denying item (a placeholder)", "another denying item (a placeholder)", false),
    DENIAL_DERIVATION("Query: SELECT 3 AS a_placeholder;", "Query: SELECT 4 AS another_placeholder;", false),
    DENIAL_BELIEF_TEXT("The denial on belief is a placeholder.", "The denial on belief is another placeholder.", false),
    BELIEF_WHAT("a lack of information (a placeholder)", "another lack of information (a placeholder)", false),

    SIGNER_NAME("A. Signer (a placeholder)", "B. Signer (a placeholder)", true),
    SIGNER_ADDRESS("1 Placeholder Way (not an address)", "2 Placeholder Way (not an address)", true),
    SIGNER_EMAIL("signer@example.invalid", "other@example.invalid", true),
    SIGNER_TELEPHONE("+0 000 000 0001", "+0 000 000 0002", true),
    SIGNATURE_DATE("2000-01-03", "2000-01-04", true),
    AFFIDAVIT_DECLARANT("A. Declarant (a placeholder)", "B. Declarant (a placeholder)", true),
    AFFIDAVIT_TEXT("The declarant states a placeholder.", "The declarant states another placeholder.", true),

    /** Where the item of evidence is, which the repository does not hold: the paper shows it, as the address of the item. */
    EVIDENCE_SOURCE("https://example.invalid/ev1", "https://example.invalid/ev1-other", false),
    /** Not a text of the document: where the item that the denial cites is. The repository holds it, so the source is a link, shown to a reader as a link and not as words. */
    DENIAL_EVIDENCE_SOURCE("evidence/ev2.md", "evidence/ev2-other.md", false),
    /** Not a text of the document: the mode of the argument, which the document leaves to the author's own statement of the argument. */
    ARGUMENT_MODE("EXTEND", "REVERSE", false);

    private final String base;
    private final String changed;
    private final boolean signed;

    Field(String base, String changed, boolean signed) {
      this.base = base;
      this.changed = changed;
      this.signed = signed;
    }

    public String base() { return base; }

    public String changed() { return changed; }

    /** Whether the text is in subdivision (a), the signature, which a signature does not bind. */
    public boolean signed() { return signed; }
  }

  private final Map<Field, String> values;

  private PaperRecipe(Map<Field, String> values) { this.values = new EnumMap<>(values); }

  /** The paper with the base value of every field. */
  public static PaperRecipe base() {
    Map<Field, String> m = new EnumMap<>(Field.class);
    for (Field f : Field.values()) m.put(f, f.base());
    return new PaperRecipe(m);
  }

  /** The same paper with one field given this value. */
  public PaperRecipe with(Field field, String value) {
    Map<Field, String> m = new EnumMap<>(values);
    m.put(field, value);
    return new PaperRecipe(m);
  }

  /** The same paper with one field changed to its other value. */
  public PaperRecipe changed(Field field) { return with(field, field.changed()); }

  public String get(Field field) { return values.get(field); }

  private Statement s(Field f) { return Statement.of(values.get(f)); }

  /** The unsigned paper under Rule 11. */
  public UnsignedPaper<Frcp11> unsigned() {
    Header header = new Header(new PaperId("RC1"), PaperCategory.valueOf(get(Field.CATEGORY)), s(Field.TITLE), Optional.of(new Court(get(Field.COURT))), s(Field.MATTER), s(Field.PROPONENT),
        LocalDate.parse(get(Field.DATE)));

    Authority statute = new Authority(new AuthorityId("RC-AU1"), AuthorityKind.STATUTE, get(Field.STATUTE_CITATION), Optional.empty());
    Authority caseLaw = new Authority(new AuthorityId("RC-AU2"), AuthorityKind.CASE, get(Field.CASE_CITATION), Optional.of(URI.create("https://example.invalid/case")));
    Authority anchor = new Authority(new AuthorityId("RC-AU3"), AuthorityKind.CASE, get(Field.ANCHOR_CITATION), Optional.empty());
    LegalContention legal = new LegalContention(new ContentionId("RC-L1"), 1, ContentionKind.CLAIM, Optional.of(s(Field.LEGAL_HEADING)), s(Field.LEGAL_TEXT),
        List.of(new ExistingLaw(List.of(statute, caseLaw)),
            new NonfrivolousArgument(ArgumentMode.valueOf(get(Field.ARGUMENT_MODE)), s(Field.ARGUMENT_TEXT), List.of(anchor))));

    EvidenceItem evidence = new EvidenceItem(new EvidenceId("RC-EV1"), EvidenceKind.WEB_PAGE, s(Field.EVIDENCE_DESCRIPTION), URI.create(get(Field.EVIDENCE_SOURCE)), Optional.empty(),
        Optional.of(LocalDate.parse(get(Field.EVIDENCE_RETRIEVED))), Optional.of(new Sha256(get(Field.EVIDENCE_DIGEST).repeat(8))), false);
    FactualContention supported = new FactualContention(new FactId("RC-F1"), 1, s(Field.FACT_TEXT), new Evidenced(List.of(new EvidenceLink(evidence, Optional.of(s(Field.EVIDENCE_DERIVATION))))));
    FactualContention anticipated = new FactualContention(new FactId("RC-F2"), 2, s(Field.ANTICIPATED_TEXT),
        new Anticipated(Optional.of(s(Field.ANTICIPATED_WHAT)), Optional.of(s(Field.ANTICIPATED_WHY)), Optional.of(s(Field.ANTICIPATED_PLAN)),
            Optional.of(new SourceRef(get(Field.SOURCE_LABEL), Optional.of(URI.create("evidence/source.md"))))));

    EvidenceItem denying = new EvidenceItem(new EvidenceId("RC-EV2"), EvidenceKind.DOCUMENT_EXCERPTS, s(Field.DENIAL_EVIDENCE_DESCRIPTION), URI.create(get(Field.DENIAL_EVIDENCE_SOURCE)), Optional.empty(),
        Optional.empty(), Optional.empty(), true);
    Denial onEvidence = new Denial(new DenialId("RC-D1"), s(Field.DENIAL_WARRANTED_TEXT), new WarrantedOnEvidence(List.of(new EvidenceLink(denying, Optional.of(s(Field.DENIAL_DERIVATION))))));
    Denial onBelief = new Denial(new DenialId("RC-D2"), s(Field.DENIAL_BELIEF_TEXT), new BeliefOrLackOfInformation(s(Field.BELIEF_WHAT)));

    Body body = new Body(new PurposeStatement(s(Field.PURPOSE)), List.of(legal), List.of(supported, anticipated), new Denials.Some(List.of(onEvidence, onBelief)), List.of(),
        new Verified(new Affidavit(get(Field.AFFIDAVIT_DECLARANT), s(Field.AFFIDAVIT_TEXT))), Optional.of(s(Field.INQUIRY)), Set.of());
    return UnsignedPaper.draft(new Frcp11(), header, body);
  }

  /** The signature of this paper's one signer, over this digest, on the date of the recipe. */
  public Signature signatureOver(Sha256 digest) {
    return new Signature(List.of(new AttorneyOfRecord(get(Field.SIGNER_NAME), new ContactDetails(get(Field.SIGNER_ADDRESS), get(Field.SIGNER_EMAIL), get(Field.SIGNER_TELEPHONE)))),
        LocalDate.parse(get(Field.SIGNATURE_DATE)), digest);
  }

  /** The paper signed over this digest. */
  public SignedPaper<Frcp11> signedOver(Sha256 digest) { return unsigned().sign(signatureOver(digest)); }

  /** The paper signed over the digest of its own document, as a signer's tool computes it. */
  public SignedPaper<Frcp11> signedOverItsOwnContent() { return signedOver(new Rule11Composer().compose(unsigned()).contentDigest()); }
}
