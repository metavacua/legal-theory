package io.github.metavacua.rule11.compose;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Origin;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.document.paper.CategorySentence;
import io.github.metavacua.rule11.document.paper.Category;
import io.github.metavacua.rule11.document.paper.CourtSentence;
import io.github.metavacua.rule11.document.paper.DateSentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.paper.Identity;
import io.github.metavacua.rule11.document.paper.IdentityParagraph;
import io.github.metavacua.rule11.document.paper.MatterSentence;
import io.github.metavacua.rule11.document.paper.ProponentSentence;
import io.github.metavacua.rule11.document.representations.AnchorsSentence;
import io.github.metavacua.rule11.document.representations.ArgumentSentence;
import io.github.metavacua.rule11.document.representations.ArgumentWarrant;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.BeliefDenialsSubsection;
import io.github.metavacua.rule11.document.representations.BeliefSentence;
import io.github.metavacua.rule11.document.representations.DenialsBody;
import io.github.metavacua.rule11.document.representations.DenialsSection;
import io.github.metavacua.rule11.document.representations.DerivationSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.FactualContentionsSection;
import io.github.metavacua.rule11.document.representations.IdentifiedAtSentence;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.IdentifiedSubsection;
import io.github.metavacua.rule11.document.representations.InquiryAccountParagraph;
import io.github.metavacua.rule11.document.representations.InquiryAccountSentence;
import io.github.metavacua.rule11.document.representations.LeadInParagraph;
import io.github.metavacua.rule11.document.representations.LeadInSection;
import io.github.metavacua.rule11.document.representations.LeadInSentence;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionsSection;
import io.github.metavacua.rule11.document.representations.LikelySentence;
import io.github.metavacua.rule11.document.representations.Mode;
import io.github.metavacua.rule11.document.representations.NoDenialsParagraph;
import io.github.metavacua.rule11.document.representations.PlanSentence;
import io.github.metavacua.rule11.document.representations.PurposeParagraph;
import io.github.metavacua.rule11.document.representations.PurposeSection;
import io.github.metavacua.rule11.document.representations.RepresentationsPart;
import io.github.metavacua.rule11.document.representations.SpecificSentence;
import io.github.metavacua.rule11.document.representations.SupportSentence;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.SupportedSubsection;
import io.github.metavacua.rule11.document.representations.WarrantPart;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialsSubsection;
import io.github.metavacua.rule11.document.representations.WarrantedOnEvidenceSentence;
import io.github.metavacua.rule11.document.signature.Capacity;
import io.github.metavacua.rule11.document.signature.ContactSentence;
import io.github.metavacua.rule11.document.signature.SignedParagraph;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.SignedSentence;
import io.github.metavacua.rule11.document.signature.SignerParagraph;
import io.github.metavacua.rule11.document.signature.SignerSentence;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedParagraph;
import io.github.metavacua.rule11.document.signature.VerificationParagraph;
import io.github.metavacua.rule11.document.signature.VerificationSentence;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.SourceRef;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperContent;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Rule11;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Composes the document of a paper from the paper's typed objects. The document has the structure of Rule 11: identity, subdivision (a) in the
 * state the paper is in, subdivision (b) with its four paragraphs. Every switch is exhaustive over a sealed type and has no {@code default}, so a new
 * alternative in the model stops this class compiling until the document says what to do with it.
 *
 * <p>Only a paper under a {@link Rule11} regime has a document, because the document is composed from the words of Rule 11. The state of the paper
 * decides the type of the document: {@code compose(UnsignedPaper)} returns {@code Document<UnsignedPart>} and {@code compose(SignedPaper)} returns
 * {@code Document<SignedPart>}.
 */
public final class Rule11Composer {

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

  public <R extends Rule11> Document<UnsignedPart> compose(UnsignedPaper<R> paper) {
    Body body = paper.body();
    return new Document<>(paper.id().value(), identity(paper.header()),
        new UnsignedPart(new UnsignedParagraph(), verification(paper.id(), body.verification())), representations(paper.id(), body));
  }

  public <R extends Rule11> Document<SignedPart> compose(SignedPaper<R> paper) {
    Body body = paper.body();
    return new Document<>(paper.id().value(), identity(paper.header()),
        signed(paper.id(), paper.signature(), body.verification()), representations(paper.id(), body));
  }

