package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.paper.Identity;
import io.github.metavacua.rule11.document.paper.IdentityParagraph;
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
import io.github.metavacua.rule11.render.DomWriter;
import io.github.metavacua.rule11.render.Renderer;
import io.github.metavacua.rule11.shared.Checks;

/**
 * Akoma Ntoso 3.0 (OASIS LegalDocML, namespace {@code http://docs.oasis-open.org/legaldocml/ns/akn/3.0}). The document is {@code akomaNtoso/doc}, and it holds,
 * in this order:
 *
 * <ul>
 * <li>{@code meta}: the metadata block. Its {@code identification} is derived from the paper, as the Naming Convention has it ({@link FrbrIdentity}), so that
 * each paper, and each selection of a paper, has IRIs of its own; the rest of the block (the classification, the references) belongs to the matter and is carried
 * as it was found in the {@link AknMeta} the renderer was made with;</li>
 * <li>{@code preface}: the identity of the paper. A {@code p} holds the {@code docTitle}; then one {@code p} for each sentence of the identity, in which
 * the proponent's sentence is wrapped in a {@code docProponent} (with the {@code refersTo} that the {@link AknOptions} give) and the date's sentence in a
 * {@code docDate} whose {@code date} is the date in ISO 8601;</li>
 * <li>{@code mainBody}: the parts of the document. Every part, section, subsection and paragraph is a {@code part}, {@code section}, {@code subsection}
 * or {@code paragraph}. Its {@code GUID} is the node's id (the application's own identifier of it, which the database and the other formats know it by, and which
 * the Naming Convention leaves to the application), and its {@code eId} is made from its place by the Naming Convention (5.4): {@code part_b__sec_2__para_1}.
 * A heading that begins with a numeral becomes a {@code num} (the numeral) and a {@code heading} (the rest); a paragraph's {@code content} holds a {@code p} for
 * each of its sentences, and a datum that links to its source is a {@code ref}.</li>
 * </ul>
 *
 * <p>A paragraph whose id is not fixed by its kind names its kind in {@code class}: {@code legal-contention} (with a {@code refersTo}: {@code #new-law} if
 * the contention argues for establishing new law, {@code #extension-of-law} if it otherwise relies on an argument, {@code #existing-law} if it is
 * warranted by existing law alone), {@code factual-contention}, {@code likely-evidentiary-support}, {@code warranted-denial}, {@code belief-denial} and
 * {@code signer}. The other paragraphs are known by their fixed ids, which are their {@code GUID} ({@code a_unsigned}, {@code a_signed}, {@code a_verification},
 * {@code b_1_1}, {@code b_4_none}).
 *
 * <p>The document is built as a DOM of the JDK and written by {@link DomWriter}. No white space is added inside any element that has text. The format is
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

  /** The name of the {@code doc}: the kind of document it is, which is the subtype in the IRI of its Work. */
  private static final String DOCUMENT_NAME = FrbrIdentity.SUBTYPE;

  /** The role of the author, a {@code TLCRole} of the metadata: each level of the identification names the proponent as its author in this role. */
  private static final MetaReference AUTHOR = new MetaReference("author");

  /** The elements that this renderer writes with inline content: white space inside them is part of the text, so none is added there. */
  private static final Set<String> INLINE = Set.of("p", "num", "heading", "docTitle", "docProponent", "docDate", "ref");

  private static final MetaReference EXISTING_LAW = new MetaReference("existing-law");
  private static final MetaReference EXTENSION_OF_LAW = new MetaReference("extension-of-law");
  private static final MetaReference NEW_LAW = new MetaReference("new-law");

  private final AknMeta meta;
  private final AknOptions options;
  private final DomWriter xml = new DomWriter();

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
  }

  /** A renderer whose metadata is read from XML text: a {@code meta} element, or a whole Akoma Ntoso document whose {@code meta} is taken. See {@link AknMeta#parse}. */
  public AknRenderer(String metaXml, AknOptions options) {
    this(AknMeta.parse(metaXml), options);
  }

  @Override public String extension() { return "akn.xml"; }

  /**
   * @throws IllegalArgumentException if two elements of the document have the same eId (the eId of every element of an Akoma Ntoso document is unique: the
   *                                  metadata that is carried may have one that the structure of the document gives another element), or the document holds a
   *                                  character that XML cannot hold
   */
  @Override public void render(Document<? extends SignaturePart> document, Appendable out) throws IOException {
    org.w3c.dom.Document dom = xml.newDocument();
    Element root = dom.createElementNS(AknMeta.NAMESPACE, "akomaNtoso");
    dom.appendChild(root);
    Element doc = add(root, "doc", "name", DOCUMENT_NAME);
    metadata(add(doc, "meta"), FrbrIdentity.of(document, options.proponent()));
    preface(add(doc, "preface"), document.identity());
    Element mainBody = add(doc, "mainBody");
    List<Node> parts = document.children().stream().filter(node -> !(node instanceof Identity)).toList();
    List<String> eIds = new EIds("").eIdsOf(parts);
    for (int i = 0; i < parts.size(); i++) node(mainBody, parts.get(i), eIds.get(i));
    requireUniqueEIds(dom);
    xml.write(dom, INLINE, out);
  }

  /** A new element of Akoma Ntoso, the last child of the parent, with the attributes given as names and values in turn. */
  private static Element add(Element parent, String name, String... attributes) {
    Element child = parent.getOwnerDocument().createElementNS(AknMeta.NAMESPACE, name);
    for (int i = 0; i < attributes.length; i += 2) child.setAttributeNS(null, attributes[i], attributes[i + 1]);
    parent.appendChild(child);
    return child;
  }

  // ------------------------------------------------------------------------------------------------ metadata

  /**
   * The metadata block: the identification, derived from the paper, and then what belongs to the matter and is carried as it was found (the classification, the
   * references, and the rest of the block), without the identification that the original had, which identified the original and not this document.
   */
  private void metadata(Element metadata, FrbrIdentity id) {
    identification(metadata, id);
    for (org.w3c.dom.Node carried = meta.element().getFirstChild(); carried != null; carried = carried.getNextSibling()) {
      boolean identification = carried instanceof Element e && AknMeta.NAMESPACE.equals(e.getNamespaceURI()) && "identification".equals(e.getLocalName());
      if (!identification) metadata.appendChild(metadata.getOwnerDocument().importNode(carried, true));
    }
  }

  /** The three levels of FRBR, each with its IRI, its date and its author; the Work's country and number, the Expression's language, the Manifestation's format. */
  private void identification(Element metadata, FrbrIdentity id) {
    Element identification = add(metadata, "identification");
    options.proponent().ifPresent(author -> identification.setAttributeNS(null, "source", author.refersTo()));
    Element work = add(identification, "FRBRWork");
    level(work, id.workThis(), id.workUri(), id.workDate());
    add(work, "FRBRcountry", "value", FrbrIdentity.COUNTRY);
    add(work, "FRBRnumber", "value", id.number());
    Element expression = add(identification, "FRBRExpression");
    level(expression, id.expressionThis(), id.expressionUri(), id.expressionDate());
    add(expression, "FRBRlanguage", "language", FrbrIdentity.LANGUAGE);
    Element manifestation = add(identification, "FRBRManifestation");
    level(manifestation, id.manifestationThis(), id.manifestationUri(), id.expressionDate());
    add(manifestation, "FRBRformat", "value", FrbrIdentity.FORMAT);
  }

  /** What each level has: where this component is, where the whole is, when it was generated, and by whom. */
  private void level(Element level, String thisValue, String uri, LocalDate date) {
    add(level, "FRBRthis", "value", thisValue);
    add(level, "FRBRuri", "value", uri);
    add(level, "FRBRdate", "date", date.toString(), "name", "Generation");
    options.proponent().ifPresent(author -> add(level, "FRBRauthor", "href", author.refersTo(), "as", AUTHOR.refersTo()));
  }

  // ------------------------------------------------------------------------------------------------ identifiers

  /** The eId of every element of an Akoma Ntoso document is unique (the schema says it too, and the metadata that is carried has eIds of its own). */
  private static void requireUniqueEIds(org.w3c.dom.Document dom) {
    Set<String> seen = new HashSet<>();
    NodeList all = dom.getElementsByTagNameNS("*", "*");
    for (int i = 0; i < all.getLength(); i++) {
      Element element = (Element) all.item(i);
      if (element.hasAttribute("eId") && !seen.add(element.getAttribute("eId"))) {
        throw new IllegalArgumentException("the eId '" + element.getAttribute("eId") + "' is the eId of two elements of the document, and the eId of every element is unique");
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ preface

  private void preface(Element preface, Identity identity) {
    IdentityParagraph facts = identity.paragraph();
    EIds scope = new EIds("");   // the preface holds no node: a link in it is numbered in the document
    add(add(preface, "p"), "docTitle").setTextContent(identity.title().text());
    inline(add(preface, "p"), scope, spans(facts.category()));
    inline(add(preface, "p"), scope, spans(facts.court()));
    Element proponent = add(add(preface, "p"), "docProponent");
    options.proponent().ifPresent(reference -> proponent.setAttributeNS(null, "refersTo", reference.refersTo()));
    inline(proponent, scope, spans(facts.proponent()));
    inline(add(add(preface, "p"), "docDate", "date", DateTimeFormatter.ISO_LOCAL_DATE.format(facts.date().value())), scope, spans(facts.date()));
    inline(add(preface, "p"), scope, spans(facts.matter()));
  }

  // ------------------------------------------------------------------------------------------------ main body

  /**
   * A node of the document: the element of its level, with the node's id as its {@code GUID} (the application's own identifier, which the other formats and the
   * database know it by) and its eId built from its context and its number; then its heading, its sentences and the nodes within it.
   */
  private void node(Element parent, Node node, String eId) {
    Element e = add(parent, EIds.elementOf(node), "GUID", node.id(), "eId", eId);
    EIds scope = new EIds(eId);
    if (node instanceof Paragraph paragraph) kind(paragraph, e);
    node.heading().ifPresent(heading -> numberAndHeading(heading, e, scope));
    if (!node.sentences().isEmpty()) {
      Element content = add(e, "content", "eId", scope.within("content"));
      for (Sentence sentence : node.sentences()) inline(add(content, "p"), scope, spans(sentence));
    }
    List<? extends Node> children = node.children();
    List<String> eIds = scope.eIdsOf(children);
    for (int i = 0; i < children.size(); i++) node(e, children.get(i), eIds.get(i));
  }

  /** A heading that begins with a numeral is a {@code num}, the numeral, and a {@code heading}, the rest without the space that separates them. */
  private void numberAndHeading(Heading heading, Element element, EIds scope) {
    List<Span> spans = heading.spans();
    int words = 0;
    if (heading.numeral().isPresent()) {
      add(element, "num").setTextContent(heading.numeral().orElseThrow().text());
      words = spans.size() > 1 && spans.get(1) == Punctuation.SPACE ? 2 : 1;
    }
    if (words < spans.size()) inline(add(element, "heading", "eId", scope.within("heading")), scope, spans.subList(words, spans.size()));
  }

  // ------------------------------------------------------------------------------------------------ the text of an element

  /** The spans of a sentence, clause after clause. */
  private static List<Span> spans(Sentence sentence) {
    List<Span> spans = new ArrayList<>();
    for (Clause clause : sentence.clauses()) spans.addAll(clause.spans());
    return spans;
  }

  /**
   * The content of an element that holds text: the text of each span exactly as it is, so that the text of a {@code p} is the text of the sentence it was made
   * from, with nothing added and nothing left out (the DOM's normalisation joins the adjacent text nodes); and a {@code ref} for each datum that links to its
   * source, whose href the link policy gives.
   */
  private void inline(Element parent, EIds scope, List<? extends Span> spans) {
    for (Span span : spans) {
      if (span instanceof Datum datum && datum.link().isPresent()) {
        String href = Checks.nonBlank(options.links().href(datum.link().orElseThrow()), "the href of a link");
        add(parent, "ref", "eId", scope.next("ref"), "href", href).setTextContent(datum.text());
      } else {
        parent.appendChild(parent.getOwnerDocument().createTextNode(span.text()));
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ the kinds of paragraph

  /**
   * Marks a paragraph with its kind where its id does not give it. The paragraphs are an open set (the interface is not sealed), so a paragraph of a kind that
   * this method does not know is refused rather than written without a mark.
   */
  void kind(Paragraph paragraph, Element element) {
    switch (paragraph) {
      case LegalContentionParagraph contention -> {
        element.setAttributeNS(null, "class", "legal-contention");
        element.setAttributeNS(null, "refersTo", warrantKind(contention).refersTo());
      }
      case SupportedParagraph supported -> element.setAttributeNS(null, "class", "factual-contention");
      case IdentifiedParagraph identified -> element.setAttributeNS(null, "class", "likely-evidentiary-support");
      case WarrantedDenialParagraph denial -> element.setAttributeNS(null, "class", "warranted-denial");
      case BeliefDenialParagraph denial -> element.setAttributeNS(null, "class", "belief-denial");
      case SignerParagraph signer -> element.setAttributeNS(null, "class", "signer");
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
