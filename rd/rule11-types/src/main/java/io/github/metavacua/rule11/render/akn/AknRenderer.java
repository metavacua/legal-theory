package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.io.StringWriter;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.document.paper.DateSentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.paper.Identity;
import io.github.metavacua.rule11.document.paper.IdentityParagraph;
import io.github.metavacua.rule11.document.paper.ProponentSentence;
import io.github.metavacua.rule11.document.representations.ArgumentWarrant;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.NoDenialsParagraph;
import io.github.metavacua.rule11.document.representations.PurposeParagraph;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.SignedParagraph;
import io.github.metavacua.rule11.document.signature.SignerParagraph;
import io.github.metavacua.rule11.document.signature.UnsignedParagraph;
import io.github.metavacua.rule11.document.signature.VerificationParagraph;
import io.github.metavacua.rule11.render.Renderer;
import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlWriter;

/**
 * Akoma Ntoso 3.0 (OASIS LegalDocML, namespace {@code http://docs.oasis-open.org/legaldocml/ns/akn/3.0}). The document is {@code akomaNtoso/doc}, and it holds,
 * in this order:
 *
 * <ul>
 * <li>{@code meta}: the metadata block, carried unchanged from the {@link AknMeta} the renderer was made with;</li>
 * <li>{@code preface}: the identity of the paper. A {@code p} holds the {@code docTitle}; then one {@code p} for each sentence of the identity, in which
 * the proponent's sentence is wrapped in a {@code docProponent} (with the {@code refersTo} that the {@link AknOptions} give) and the date's sentence in a
 * {@code docDate} whose {@code date} is the date in ISO 8601;</li>
 * <li>{@code mainBody}: the parts of the document. Every part, section, subsection and paragraph is a {@code part}, {@code section}, {@code subsection}
 * or {@code paragraph} whose {@code eId} is the node's id. A heading that begins with a numeral becomes a {@code num} (the numeral) and a {@code heading}
 * (the rest); a paragraph's {@code content} holds a {@code p} for each of its sentences, and a datum that links to its source is a {@code ref}.</li>
 * </ul>
 *
 * <p>A paragraph whose id is not fixed by its kind names its kind in {@code class}: {@code legal-contention} (with a {@code refersTo}: {@code #new-law} if
 * the contention argues for establishing new law, {@code #extension-of-law} if it otherwise relies on an argument, {@code #existing-law} if it is
 * warranted by existing law alone), {@code factual-contention}, {@code likely-evidentiary-support}, {@code warranted-denial}, {@code belief-denial} and
 * {@code signer}. The other paragraphs are known by their fixed ids ({@code a_unsigned}, {@code a_signed}, {@code a_verification}, {@code b_1_1},
 * {@code b_4_none}).
 *
 * <p>The tree is built from {@link XmlElement}s and written by {@link XmlWriter}. No white space is added inside any element that has text. The format is
 * specified in {@code spec/akn-format.md}, and {@code spec/rule11-akn.sch} states what the Akoma Ntoso schema cannot. For the repository's certification:
 *
 * <pre>{@code
 * AknOptions options = new AknOptions(new MatterRelativeLinks("docs/court-record/matters/platform-tos-constitutional-limits"))
 *     .withProponent(MetaReference.parse("#mclean"));
 * AknRenderer akn = new AknRenderer(AknMeta.read(Path.of("docs/court-record/matters/platform-tos-constitutional-limits/rule-11-certification.akn.xml")), options);
 * String xml = akn.render(new Rule11Composer().compose(paper));
 * }</pre>
 */
public final class AknRenderer implements Renderer {

  /** The name of the {@code doc}: the kind of document it is. */
  private static final String DOCUMENT_NAME = "rule-11-certification";

  private static final MetaReference EXISTING_LAW = new MetaReference("existing-law");
  private static final MetaReference EXTENSION_OF_LAW = new MetaReference("extension-of-law");
  private static final MetaReference NEW_LAW = new MetaReference("new-law");

  private final AknMeta meta;
  private final AknOptions options;
  private final Inline inline;

  /**
   * @throws IllegalArgumentException if the options name a proponent that the metadata does not describe
   */
  public AknRenderer(AknMeta meta, AknOptions options) {
    this.meta = Objects.requireNonNull(meta, "meta");
    this.options = Objects.requireNonNull(options, "options");
    options.proponent().ifPresent(proponent -> {
      if (!meta.eIds().contains(proponent.eId())) {
        throw new IllegalArgumentException("the proponent refers to " + proponent.refersTo() + ", but no element of the metadata has the eId " + proponent.eId());
      }
    });
    this.inline = new Inline(options.links());
  }

  /** A renderer whose metadata is read from XML text: a {@code meta} element, or a whole Akoma Ntoso document whose {@code meta} is taken. See {@link AknMeta#parse}. */
  public AknRenderer(String metaXml, AknOptions options) {
    this(AknMeta.parse(metaXml), options);
  }

  @Override public String extension() { return "akn.xml"; }

  @Override public void render(Document<? extends SignaturePart> document, Appendable out) throws IOException {
    StringWriter sw = new StringWriter();
    new XmlWriter().write(tree(document), sw);
    out.append(sw.toString());
  }

  /**
   * The document as an XML tree, before it is written.
   *
   * @throws IllegalArgumentException if two nodes of the document have the same id, or a node has the id of an element of the metadata: the eId of every
   *                                  element of an Akoma Ntoso document is unique
   */
  XmlElement tree(Document<? extends SignaturePart> document) {
    requireUniqueIds(document);
    XmlElement doc = XmlElement.of(AknTag.DOC).attr("name", DOCUMENT_NAME)
        .child(meta.element())
        .child(preface(document.identity()))
        .child(mainBody(document)).build();
    return XmlElement.of(AknTag.AKOMA_NTOSO).child(doc).build();
  }