  /** The document of a paper in whichever state it is in. */
  public <R extends Rule11> Document<? extends SignaturePart> compose(Paper<R> paper) {
    return switch (paper) {
      case UnsignedPaper<R> u -> compose(u);
      case SignedPaper<R> s -> compose(s);
    };
  }

  /**
   * The document of a paper that came from a store, whose regime is known only as a {@link io.github.metavacua.rule11.domain.regime.Regime}: present
   * if the regime is a Rule 11 regime, empty if it is not (the words of such a paper's rule have not been read). The paper is rebuilt with the regime
   * at its narrower type, so no unchecked cast is needed.
   */
  public Optional<Document<? extends SignaturePart>> composeIfRule11(Paper<? extends io.github.metavacua.rule11.domain.regime.Regime> paper) {
    return switch (paper) {
      case UnsignedPaper<? extends io.github.metavacua.rule11.domain.regime.Regime> u when u.regime() instanceof Rule11 r ->
          Optional.<Document<? extends SignaturePart>>of(compose(UnsignedPaper.draft(r, u.header(), u.body())));
      case SignedPaper<? extends io.github.metavacua.rule11.domain.regime.Regime> s when s.regime() instanceof Rule11 r ->
          Optional.<Document<? extends SignaturePart>>of(compose(new SignedPaper<>(new PaperContent<>(r, s.header(), s.body()), s.signature())));
      case UnsignedPaper<? extends io.github.metavacua.rule11.domain.regime.Regime> u -> Optional.empty();
      case SignedPaper<? extends io.github.metavacua.rule11.domain.regime.Regime> s -> Optional.empty();
    };
  }

  /** Whether the digest in a signature is the digest of the content of the paper's document: a mechanical test of the binding, not a judgement of the signature. */
  public <R extends Rule11> boolean signatureBinds(SignedPaper<R> paper) { return compose(paper).contentDigest().equals(paper.signature().contentDigest()); }

  // ------------------------------------------------------------------------------------------------ identity

  private Identity identity(Header h) {
    PaperId id = h.id();
    return new Identity(new Content(h.title(), Origin.of(id, "title")),
        new IdentityParagraph(new CategorySentence(category(h.category())),
            h.court().map(court -> new CourtSentence(Datum.of(court.name(), Origin.of(id, "court")))),
            new ProponentSentence(new Content(h.proponent(), Origin.of(id, "proponent"))),
            new DateSentence(Datum.of(DATE.format(h.date()), Origin.of(id, "date")), h.date()),
            new MatterSentence(new Content(h.matter(), Origin.of(id, "matter")))));
  }

  private Category category(PaperCategory c) {
    return switch (c) {
      case PLEADING -> Category.PLEADING;
      case WRITTEN_MOTION -> Category.WRITTEN_MOTION;
      case OTHER_PAPER -> Category.OTHER_PAPER;
      case DISCLOSURE, DISCOVERY_REQUEST, DISCOVERY_RESPONSE, DISCOVERY_OBJECTION, DISCOVERY_MOTION ->
          throw new IllegalArgumentException("a paper of the category " + c + " is outside Rule 11(d)");
    };
  }

  // ------------------------------------------------------------------------------------------------ subdivision (a)

  private SignedPart signed(PaperId id, Signature signature, Verification verification) {
    List<SignerParagraph> signers = new ArrayList<>();
    int i = 0;
    for (Signer s : signature.signers()) {
      i++;
      Origin who = Origin.of(id, "signer[" + i + "]");
      ContactDetails c = s.contact();
      signers.add(new SignerParagraph("a_signer_" + i,
          new SignerSentence(Datum.of(s.name(), new Origin(who.owner(), who.path() + "/name")), capacity(s)),
          new ContactSentence(Datum.of(c.address(), new Origin(who.owner(), who.path() + "/contact/address")),
              Datum.of(c.email(), new Origin(who.owner(), who.path() + "/contact/email")),
              Datum.of(c.telephone(), new Origin(who.owner(), who.path() + "/contact/telephone")))));
    }
    SignedParagraph signed = new SignedParagraph(new SignedSentence(Datum.of(DATE.format(signature.date()), Origin.of(id, "signature/date")),
        Datum.of("sha256:" + signature.contentDigest().hex(), Origin.of(id, "signature/digest"))));
    return new SignedPart(signers, signed, verification(id, verification));
  }

