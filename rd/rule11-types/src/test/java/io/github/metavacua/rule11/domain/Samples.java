package io.github.metavacua.rule11.domain;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialBasis;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactSupport;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.AuthorityId;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.EvidenceLinks;

/**
 * Small builders of the model's objects, for tests that need a paper that the shared fixtures do not have. Every name, address and text is a placeholder
 * that says it is one, and every e-mail address is in the reserved {@code .invalid} domain.
 */
public final class Samples {

  private Samples() { }

  public static Statement s(String text) { return Statement.of(text); }

  public static ContactDetails contact(String who) {
    return new ContactDetails("1 Placeholder Way (" + who + ")", who.toLowerCase(java.util.Locale.ROOT).replace(' ', '.') + "@example.invalid", "+0 000 000 0000");
  }

  public static AttorneyOfRecord attorney(String name) { return new AttorneyOfRecord(name, contact(name)); }

  public static UnrepresentedParty party(String name) { return new UnrepresentedParty(name, contact(name)); }

  /** An authority with no link. */
  public static Authority authority(String id, String citation) { return new Authority(new AuthorityId(id), AuthorityKind.STATUTE, citation, Optional.empty()); }

  /** An authority with a link. */
  public static Authority linkedAuthority(String id, String citation, String url) { return new Authority(new AuthorityId(id), AuthorityKind.CASE, citation, Optional.of(URI.create(url))); }

  /** An item of evidence with only a description and a source. */
  public static EvidenceItem evidence(String id, String description) { return evidence(id, description, Optional.empty(), Optional.empty()); }

  public static EvidenceItem evidence(String id, String description, Optional<LocalDate> retrieved, Optional<Sha256> digest) {
    return new EvidenceItem(new EvidenceId(id), EvidenceKind.WEB_PAGE, s(description), URI.create("https://example.invalid/" + id), Optional.empty(), retrieved, digest, false);
  }

  /** An item of evidence that the repository does not hold, at a content address, with its digest: the address is the digest, and names nothing that a reader can fetch. */
  public static EvidenceItem archive(String id, String description, Sha256 digest) {
    return new EvidenceItem(new EvidenceId(id), EvidenceKind.RECORD_ARCHIVE, s(description), URI.create("ni:///sha-256;" + id), Optional.empty(), Optional.empty(), Optional.of(digest), false);
  }

  /** An item of evidence that the repository holds, so that it is at a path of the repository and the paper shows no address for it. */
  public static EvidenceItem heldEvidence(String id, String description) {
    return new EvidenceItem(new EvidenceId(id), EvidenceKind.COMPILED_FINDINGS, s(description), URI.create("evidence/" + id + ".md"), Optional.empty(), Optional.empty(), Optional.empty(), true);
  }

  public static Evidenced evidenced(EvidenceItem... items) {
    return new Evidenced(java.util.Arrays.stream(items).map(EvidenceLinks::of).toList());
  }

  public static LegalContention legal(String id, int number, String text, Warrant... warrants) {
    return new LegalContention(new ContentionId(id), number, ContentionKind.CLAIM, Optional.empty(), s(text), List.of(warrants));
  }

  public static FactualContention fact(String id, int number, String text, FactSupport support) { return new FactualContention(new FactId(id), number, s(text), support); }

  public static Denial denial(String id, String text, DenialBasis basis) { return new Denial(new DenialId(id), s(text), basis); }

  public static SupportsLink link(String legalId, String factId) { return new SupportsLink(new ContentionId(legalId), new FactId(factId), LinkBasis.AUTHOR_STATED); }

  /** The legal contention with this id, as a contention that a text names. */
  public static ContentionRef legalRef(String id) { return new ContentionRef.Legal(new ContentionId(id)); }

  /** The factual contention with this id, as a contention that a text names. */
  public static ContentionRef factRef(String id) { return new ContentionRef.Factual(new FactId(id)); }

  /** The text of the first contention names the second. */
  public static Reference names(ContentionRef from, ContentionRef to) { return new Reference(from, to); }

  public static Header header(String paperId, PaperCategory category) {
    return new Header(new PaperId(paperId), category, s("A title for " + paperId + " (a placeholder)"), Optional.of(new Court("A placeholder court")),
        s("A matter for " + paperId + " (a placeholder)"), s("A. Proponent (a placeholder)"), LocalDate.of(2000, 1, 1));
  }

  public static Body body(List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links, Verification verification) {
    return new Body(new PurposeStatement(s("This paper is a test sample.")), legal, facts, denials, links, verification);
  }

  /** A body whose contentions name these others, in the same way as the other builders make a body. */
  public static Body body(List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links, Set<Reference> references) {
    return new Body(new PurposeStatement(s("This paper is a test sample.")), legal, facts, denials, links, new NotRequired(), Optional.empty(), references);
  }

  /** A body with nothing under (b)(2), (b)(3) and (b)(4). */
  public static Body emptyBody() { return body(List.of(), List.of(), new Denials.None(), List.of(), new NotRequired()); }

  /** A body with these facts and nothing else. */
  public static Body bodyOfFacts(FactualContention... facts) { return body(List.of(), List.of(facts), new Denials.None(), List.of(), new NotRequired()); }

  /** A body with these denials and nothing else. */
  public static Body bodyOfDenials(Denial... denials) { return body(List.of(), List.of(), new Denials.Some(List.of(denials)), List.of(), new NotRequired()); }

  /** A body with these legal contentions and nothing else. */
  public static Body bodyOfLegal(LegalContention... legal) { return body(List.of(legal), List.of(), new Denials.None(), List.of(), new NotRequired()); }

  /** An unsigned pleading under Rule 11 with this body. */
  public static UnsignedPaper<Frcp11> pleading(Body body) { return UnsignedPaper.draft(new Frcp11(), header("S1", PaperCategory.PLEADING), body); }

  /** An unsigned paper of this category under this regime, with this body. */
  public static <R extends Regime> UnsignedPaper<R> paperOf(R regime, PaperCategory category, Body body) { return UnsignedPaper.draft(regime, header("S1", category), body); }
}