  // ------------------------------------------------------------------------------------------------ identifiers

  private void requireUniqueIds(Document<? extends SignaturePart> document) {
    Set<String> seen = new HashSet<>(meta.eIds());
    for (Node node : document.children()) collectIds(node, seen);
  }

  private static void collectIds(Node node, Set<String> seen) {
    if (!seen.add(node.id())) {
      throw new IllegalArgumentException("the id '" + node.id() + "' of a " + node.level().name().toLowerCase(Locale.ROOT)
          + " is the id of another node or of an element of the metadata, and the eId of every element of an Akoma Ntoso document is unique");
    }
    for (Node child : node.children()) collectIds(child, seen);
  }

  // ------------------------------------------------------------------------------------------------ preface

  private XmlElement preface(Identity identity) {
    IdentityParagraph facts = identity.paragraph();
    return XmlElement.of(AknTag.PREFACE)
        .child(p(List.of(XmlElement.of(AknTag.DOC_TITLE).text(identity.title().text()).build())))
        .child(p(inline.of(facts.category())))
        .child(p(inline.of(facts.court())))
        .child(p(List.of(proponent(facts.proponent()))))
        .child(p(List.of(date(facts.date()))))
        .child(p(inline.of(facts.matter()))).build();
  }

  private XmlElement proponent(ProponentSentence sentence) {
    XmlElement.Builder proponent = XmlElement.of(AknTag.DOC_PROPONENT);
    options.proponent().ifPresent(reference -> proponent.attr("refersTo", reference.refersTo()));
    return proponent.children(inline.of(sentence)).build();
  }

  private XmlElement date(DateSentence sentence) {
    return XmlElement.of(AknTag.DOC_DATE).attr("date", DateTimeFormatter.ISO_LOCAL_DATE.format(sentence.value())).children(inline.of(sentence)).build();
  }

  private static XmlElement p(List<? extends XmlNode> content) {
    return XmlElement.of(AknTag.P).children(content).build();
  }

  // ------------------------------------------------------------------------------------------------ main body

  private XmlElement mainBody(Document<? extends SignaturePart> document) {
    XmlElement.Builder body = XmlElement.of(AknTag.MAIN_BODY);
    for (Node node : document.children()) {
      if (!(node instanceof Identity)) body.child(node(node));
    }
    return body.build();
  }

  private XmlElement node(Node node) {
    XmlElement.Builder element = XmlElement.of(AknTag.of(node.level())).attr("eId", node.id());
    if (node instanceof Paragraph paragraph) kind(paragraph, element);
    node.heading().ifPresent(heading -> numberAndHeading(heading, element));
    if (!node.sentences().isEmpty()) element.child(content(node.sentences()));
    for (Node child : node.children()) element.child(node(child));
    return element.build();
  }

  /** A heading that begins with a numeral is a {@code num}, the numeral, and a {@code heading}, the rest without the space that separates them. */
  private void numberAndHeading(Heading heading, XmlElement.Builder element) {
    List<Span> spans = heading.spans().toList();
    int words = 0;
    if (heading.numeral().isPresent()) {
      element.child(XmlElement.of(AknTag.NUM).text(heading.numeral().orElseThrow().text()).build());
      words = spans.size() > 1 && spans.get(1) == Punctuation.SPACE ? 2 : 1;
    }
    if (words < spans.size()) element.child(XmlElement.of(AknTag.HEADING).children(inline.of(spans.subList(words, spans.size()))).build());
  }

  private XmlElement content(List<? extends Sentence> sentences) {
    XmlElement.Builder content = XmlElement.of(AknTag.CONTENT);
    for (Sentence sentence : sentences) content.child(p(inline.of(sentence)));
    return content.build();
  }

  // ------------------------------------------------------------------------------------------------ the kinds of paragraph

  /**
   * Marks a paragraph with its kind where its id does not give it. The paragraphs are an open set (the interface is not sealed), so a paragraph of a kind that
   * this method does not know is refused rather than written without a mark.
   */
  void kind(Paragraph paragraph, XmlElement.Builder element) {
    switch (paragraph) {
      case LegalContentionParagraph contention -> element.attr("class", "legal-contention").attr("refersTo", warrantKind(contention).refersTo());
      case SupportedParagraph supported -> element.attr("class", "factual-contention");
      case IdentifiedParagraph identified -> element.attr("class", "likely-evidentiary-support");
      case WarrantedDenialParagraph denial -> element.attr("class", "warranted-denial");
      case BeliefDenialParagraph denial -> element.attr("class", "belief-denial");
      case SignerParagraph signer -> element.attr("class", "signer");
      case UnsignedParagraph unsigned -> { }
      case SignedParagraph signed -> { }
      case VerificationParagraph verification -> { }
      case PurposeParagraph purpose -> { }
      case NoDenialsParagraph none -> { }
      default -> throw new IllegalArgumentException("the renderer has no mapping for a paragraph of the type " + paragraph.getClass().getName()
          + " (the paragraph of the identity belongs to the preface)");
    }
  }

  /** What the warrants of a contention come to: establishing new law, an argument for extending, modifying or reversing the law, or existing law alone. */
  private static MetaReference warrantKind(LegalContentionParagraph contention) {
    if (contention.establishesNewLaw()) return NEW_LAW;
    boolean argues = contention.warrants().stream().anyMatch(warrant -> switch (warrant) {
      case ExistingLawWarrant existing -> false;
      case ArgumentWarrant argument -> true;
    });
    return argues ? EXTENSION_OF_LAW : EXISTING_LAW;
  }
}