  private Capacity capacity(Signer s) {
    return switch (s) {
      case AttorneyOfRecord a -> Capacity.ATTORNEY_OF_RECORD;
      case UnrepresentedParty p -> Capacity.UNREPRESENTED_PARTY;
    };
  }

  private Optional<VerificationParagraph> verification(PaperId id, Verification v) {
    return switch (v) {
      case NotRequired n -> Optional.empty();
      case Verified verified -> Optional.of(new VerificationParagraph(new VerificationSentence(
          Datum.of(verified.affidavit().declarant(), Origin.of(id, "affidavit/declarant")),
          new Content(verified.affidavit().text(), Origin.of(id, "affidavit/text")))));
    };
  }

  // ------------------------------------------------------------------------------------------------ subdivision (b)

  private RepresentationsPart representations(PaperId id, Body b) {
    return new RepresentationsPart(
        leadIn(id, b.inquiry()),
        new PurposeSection(new PurposeParagraph(new StatementSentence(new Content(b.purpose().text(), Origin.of(id, "purpose"))))),
        new LegalContentionsSection(b.legal().stream().sorted(Comparator.comparingInt(LegalContention::number)).map(this::legalParagraph).toList()),
        factual(b),
        new DenialsSection(denials(id, b.denials())));
  }

  /** The lead-in of (b), which is the rule's words and holds no datum of the paper; and the signer's own account of the inquiry, if the signer gives one. */
  private LeadInSection leadIn(PaperId id, Optional<Statement> inquiry) {
    return new LeadInSection(new LeadInParagraph(new LeadInSentence()),
        inquiry.map(account -> new InquiryAccountParagraph(new InquiryAccountSentence(new Content(account, Origin.of(id, "inquiry"))))));
  }

  // ---- (b)(2)

  private LegalContentionParagraph legalParagraph(LegalContention c) {
    List<WarrantPart> warrants = new ArrayList<>();
    int i = 0;
    for (Warrant w : c.warrants()) {
      i++;
      String at = "warrant[" + i + "]";
      warrants.add(switch (w) {
        case ExistingLaw e -> new ExistingLawWarrant(new ExistingLawSentence(e.authorities().stream().map(a -> citation(a, Origin.of(c.id(), at + "/authorities/" + a.id()))).toList()));
        case NonfrivolousArgument n -> new ArgumentWarrant(mode(n.mode()),
            new ArgumentSentence(new Content(n.argument(), Origin.of(c.id(), at + "/argument"))),
            Optional.of(n.anchors().stream().map(a -> citation(a, Origin.of(c.id(), at + "/anchors/" + a.id()))).toList()).filter(l -> !l.isEmpty()).map(AnchorsSentence::new));
      });
    }
    return new LegalContentionParagraph(c.id().value(), c.number(), c.heading().map(h -> new Content(h, Origin.of(c.id(), "heading"))),
        new StatementSentence(new Content(c.text(), Origin.of(c.id(), "text"))), warrants);
  }

  private Mode mode(ArgumentMode m) {
    return switch (m) {
      case EXTEND -> Mode.EXTENDING;
      case MODIFY -> Mode.MODIFYING;
      case REVERSE -> Mode.REVERSING;
      case ESTABLISH_NEW_LAW -> Mode.ESTABLISHING_NEW_LAW;
    };
  }

  private Datum citation(Authority a, Origin origin) {
    return a.url().map(u -> Datum.linked(a.citation(), origin, u)).orElseGet(() -> Datum.of(a.citation(), origin));
  }

  // ---- (b)(3)

