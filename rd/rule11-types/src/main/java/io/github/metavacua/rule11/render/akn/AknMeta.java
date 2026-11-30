package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.render.xml.Tag;
import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlText;

/**
 * The metadata block of an Akoma Ntoso document: the {@code meta} element, with the identification of the work, its classification and the references that
 * the rest of the document points to ({@code #mclean}, {@code #new-law}). The block is not derived from the typed objects. It is carried into every
 * rendering as it was found: the elements, their namespaces, their attributes in the order given and their text. White space that only lays out the file
 * between elements is not carried (the writer lays the file out again); comments and processing instructions are not carried.
 *
 * @param element the {@code meta} element, in the Akoma Ntoso namespace; every {@code eId} in it is unique
 */
public record AknMeta(XmlElement element) {

  public AknMeta {
    Objects.requireNonNull(element, "element");
    Tag tag = element.tag();
    if (!tag.namespace().equals(AknTag.NAMESPACE) || !tag.local().equals("meta")) {
      throw new IllegalArgumentException("the metadata block is the meta element of Akoma Ntoso, not {" + tag.namespace() + "}" + tag.local());
    }
    collect(element, new LinkedHashSet<>());
  }

  /**
   * The metadata read from XML text: either a {@code meta} element, or a whole Akoma Ntoso document, whose first {@code meta} element is taken. The XML must
   * not have a document type declaration.
   *
   * @throws IllegalArgumentException if the text is not well-formed XML, has no {@code meta} element, or has one that cannot be carried
   */
  public static AknMeta parse(String xml) {
    Objects.requireNonNull(xml, "xml");
    return new MetaReader().read(new StringReader(xml));
  }

  /** The metadata read from a file, as {@link #parse(String)} reads text; the encoding is the one the file's XML declaration gives, UTF-8 by default. */
  public static AknMeta read(Path file) throws IOException {
    try (InputStream in = Files.newInputStream(file)) {
      return new MetaReader().read(in);
    }
  }

  /** The {@code eId} of every element of the block, in document order. */
  public Set<String> eIds() {
    Set<String> ids = new LinkedHashSet<>();
    collect(element, ids);
    return Collections.unmodifiableSet(ids);
  }

  private static void collect(XmlElement e, Set<String> ids) {
    if (e.attributes().containsKey("eId") && !ids.add(e.attributes().get("eId"))) {
      throw new IllegalArgumentException("two elements of the metadata have the eId '" + e.attributes().get("eId") + "'");
    }
    for (XmlNode child : e.children()) {
      switch (child) {
        case XmlElement element -> collect(element, ids);
        case XmlText text -> { }
      }
    }
  }
}
