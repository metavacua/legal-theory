package io.github.metavacua.rule11.persistence.row;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialBasis;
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
import io.github.metavacua.rule11.domain.factual.FactSupport;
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
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.paper.PaperContent;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.signature.Affidavit;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The way in: turns the rows of one paper into the paper. It is pure: it reads no database and imports no JDBC. Every domain object is made by calling its
 * public constructor, so every invariant of the model is checked on the way in, and a row set that could not have been built as objects is refused with a
 * {@link CorruptStoreException} that says which row and why. Nothing is repaired, skipped or defaulted.
 *
 * <p>A switch over a column that holds the name of an alternative ({@code state}, {@code verification}, {@code kind}, {@code basis}) has a {@code default} that
 * throws, because the selector is open: any string can be in a database. Rows that the model would have to drop are refused as well: an affidavit for a
 * paper that is not verified, a signature for a paper that is not signed, a source for the identification of a contention that has evidence.
 */
public final class RowsToPaper {

  private final RegimeCatalogue regimes;

  public RowsToPaper(RegimeCatalogue regimes) {
    this.regimes = Objects.requireNonNull(regimes, "regimes");
  }

  /** The paper that the rows hold, in the state they say it is in, under the regime that the catalogue knows by the id the paper names. */
  public Paper<? extends Regime> paper(PaperRows rows) {
    Objects.requireNonNull(rows, "rows");
    return at("paper " + rows.paper().id(), () -> new Reading(rows).paper());
  }

  // ------------------------------------------------------------------------------------------------ small helpers

  /**
   * Runs a construction and says which row it was for if the model refuses it: a constructor of the model refuses with an {@link IllegalArgumentException}, and this
   * class refuses with a {@link CorruptStoreException}. Any other exception is a mistake in the program, not a fact about the store, and passes through as it is.
   */
  private static <T> T at(String what, Supplier<T> build) {
    try {
      return build.get();
    } catch (IllegalArgumentException | CorruptStoreException e) {
      throw new CorruptStoreException(what + ": " + e.getMessage(), e);
    }
  }

  private static CorruptStoreException corrupt(String message) {
    return new CorruptStoreException(message);
  }

  private static <E extends Enum<E>> E enumOf(Class<E> type, String column, String value) {
    for (E constant : type.getEnumConstants()) if (constant.name().equals(value)) return constant;
    throw corrupt(column + " is '" + value + "', which is none of " + Arrays.toString(type.getEnumConstants()));
  }

  private static Statement statement(String column, String text) {
    try {
      return Statement.of(text);
    } catch (IllegalArgumentException e) {
      throw new CorruptStoreException(column + ": " + e.getMessage(), e);
    }
  }

  private static Optional<Statement> optionalStatement(String column, Optional<String> text) {
    return text.map(t -> statement(column, t));
  }

  private static LocalDate date(String column, String text) {
    try {
      return LocalDate.parse(text);
    } catch (DateTimeParseException e) {
      throw new CorruptStoreException(column + " is '" + text + "', which is not a date (yyyy-mm-dd)", e);
    }
  }

  private static Sha256 digest(String column, String hex) {
    try {
      return new Sha256(hex);
    } catch (IllegalArgumentException e) {
      throw new CorruptStoreException(column + ": " + e.getMessage(), e);
    }
  }

  private static boolean held(int value) {
    return switch (value) {
      case 0 -> false;
      case 1 -> true;
      default -> throw corrupt("evidence.held_in_repository is " + value + ", which is neither 0 nor 1");
    };
  }

