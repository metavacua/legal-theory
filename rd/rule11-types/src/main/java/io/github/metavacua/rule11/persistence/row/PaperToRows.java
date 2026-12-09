package io.github.metavacua.rule11.persistence.row;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiFunction;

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
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The way out: the rows of the store that hold a paper in the state it is in. It does not check the paper, since a paper that exists has passed the
 * constructors of the model. It checks what the store cannot hold and refuses it with {@link UnstorablePaperException}, because the store never changes a
 * paper to make it fit: an authority or an item of evidence that two parts of the paper give different content under one id (the store has one row per id),
 * the same authority or item cited twice by one warrant or contention, the same link twice, a regime the catalogue does not know or whose safe harbor is not
 * a number of days, a date outside the years 0000 to 9999.
 *
 * <p>Every switch over a sealed type of the model is exhaustive and has no {@code default}.
 */
public final class PaperToRows {

  private final RegimeCatalogue regimes;

  public PaperToRows(RegimeCatalogue regimes) {
    this.regimes = Objects.requireNonNull(regimes, "regimes");
  }

  /** The rows of a paper, including the authorities and the items of evidence that it cites. */
  public PaperRows paper(Paper<? extends Regime> paper) {
    Objects.requireNonNull(paper, "paper");
    return new Writing(paper.id().value()).rows(paper);
  }