  private FactualContentionsSection factual(Body b) {
    List<SupportedParagraph> supported = new ArrayList<>();
    List<IdentifiedParagraph> identified = new ArrayList<>();
    for (FactualContention f : b.facts().stream().sorted(Comparator.comparingInt(FactualContention::number)).toList()) {
      StatementSentence contention = new StatementSentence(new Content(f.text(), Origin.of(f.id(), "text")));
      switch (f.support()) {
        case Evidenced e -> supported.add(new SupportedParagraph(f.id().value(), f.number(), contention,
            new SupportSentence(e.evidence().stream().map(l -> evidence(Origin.of(f.id(), "support/" + l.item().id()), l.item())).toList()),
            derivations(e.evidence(), path -> Origin.of(f.id(), path))));
        case Anticipated a -> identified.add(new IdentifiedParagraph(f.id().value(), f.number(), contention,
            a.what().map(s -> new SpecificSentence(new Content(s, Origin.of(f.id(), "identification/what")))),
            a.whyLikely().map(s -> new LikelySentence(new Content(s, Origin.of(f.id(), "identification/why")))),
            a.plan().map(s -> new PlanSentence(new Content(s, Origin.of(f.id(), "identification/plan")))),
            a.source().map(s -> new IdentifiedAtSentence(source(f, s)))));
      }
    }
    return new FactualContentionsSection(Optional.of(supported).filter(l -> !l.isEmpty()).map(SupportedSubsection::new),
        Optional.of(identified).filter(l -> !l.isEmpty()).map(IdentifiedSubsection::new));
  }

  /** The means by which each item of evidence yields what the contention states, as the author wrote it: one sentence for each link that has one, in the order of the links. */
  private List<DerivationSentence> derivations(List<EvidenceLink> links, Function<String, Origin> origin) {
    return links.stream().flatMap(l -> l.derivation().map(d -> new DerivationSentence(new Content(d, origin.apply("derivation/" + l.item().id())))).stream()).toList();
  }

  /** The place where an identification is made, as a datum that links to it if the file is known. A sentence begins with it, so its first letter is a capital. */
  private Datum source(FactualContention f, SourceRef s) {
    Origin origin = Origin.of(f.id(), "source");
    String label = Character.toUpperCase(s.label().charAt(0)) + s.label().substring(1);
    return s.href().map(h -> Datum.linked(label, origin, h)).orElseGet(() -> Datum.of(label, origin));
  }

  /**
   * An item of evidence as one value that links to its source: its description and then, in parentheses, what a reader who has only the paper needs in order to find the
   * item and to know that it is the one: its address, if the repository does not hold it (a link is not seen in every format), the day it was read (unless the description
   * already says so), and its SHA-256, the whole of it.
   */
  private Datum evidence(Origin origin, EvidenceItem e) {
    List<String> bits = new ArrayList<>();
    if (!e.heldInRepository()) bits.add(e.source());
    e.retrieved().filter(d -> !e.description().text().contains(d.toString())).ifPresent(d -> bits.add("read on " + d));
    e.digest().ifPresent(d -> bits.add("SHA-256 " + d.hex()));
    String text = bits.isEmpty() ? e.description().text() : e.description().text() + " (" + String.join(", ", bits) + ")";
    return Datum.linked(text, origin, e.source());
  }

  // ---- (b)(4)

  private DenialsBody denials(PaperId id, Denials d) {
    return switch (d) {
      case Denials.None n -> new DenialsBody.Empty();
      case Denials.NoneStated s -> new DenialsBody.Stated(new NoDenialsParagraph(new StatementSentence(new Content(s.statement(), Origin.of(id, "denials")))));
      case Denials.Some some -> {
        List<WarrantedDenialParagraph> warranted = new ArrayList<>();
        List<BeliefDenialParagraph> belief = new ArrayList<>();
        int n = 0;
        for (Denial denial : some.denials()) {
          n++;
          StatementSentence text = new StatementSentence(new Content(denial.denies(), Origin.of(denial.id(), "denies")));
          switch (denial.basis()) {
            case WarrantedOnEvidence w -> warranted.add(new WarrantedDenialParagraph(denial.id().value(), n, text,
                new WarrantedOnEvidenceSentence(w.evidence().stream().map(l -> evidence(Origin.of(denial.id(), "support/" + l.item().id()), l.item())).toList()),
                derivations(w.evidence(), path -> Origin.of(denial.id(), path))));
            case BeliefOrLackOfInformation b -> belief.add(new BeliefDenialParagraph(denial.id().value(), n, text,
                new BeliefSentence(new Content(b.identification(), Origin.of(denial.id(), "identification/what")))));
          }
        }
        yield new DenialsBody.Listed(Optional.of(warranted).filter(l -> !l.isEmpty()).map(WarrantedDenialsSubsection::new),
            Optional.of(belief).filter(l -> !l.isEmpty()).map(BeliefDenialsSubsection::new));
      }
    };
  }
}