  private static <K, V> Map<K, List<V>> group(List<V> rows, Function<V, K> key) {
    return rows.stream().collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.toList()));
  }

  // ------------------------------------------------------------------------------------------------ one reading of one paper

  /** One reading of one paper: the rows, and the authorities and items of evidence made from them once, so that contentions that cite one share it. */
  private final class Reading {

    private final PaperRows rows;
    private final Map<String, Authority> authorities = new HashMap<>();
    private final Map<String, EvidenceItem> items = new HashMap<>();

    Reading(PaperRows rows) {
      this.rows = rows;
      for (AuthorityRow row : rows.authorities()) authorities.put(row.id(), at("authority " + row.id(), () -> authority(row)));
      for (EvidenceRow row : rows.evidence()) items.put(row.id(), at("evidence " + row.id(), () -> item(row)));
    }

    // ---- the paper

    Paper<? extends Regime> paper() {
      PaperRow p = rows.paper();
      Regime regime = regimes.find(p.regimeId())
          .orElseThrow(() -> corrupt("the paper is presented under the regime '" + p.regimeId() + "', which the catalogue does not know"));
      Header header = new Header(new PaperId(p.id()), enumOf(PaperCategory.class, "paper.category", p.category()), statement("paper.title", p.title()),
          p.court().map(Court::new), statement("paper.matter", p.matter()), statement("paper.proponent", p.proponent()), date("paper.doc_date", p.docDate()));
      Body body = new Body(new PurposeStatement(statement("paper.purpose_text", p.purposeText())), legal(), facts(), denials(), links(), verification(),
          optionalStatement("paper.inquiry_text", p.inquiryText()), references());
      PaperContent<Regime> content = new PaperContent<>(regime, header, body);
      return switch (p.state()) {
        case "UNSIGNED" -> {
          if (rows.signature().isPresent() || !rows.signers().isEmpty()) throw corrupt("the paper is UNSIGNED and has a signature or a signer");
          yield new UnsignedPaper<>(content);
        }
        case "SIGNED" -> new SignedPaper<>(content, signature());
        default -> throw corrupt("paper.state is '" + p.state() + "', which is neither UNSIGNED nor SIGNED");
      };
    }

    private Verification verification() {
      PaperRow p = rows.paper();
      return switch (p.verification()) {
        case "NOT_REQUIRED" -> {
          if (rows.affidavit().isPresent()) throw corrupt("the paper is NOT_REQUIRED to be verified and has an affidavit");
          yield new NotRequired();
        }
        case "VERIFIED" -> {
          AffidavitRow a = rows.affidavit().orElseThrow(() -> corrupt("the paper is VERIFIED and has no affidavit"));
          yield at("affidavit", () -> new Verified(new Affidavit(a.declarant(), statement("affidavit.text", a.text()))));
        }
        default -> throw corrupt("paper.verification is '" + p.verification() + "', which is neither NOT_REQUIRED nor VERIFIED");
      };
    }

    // ---- the signature

    private Signature signature() {
      SignatureRow s = rows.signature().orElseThrow(() -> corrupt("the paper is SIGNED and has no signature"));
      List<Signer> signers = rows.signers().stream().map(this::signer).toList();
      if (signers.isEmpty()) throw corrupt("the paper is SIGNED and has no signer");
      return at("signature", () -> new Signature(signers, date("signature.signed_on", s.signedOn()), digest("signature.content_sha256", s.contentSha256())));
    }

    private Signer signer(SignerRow r) {
      return at("signer " + r.id(), () -> buildSigner(r));
    }

    private Signer buildSigner(SignerRow r) {
      ContactDetails contact = new ContactDetails(r.address(), r.email(), r.telephone());
      return switch (r.kind()) {
        case "ATTORNEY_OF_RECORD" -> new AttorneyOfRecord(r.name(), contact);
        case "UNREPRESENTED_PARTY" -> new UnrepresentedParty(r.name(), contact);
        default -> throw corrupt("signer.kind is '" + r.kind() + "', which is neither ATTORNEY_OF_RECORD nor UNREPRESENTED_PARTY");
      };
    }

    // ---- (b)(2)

    private Authority authority(AuthorityRow r) {
      return new Authority(new AuthorityId(r.id()), enumOf(AuthorityKind.class, "authority.kind", r.kind()), r.citation(), r.url());
    }

    private List<LegalContention> legal() {
      Map<String, List<WarrantRow>> warrantsOf = group(rows.warrants(), WarrantRow::legalContentionId);
      Map<Long, List<WarrantAuthorityRow>> authoritiesOf = group(rows.warrantAuthorities(), WarrantAuthorityRow::warrantId);
      List<LegalContention> out = new ArrayList<>();
      for (LegalContentionRow r : rows.legal()) {
        out.add(at("legal contention " + r.id(), () -> {
          ContentionId id = new ContentionId(r.id());
          List<Warrant> warrants = warrantsOf.getOrDefault(r.id(), List.of()).stream().map(w -> warrant(w, authoritiesOf)).toList();
          if (warrants.isEmpty()) throw corrupt("it has no warrant");
          return new LegalContention(id, r.seq(), enumOf(ContentionKind.class, "legal_contention.kind", r.kind()),
              optionalStatement("legal_contention.heading", r.heading()), statement("legal_contention.text", r.text()), warrants);
        }));
      }
      return out;
    }

    private Warrant warrant(WarrantRow w, Map<Long, List<WarrantAuthorityRow>> authoritiesOf) {
      return at("warrant " + w.id(), () -> buildWarrant(w, authoritiesOf.getOrDefault(w.id(), List.of()).stream().map(a -> authorityNamed(a.authorityId())).toList()));
    }

    private Warrant buildWarrant(WarrantRow w, List<Authority> cited) {
      return switch (w.kind()) {
        case "EXISTING_LAW" -> {
          if (w.mode().isPresent() || w.argument().isPresent()) throw corrupt("a warrant of existing law has a mode or an argument");
          if (cited.isEmpty()) throw corrupt("a warrant of existing law cites no authority");
          yield new ExistingLaw(cited);
        }
        case "ARGUMENT" -> new NonfrivolousArgument(
            enumOf(ArgumentMode.class, "warrant.mode", w.mode().orElseThrow(() -> corrupt("an argument has no mode"))),
            statement("warrant.argument", w.argument().orElseThrow(() -> corrupt("an argument has no statement"))), cited);
        default -> throw corrupt("warrant.kind is '" + w.kind() + "', which is neither EXISTING_LAW nor ARGUMENT");
      };
    }

    private Authority authorityNamed(String id) {
      Authority authority = authorities.get(id);
      if (authority == null) throw corrupt("it cites the authority '" + id + "', which the store does not have");
      return authority;
    }

    // ---- (b)(3)

    private EvidenceItem item(EvidenceRow r) {
      return new EvidenceItem(new EvidenceId(r.id()), enumOf(EvidenceKind.class, "evidence.kind", r.kind()), statement("evidence.description", r.description()),
          r.source(), r.locator(), r.retrieved().map(d -> date("evidence.retrieved", d)), r.sha256().map(d -> digest("evidence.sha256", d)), held(r.heldInRepository()));
    }

    private EvidenceLink link(String evidenceId, Optional<String> derivation, String column) {
      EvidenceItem item = items.get(evidenceId);
      if (item == null) throw corrupt("it cites the evidence '" + evidenceId + "', which the store does not have");
      return new EvidenceLink(item, optionalStatement(column, derivation));
    }

    private List<FactualContention> facts() {
      Map<String, List<FactEvidenceRow>> evidenceOf = group(rows.factEvidence(), FactEvidenceRow::factId);
      Map<String, List<IdentificationRow>> identificationsOf = group(rows.identifications(), IdentificationRow::factId);
      Map<String, List<FactTopicRow>> topicsOf = group(rows.factTopics(), FactTopicRow::factId);
      List<FactualContention> out = new ArrayList<>();
      for (FactualContentionRow r : rows.facts()) {
        out.add(at("factual contention " + r.id(), () -> new FactualContention(new FactId(r.id()), r.seq(), statement("factual_contention.text", r.text()),
            support(evidenceOf.getOrDefault(r.id(), List.of()), identificationsOf.getOrDefault(r.id(), List.of())),
            topicsOf.getOrDefault(r.id(), List.of()).stream().map(FactTopicRow::topic).collect(Collectors.toSet()))));
      }
      return out;
    }

    /**
     * A contention has evidentiary support or is specifically so identified, and not both: a contention with rows of evidence is evidenced, one with the row of an
     * identification is anticipated, and one with neither or with both is refused.
     */
    private FactSupport support(List<FactEvidenceRow> evidence, List<IdentificationRow> identifications) {
      if (identifications.size() > 1) throw corrupt("it has " + identifications.size() + " identifications, and a contention is specifically so identified once");
      if (evidence.isEmpty()) {
        if (identifications.isEmpty()) throw corrupt("it has neither evidence nor an identification");
        IdentificationRow i = identifications.get(0);
        return new Anticipated(optionalStatement("identification.what", i.what()), optionalStatement("identification.why_likely", i.whyLikely()),
            optionalStatement("identification.plan", i.plan()), source(i));
      }
      if (!identifications.isEmpty()) throw corrupt("it has evidence and is specifically so identified: a contention has evidentiary support or is identified, not both");
      return new Evidenced(evidence.stream().map(e -> link(e.evidenceId(), e.derivation(), "fact_evidence.derivation")).toList());
    }

    private Optional<SourceRef> source(IdentificationRow identification) {
      if (identification.sourceRef().isEmpty()) {
        if (identification.sourceHref().isPresent()) throw corrupt("its identification has a link and no source");
        return Optional.empty();
      }
      return Optional.of(new SourceRef(identification.sourceRef().get(), identification.sourceHref()));
    }

    private List<SupportsLink> links() {
      List<SupportsLink> out = new ArrayList<>();
      for (SupportsEdgeRow e : rows.edges())
        out.add(at("link " + e.legalId() + " -> " + e.factId(),
            () -> new SupportsLink(new ContentionId(e.legalId()), new FactId(e.factId()), enumOf(LinkBasis.class, "supports_edge.basis", e.basis()))));
      return out;
    }

    /**
     * The references of the paper. A row has the ids of the two contentions, and an id names one thing in a paper, so the contentions of the paper say which kind each end is: a
     * row whose id is not the id of a legal or a factual contention of the paper is refused.
     */
    private Set<Reference> references() {
      Map<String, ContentionRef> contentions = new HashMap<>();
      for (LegalContentionRow r : rows.legal()) contentions.put(r.id(), new ContentionRef.Legal(new ContentionId(r.id())));
      for (FactualContentionRow r : rows.facts()) contentions.put(r.id(), new ContentionRef.Factual(new FactId(r.id())));
      Set<Reference> out = new HashSet<>();
      for (ReferenceRow r : rows.references()) {
        Reference reference = at("reference " + r.fromId() + " -> " + r.toId(), () -> new Reference(named(contentions, r.fromId()), named(contentions, r.toId())));
        if (!out.add(reference)) throw corrupt("the store names " + r.fromId() + " -> " + r.toId() + " twice, and a reference is typed once");
      }
      return out;
    }

    private ContentionRef named(Map<String, ContentionRef> contentions, String id) {
      ContentionRef contention = contentions.get(id);
      if (contention == null) throw corrupt("it names the contention '" + id + "', which the paper does not have");
      return contention;
    }

    // ---- (b)(4)

    private Denials denials() {
      Optional<String> statement = rows.paper().denialsStatement();
      if (rows.denials().isEmpty()) return statement.isEmpty() ? new Denials.None() : new Denials.NoneStated(statement("paper.denials_statement", statement.get()));
      if (statement.isPresent()) throw corrupt("the paper states that it denies nothing and also lists denials");
      Map<String, List<DenialEvidenceRow>> evidenceOf = group(rows.denialEvidence(), DenialEvidenceRow::denialId);
      Map<String, List<DenialIdentificationRow>> identificationOf = group(rows.denialIdentifications(), DenialIdentificationRow::denialId);
      List<Denial> out = new ArrayList<>();
      for (DenialRow r : rows.denials()) {
        out.add(at("denial " + r.id(), () -> new Denial(new DenialId(r.id()), statement("denial.denies", r.denies()),
            basis(r, evidenceOf.getOrDefault(r.id(), List.of()), identificationOf.getOrDefault(r.id(), List.of())))));
      }
      return new Denials.Some(out);
    }

    private DenialBasis basis(DenialRow r, List<DenialEvidenceRow> evidence, List<DenialIdentificationRow> identification) {
      return switch (r.basis()) {
        case "WARRANTED_ON_EVIDENCE" -> {
          if (!identification.isEmpty()) throw corrupt("a denial warranted on the evidence has an identification as well");
          if (evidence.isEmpty()) throw corrupt("a denial warranted on the evidence cites no evidence");
          yield new WarrantedOnEvidence(evidence.stream().map(e -> link(e.evidenceId(), e.derivation(), "denial_evidence.derivation")).toList());
        }
        case "BELIEF_OR_LACK_OF_INFORMATION" -> {
          if (!evidence.isEmpty()) throw corrupt("a denial based on belief or a lack of information cites evidence as well");
          if (identification.size() != 1) throw corrupt("a denial based on belief or a lack of information has " + identification.size() + " identifications, not one");
          DenialIdentificationRow i = identification.get(0);
          yield new BeliefOrLackOfInformation(statement("denial_identification.what", i.what()));
        }
        default -> throw corrupt("denial.basis is '" + r.basis() + "', which is neither WARRANTED_ON_EVIDENCE nor BELIEF_OR_LACK_OF_INFORMATION");
      };
    }
  }
}
