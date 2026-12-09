package io.github.metavacua.rule11.architecture.bad.persistence;

import io.github.metavacua.rule11.architecture.bad.document.BadDocumentTypes;
import io.github.metavacua.rule11.architecture.bad.domain.paper.PaperRepository;

/** Deliberately bad classes of the {@code persistence} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadPersistenceTypes {

  private BadPersistenceTypes() { }

  /** A fine persistence type, for the others to point at. */
  public record Marker() { }

  /** persistence must not import the document package. */
  public record ImportsDocument(BadDocumentTypes.ImportsDomain document) { }

  /** An implementation of PaperRepository that can be extended. */
  public static class LooseRepository implements PaperRepository { }
}
