package io.github.metavacua.rule11.render.akn;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.render.xml.Tag;

/**
 * The elements of Akoma Ntoso 3.0 (OASIS LegalDocML) that {@link AknRenderer} writes itself. The set is closed. The metadata block is not written by the
 * renderer but carried as it was found, and its elements are {@link GenericTag}s.
 */
enum AknTag implements Tag {
  AKOMA_NTOSO("akomaNtoso", false), DOC("doc", false), PREFACE("preface", false), MAIN_BODY("mainBody", false),
  PART("part", false), SECTION("section", false), SUBSECTION("subsection", false), PARAGRAPH("paragraph", false),
  NUM("num", true), HEADING("heading", true), CONTENT("content", false),
  P("p", true), DOC_TITLE("docTitle", true), DOC_PROPONENT("docProponent", true), DOC_DATE("docDate", true), REF("ref", true);

  static final String NAMESPACE = "http://docs.oasis-open.org/legaldocml/ns/akn/3.0";

  private final String local;
  private final boolean inline;

  AknTag(String local, boolean inline) {
    this.local = local;
    this.inline = inline;
  }

  @Override public String namespace() { return NAMESPACE; }
  @Override public String local() { return local; }
  @Override public boolean inline() { return inline; }

  /** The hierarchical element for a level of the document. The document itself is the {@code doc} element, not a level of its own. */
  static AknTag of(Level level) {
    return switch (level) {
      case DOCUMENT -> throw new IllegalArgumentException("the document is the doc element, and no node of a document is a document");
      case PART -> PART;
      case SECTION -> SECTION;
      case SUBSECTION -> SUBSECTION;
      case PARAGRAPH -> PARAGRAPH;
    };
  }
}
