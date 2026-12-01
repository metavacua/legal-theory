package io.github.metavacua.rule11.persistence.row;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * The rows of a paper, open to change one row at a time, so that a test can break exactly one thing in rows that load. A record has no setters; {@link #with}
 * copies one with a component replaced, by its canonical constructor, so the copy is checked by the record's own constructor.
 */
final class RowsEdit {

  PaperRow paper;
  List<SignerRow> signers;
  Optional<SignatureRow> signature;
  Optional<AffidavitRow> affidavit;
  List<AuthorityRow> authorities;
  List<EvidenceRow> evidence;
  List<LegalContentionRow> legal;
  List<WarrantRow> warrants;
  List<WarrantAuthorityRow> warrantAuthorities;
  List<FactualContentionRow> facts;
  List<FactTopicRow> factTopics;
  List<FactEvidenceRow> factEvidence;
  List<IdentificationRow> identifications;
  List<SupportsEdgeRow> edges;
  List<ReferenceRow> references;
  List<DenialRow> denials;
  List<DenialEvidenceRow> denialEvidence;
  List<DenialIdentificationRow> denialIdentifications;

  private RowsEdit() { }

  static RowsEdit of(PaperRows rows) {
    RowsEdit e = new RowsEdit();
    e.paper = rows.paper();
    e.signers = new ArrayList<>(rows.signers());
    e.signature = rows.signature();
    e.affidavit = rows.affidavit();
    e.authorities = new ArrayList<>(rows.authorities());
    e.evidence = new ArrayList<>(rows.evidence());
    e.legal = new ArrayList<>(rows.legal());
    e.warrants = new ArrayList<>(rows.warrants());
    e.warrantAuthorities = new ArrayList<>(rows.warrantAuthorities());
    e.facts = new ArrayList<>(rows.facts());
    e.factTopics = new ArrayList<>(rows.factTopics());
    e.factEvidence = new ArrayList<>(rows.factEvidence());
    e.identifications = new ArrayList<>(rows.identifications());
    e.edges = new ArrayList<>(rows.edges());
    e.references = new ArrayList<>(rows.references());
    e.denials = new ArrayList<>(rows.denials());
    e.denialEvidence = new ArrayList<>(rows.denialEvidence());
    e.denialIdentifications = new ArrayList<>(rows.denialIdentifications());
    return e;
  }

  PaperRows rows() {
    return new PaperRows(paper, signers, signature, affidavit, authorities, evidence, legal, warrants, warrantAuthorities, facts, factTopics, factEvidence, identifications, edges,
        references, denials, denialEvidence, denialIdentifications);
  }

  /** Replaces the row at an index by a changed copy of it. */
  static <T> void change(List<T> rows, int index, UnaryOperator<T> change) {
    rows.set(index, change.apply(rows.get(index)));
  }

  /** The record, with one component replaced. */
  @SuppressWarnings("unchecked")  // the class of a record is the class of its type: the cast cannot fail
  static <R extends Record> R with(R record, String component, Object value) {
    Class<R> type = (Class<R>) record.getClass();
    RecordComponent[] components = type.getRecordComponents();
    Class<?>[] types = new Class<?>[components.length];
    Object[] arguments = new Object[components.length];
    boolean found = false;
    try {
      for (int i = 0; i < components.length; i++) {
        types[i] = components[i].getType();
        if (components[i].getName().equals(component)) {
          arguments[i] = value;
          found = true;
        } else {
          arguments[i] = components[i].getAccessor().invoke(record);
        }
      }
      if (!found) throw new IllegalArgumentException(type.getSimpleName() + " has no component " + component);
      Constructor<R> constructor = type.getDeclaredConstructor(types);
      return constructor.newInstance(arguments);
    } catch (InvocationTargetException e) {
      if (e.getCause() instanceof RuntimeException cause) throw cause;
      throw new IllegalStateException(e);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }
}