  /** The rows that record the signing of the paper with this id: the signers of the signature, in order, and the signature. */
  public SigningRows signing(PaperId id, Signature signature) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(signature, "signature");
    Writing writing = new Writing(id.value());
    SignatureRow row = writing.signature(signature);
    return new SigningRows(id.value(), writing.signers, row);
  }

  /** The rows of the regime a paper is presented under, which the catalogue names: what the scope triggers of the schema read. */
  public RegimeRows regime(Regime regime) {
    Objects.requireNonNull(regime, "regime");
    return regime(regimeId(regime), regime);
  }

  /** The rows of a regime that is stored under an id. The store records a safe harbor, as a number of days, for a regime that has one, and none for a regime that has none. */
  public RegimeRows regime(String id, Regime regime) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(regime, "regime");
    OptionalInt days = regime instanceof HasSafeHarbor harbor ? OptionalInt.of(days(id, harbor.safeHarbor())) : OptionalInt.empty();
    return new RegimeRows(new RegimeRow(id, regime.improperPurposeScope().name(), days, regime.sourceStatus().name()),
        regime.excludedCategories().stream().map(Enum::name).sorted().map(category -> new RegimeExcludedCategoryRow(id, category)).toList());
  }

  private static int days(String id, Period period) {
    if (period.getYears() != 0 || period.getMonths() != 0 || period.getDays() < 1)
      throw new UnstorablePaperException("the safe harbor of the regime " + id + " is " + period + ", which is not a number of days");
    return period.getDays();
  }

  private String regimeId(Regime regime) {
    try {
      return regimes.idOf(regime);
    } catch (IllegalArgumentException e) {
      throw new UnstorablePaperException(e.getMessage(), e);
    }
  }

  private static String date(String column, LocalDate date) {
    if (date.getYear() < 0 || date.getYear() > 9999)
      throw new UnstorablePaperException(column + " is " + date + ", and the store holds the years 0000 to 9999");
    return date.toString();
  }

  /** One writing of one paper: the rows collected so far. A paper is written once, so the state is not shared between calls. */
  private final class Writing {

    private final String paperId;
    private final Map<String, AuthorityRow> authorities = new LinkedHashMap<>();
    private final Map<String, EvidenceRow> evidence = new LinkedHashMap<>();
    private final List<SignerRow> signers = new ArrayList<>();
    private final List<LegalContentionRow> legal = new ArrayList<>();
    private final List<WarrantRow> warrants = new ArrayList<>();
    private final List<WarrantAuthorityRow> warrantAuthorities = new ArrayList<>();
    private final List<FactualContentionRow> facts = new ArrayList<>();
    private final List<FactTopicRow> factTopics = new ArrayList<>();
    private final List<FactEvidenceRow> factEvidence = new ArrayList<>();
    private final List<IdentificationRow> identifications = new ArrayList<>();
    private final List<SupportsEdgeRow> edges = new ArrayList<>();
    private final Set<List<String>> linked = new HashSet<>();
    private final List<ReferenceRow> references = new ArrayList<>();
    private final List<DenialRow> denials = new ArrayList<>();
    private final List<DenialEvidenceRow> denialEvidence = new ArrayList<>();
    private final List<DenialIdentificationRow> denialIdentifications = new ArrayList<>();
    private long warrantNumber;

    Writing(String paperId) {
      this.paperId = paperId;
    }

    PaperRows rows(Paper<? extends Regime> paper) {
      Header header = paper.header();
      Body body = paper.body();

      String state;
      Optional<SignatureRow> signature;
      switch (paper) {
        case UnsignedPaper<?> unsigned -> {
          state = "UNSIGNED";
          signature = Optional.empty();
        }
        case SignedPaper<?> signed -> {
          state = "SIGNED";
          signature = Optional.of(signature(signed.signature()));
        }
      }

      String verification;
      Optional<AffidavitRow> affidavit;
      switch (body.verification()) {
        case NotRequired notRequired -> {
          verification = "NOT_REQUIRED";
          affidavit = Optional.empty();
        }
        case Verified verified -> {
          verification = "VERIFIED";
          affidavit = Optional.of(new AffidavitRow(paperId, verified.affidavit().declarant(), verified.affidavit().text().text()));
        }
      }

      Optional<String> denialsStatement;
      switch (body.denials()) {
        case Denials.None none -> denialsStatement = Optional.empty();
        case Denials.NoneStated stated -> denialsStatement = Optional.of(stated.statement().text());
        case Denials.Some some -> {
          denialsStatement = Optional.empty();
          for (Denial denial : some.denials()) denial(denial);
        }
      }

      for (LegalContention contention : body.legal()) legal(contention);
      for (FactualContention fact : body.facts()) fact(fact);
      for (SupportsLink link : body.links()) link(link);
      references(body.references());

      PaperRow row = new PaperRow(paperId, regimeId(paper.regime()), header.category().name(), header.title().text(), header.court().map(Court::name),
          header.matter().text(), header.proponent().text(), date("paper.doc_date", header.date()), body.purpose().text().text(), body.inquiry().map(Statement::text), denialsStatement,
          verification, state);
      return new PaperRows(row, signers, signature, affidavit, List.copyOf(authorities.values()), List.copyOf(evidence.values()), legal, warrants,
          warrantAuthorities, facts, factTopics, factEvidence, identifications, edges, references, denials, denialEvidence, denialIdentifications);
    }

    // ---- the signature

    private SignatureRow signature(Signature signature) {
      for (Signer signer : signature.signers()) {
        String kind = switch (signer) {
          case AttorneyOfRecord attorney -> "ATTORNEY_OF_RECORD";
          case UnrepresentedParty party -> "UNREPRESENTED_PARTY";
        };
        signers.add(new SignerRow(0, paperId, kind, signer.name(), signer.contact().address(), signer.contact().email(), signer.contact().telephone()));
      }
      return new SignatureRow(paperId, date("signature.signed_on", signature.date()), signature.contentDigest().hex());
    }

    // ---- (b)(2)

    private void legal(LegalContention contention) {
      String id = contention.id().value();
      legal.add(new LegalContentionRow(id, paperId, contention.number(), contention.kind().name(), contention.heading().map(Statement::text),
          contention.text().text()));
      for (Warrant warrant : contention.warrants()) {
        long number = ++warrantNumber;
        switch (warrant) {
          case ExistingLaw existing -> {
            warrants.add(new WarrantRow(number, id, "EXISTING_LAW", Optional.empty(), Optional.empty()));
            authorities(number, "the existing-law warrant of the legal contention " + id, existing.authorities());
          }
          case NonfrivolousArgument argument -> {
            warrants.add(new WarrantRow(number, id, "ARGUMENT", Optional.of(argument.mode().name()), Optional.of(argument.argument().text())));
            authorities(number, "the argument warrant of the legal contention " + id, argument.anchors());
          }
        }
      }
    }

    private void authorities(long warrant, String where, List<Authority> cited) {
      Set<String> seen = new HashSet<>();
      for (Authority authority : cited) {
        AuthorityRow row = authority(authority);
        if (!seen.add(row.id()))
          throw new UnstorablePaperException(where + " cites the authority " + row.id() + " twice, and the store holds each authority of a warrant once");
        warrantAuthorities.add(new WarrantAuthorityRow(warrant, row.id()));
      }
    }

    private AuthorityRow authority(Authority authority) {
      AuthorityRow row = new AuthorityRow(authority.id().value(), authority.kind().name(), authority.citation(), authority.url());
      AuthorityRow known = authorities.putIfAbsent(row.id(), row);
      if (known != null && !known.equals(row))
        throw new UnstorablePaperException("the paper has two different authorities with the id " + row.id() + ", and the store holds one per id");
      return row;
    }

    // ---- (b)(3)

    private void fact(FactualContention fact) {
      String id = fact.id().value();
      facts.add(new FactualContentionRow(id, paperId, fact.number(), fact.text().text()));
      for (String topic : fact.topics().stream().sorted().toList()) factTopics.add(new FactTopicRow(id, topic));
      switch (fact.support()) {
        case Evidenced evidenced ->
            factEvidence.addAll(links("the factual contention " + id, evidenced.evidence(), (evidenceId, derivation) -> new FactEvidenceRow(id, evidenceId, derivation)));
        case Anticipated anticipated -> identifications.add(new IdentificationRow(id, anticipated.what().map(Statement::text), anticipated.whyLikely().map(Statement::text),
            anticipated.plan().map(Statement::text), anticipated.source().map(SourceRef::label), anticipated.source().flatMap(SourceRef::href)));
      }
    }

    /** The rows for the items of evidence that a contention or a denial cites, each made from the id of the item and the derivation that the link states. */
    private <R> List<R> links(String where, List<EvidenceLink> cited, BiFunction<String, Optional<String>, R> row) {
      Set<String> seen = new HashSet<>();
      List<R> out = new ArrayList<>();
      for (EvidenceLink link : cited) {
        EvidenceRow item = evidence(link.item());
        if (!seen.add(item.id()))
          throw new UnstorablePaperException(where + " cites the evidence " + item.id() + " twice, and the store holds each item of evidence of a contention once");
        out.add(row.apply(item.id(), link.derivation().map(Statement::text)));
      }
      return out;
    }

    private EvidenceRow evidence(EvidenceItem item) {
      EvidenceRow row = new EvidenceRow(item.id().value(), item.kind().name(), item.description().text(), item.source(), item.locator(),
          item.retrieved().map(d -> date("evidence.retrieved", d)), item.digest().map(d -> d.hex()), item.heldInRepository() ? 1 : 0);
      EvidenceRow known = evidence.putIfAbsent(row.id(), row);
      if (known != null && !known.equals(row))
        throw new UnstorablePaperException("the paper has two different items of evidence with the id " + row.id() + ", and the store holds one per id");
      return row;
    }

    private void link(SupportsLink link) {
      SupportsEdgeRow row = new SupportsEdgeRow(link.legal().value(), link.fact().value(), link.basis().name());
      if (!linked.add(List.of(row.legalId(), row.factId())))
        throw new UnstorablePaperException("the paper links " + row.legalId() + " to " + row.factId() + " twice, and the store holds one link for a pair");
      edges.add(row);
    }

    /** The references of the paper, in the order of the ids that they join: a set has no order, and the rows have one, so that the same paper is always written the same way. */
    private void references(Set<Reference> named) {
      named.stream().map(r -> new ReferenceRow(paperId, r.from().id().value(), r.to().id().value()))
          .sorted(Comparator.comparing(ReferenceRow::fromId).thenComparing(ReferenceRow::toId)).forEach(references::add);
    }

    // ---- (b)(4)

    private void denial(Denial denial) {
      String id = denial.id().value();
      switch (denial.basis()) {
        case WarrantedOnEvidence warranted -> {
          denials.add(new DenialRow(id, paperId, denial.denies().text(), "WARRANTED_ON_EVIDENCE"));
          denialEvidence.addAll(links("the denial " + id, warranted.evidence(), (evidenceId, derivation) -> new DenialEvidenceRow(id, evidenceId, derivation)));
        }
        case BeliefOrLackOfInformation belief -> {
          denials.add(new DenialRow(id, paperId, denial.denies().text(), "BELIEF_OR_LACK_OF_INFORMATION"));
          denialIdentifications.add(new DenialIdentificationRow(id, belief.identification().text()));
        }
      }
    }
  }
}
