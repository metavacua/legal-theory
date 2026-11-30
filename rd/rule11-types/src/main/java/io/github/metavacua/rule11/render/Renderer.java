package io.github.metavacua.rule11.render;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;

import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;

/**
 * Writes a document in one format. This is the output port of the document: the document knows nothing about any format, and each format is one small
 * class that implements this interface.
 */
public interface Renderer {

  /** The file extension of the format, without a dot. */
  String extension();

  /** Writes the document to {@code out}. */
  void render(Document<? extends SignaturePart> document, Appendable out) throws IOException;

  /** The document as a string. */
  default String render(Document<? extends SignaturePart> document) {
    try (StringWriter w = new StringWriter()) {
      render(document, w);
      return w.toString();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
