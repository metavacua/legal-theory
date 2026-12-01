package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.document.paper.CategorySentence;
import io.github.metavacua.rule11.document.paper.CourtSentence;
import io.github.metavacua.rule11.document.paper.DateSentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.paper.Identity;
import io.github.metavacua.rule11.document.paper.ProponentSentence;
import io.github.metavacua.rule11.document.representations.ArgumentWarrant;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.DerivationSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.InquiryAccountParagraph;
import io.github.metavacua.rule11.document.representations.LeadInParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.NoDenialsParagraph;
import io.github.metavacua.rule11.document.representations.PurposeParagraph;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.SignedParagraph;
import io.github.metavacua.rule11.document.signature.SignedSentence;
import io.github.metavacua.rule11.document.signature.SignerParagraph;
import io.github.metavacua.rule11.document.signature.SignerSentence;
import io.github.metavacua.rule11.document.signature.UnsignedParagraph;
import io.github.metavacua.rule11.document.signature.UnsignedSentence;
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
 * as it was found in the {@link AknMeta} the renderer was made with, except that a relative {@code href} in it is made relative to the file, as every link of the
 * document is;</li>
 * <li>{@code preface}: the identity of the paper. A {@code p} holds the {@code docTitle}; then one {@code p} for each sentence of the identity, in which what the
 * vocabulary has an element for is marked: the category of the paper is a {@code docType}, the court a {@code courtType}, who presents the paper a {@code docProponent}
 * (with the {@code refersTo} that the {@link AknOptions} give) and when a {@code docDate} whose {@code date} is the date in ISO 8601. The element holds the datum
 * and nothing else: the label before it ({@code The court:}) and the full stop after it are text of the {@code p};</li>
 * <li>{@code mainBody}: subdivision (b), Representations to the Court (and any other part of the document that is not the identity and not the signature).
 * Every part, section, subsection and paragraph is a {@code part}, {@code section}, {@code subsection} or {@code paragraph}. Its {@code GUID} is the node's id
 * (the application's own identifier of it, which the database and the other formats know it by, and which the Naming Convention leaves to the application), and
 * its {@code eId} is made from its place by the Naming Convention (5.4): {@code part_b__sec_2__para_1}. A heading that begins with a numeral becomes a
 * {@code num} (the numeral) and a {@code heading} (the rest); a paragraph's {@code content} holds a {@code p} for each of its sentences, and a datum that
 * links to its source is a {@code ref};</li>
 * <li>{@code conclusions}: subdivision (a), Signature, which is where the vocabulary has "closing formulas, date and signature". The part and each of its
 * paragraphs is a {@code blockContainer} (the {@code conclusions} cannot hold a {@code part}), with the {@code GUID} and the {@code eId} that a node of the main
 * body has, and a paragraph's sentences are the {@code p} of its {@code blockContainer}. The state of the paper is a {@code docStatus}, {@code Unsigned} or
 * {@code Signed}, the date of the signature is a {@code date} (with the typed date), and each signer, with the capacity in which the signer signs, is a {@code signature}.</li>
 * </ul>
 *
 * <p>A paragraph whose id is not fixed by its kind names its kind in {@code class}: {@code legal-contention} (with a {@code refersTo}: {@code #new-law} if
 * the contention argues for establishing new law, {@code #extension-of-law} if it otherwise relies on an argument, {@code #existing-law} if it is
 * warranted by existing law alone), {@code factual-contention}, {@code likely-evidentiary-support}, {@code warranted-denial}, {@code belief-denial} and
 * {@code signer}. The other paragraphs are known by their fixed ids, which are their {@code GUID} ({@code a_unsigned}, {@code a_signed}, {@code a_verification},
 * {@code b_1_1}, {@code b_4_none}).
 *
 * <p>What the renderer knows by name is the sentences that have an element of the vocabulary ({@link #marks}) and the paragraphs that it marks with a class
 * ({@link #kind}); every other node and every other sentence is written as the generic structure that it is.
 *
 * <p>The document is built as a DOM of the JDK and written by {@link DomWriter}. No white space is added inside any element that has text. The format is
 * specified in {@code spec/akn-format.md}, and {@code spec/rule11-akn.sch} states what the Akoma Ntoso schema cannot. For the repository's certification:
 *
 * <pre>{@code
 * Path root = Path.of("..", "..");
 * Path matter = root.resolve("docs/court-record/matters/platform-tos-constitutional-limits");
 * AknOptions options = new AknOptions(Optional.of(MetaReference.parse("#mclean")), new FileRelativeLinks(root, Path.of("generated")),
 *     new FileRelativeLinks(matter, Path.of("generated")));
 * AknRenderer akn = new AknRenderer(AknMeta.read(matter.resolve("rule-11-certification.akn.xml")), options);
 * String xml = akn.render(new Rule11Composer().compose(paper));
 * }</pre>
 */
public final class AknRenderer implements Renderer {

  /** The name of the {@code doc}: the kind of document it is, which is the subtype in the IRI of its Work. */
  private static final String DOCUMENT_NAME = FrbrIdentity.SUBTYPE;

  /** The role of the author, a {@code TLCRole} of the metadata: each level of the identification names the proponent as its author in this role. */
  private static final MetaReference AUTHOR = new MetaReference("author");

  /** The elements that this renderer writes with inline content: white space inside them is part of the text, so none is added there. */
  private static final Set<String> INLINE = Set.of("p", "block", "num", "heading", "docTitle", "docType", "courtType", "docProponent", "docDate", "docStatus", "signature", "ref");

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
    List<Node> body = new ArrayList<>();
    List<Node> closing = new ArrayList<>();
    for (Node node : document.children()) {
      if (node instanceof SignaturePart) closing.add(node);
      else if (!(node instanceof Identity)) body.add(node);
    }
    region(add(doc, "mainBody"), Region.MAIN_BODY, body);
    region(add(doc, "conclusions"), Region.CONCLUSIONS, closing);
    requireUniqueEIds(dom);
    xml.write(dom, INLINE, out);
  }

  /** A new element of Akoma Ntoso, the last child of the parent, with the attributes given as names and values in turn. */
  private static Element add(Element parent, String name, String... attributes) {
    return DomWriter.element(parent, AknMeta.NAMESPACE, name, attributes);
  }

  // ------------------------------------------------------------------------------------------------ metadata

  /**
   * The metadata block: the identification, derived from the paper, and then what belongs to the matter and is carried as it was found (the classification, the
   * references, and the rest of the block), without the identification that the original had, which identified the original and not this document.
   */
  private void metadata(Element metadata, FrbrIdentity id) {
    identification(metadata, id);
    for (org.w3c.dom.Node carried = meta.element().getFirstChild(); carried != null; carried = carried.getNextSibling()) {   // a copy, which is walked
      boolean identification = carried instanceof Element e && AknMeta.NAMESPACE.equals(e.getNamespaceURI()) && "identification".equals(e.getLocalName());
      if (identification) continue;
      org.w3c.dom.Node copy = metadata.getOwnerDocument().importNode(carried, true);
      if (copy instanceof Element element) rebase(element);
      metadata.appendChild(copy);
    }
  }

  /**
   * A relative {@code href} of the carried metadata (the reference to the matter, {@code README.md}) is relative to the directory that the original certification was in, and
   * the document is written to another: the metadata's own link policy makes it relative to the file, as the link policy makes the href of every {@code ref} (that one is
   * relative to the base of the data, which is the root of the repository). The {@code href} that are URIs, paths from the root of a server (the Akoma Ntoso ontology) and
   * fragments are not files, and the policies keep them.
   */
  private void rebase(Element element) {
    if (element.hasAttribute("href")) element.setAttribute("href", options.metadataLinks().href(URI.create(element.getAttribute("href"))).toString());
    for (org.w3c.dom.Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element e) rebase(e);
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
    EIds scope = new EIds("");   // the preface holds no node: a link in it is numbered in the document
    add(add(preface, "p"), "docTitle").setTextContent(identity.title().text());
    for (Sentence sentence : identity.paragraph().sentences()) sentence(add(preface, "p"), scope, sentence);
  }

  // ------------------------------------------------------------------------------------------------ the nodes of the document

  /** The element that each level of the hierarchy of the main body is written as. The document itself is the {@code doc} element, and no node of a document is a document. */
  private static final Map<Level, String> HIERARCHY = new EnumMap<>(Map.of(Level.PART, "part", Level.SECTION, "section", Level.SUBSECTION, "subsection", Level.PARAGRAPH, "paragraph"));

  /**
   * The two regions of an Akoma Ntoso document that hold the nodes of the document, and how each writes them. The main body is a hierarchy: the element of a node is
   * that of its level, and the sentences of a paragraph are the {@code p} of a {@code content}. The conclusions are blocks, which cannot hold a hierarchy: the element
   * of a node of any level is a {@code blockContainer}, and the sentences of a paragraph are the {@code p} of the container itself.
   */
  private enum Region {
    MAIN_BODY(node -> Objects.requireNonNull(HIERARCHY.get(node.level()), () -> "no element for a node of the level " + node.level()), true),
    CONCLUSIONS(node -> "blockContainer", false);

    private final Function<Node, String> element;
    private final boolean sentencesInContent;

    Region(Function<Node, String> element, boolean sentencesInContent) {
      this.element = element;
      this.sentencesInContent = sentencesInContent;
    }
  }

  /** The nodes of a region, in order, each with the eId that its place gives it. */
  private void region(Element into, Region region, List<Node> nodes) {
    List<String> eIds = new EIds("").eIdsOf(nodes, region.element);
    for (int i = 0; i < nodes.size(); i++) node(into, region, nodes.get(i), eIds.get(i));
  }

  /**
   * A node of the document: the element of its level in its region, with the node's id as its {@code GUID} (the application's own identifier, which the other
   * formats and the database know it by) and its eId built from its context and its number; then its heading, its sentences and the nodes within it.
   */
  private void node(Element parent, Region region, Node node, String eId) {
    Element e = add(parent, region.element.apply(node), "GUID", node.id(), "eId", eId);
    EIds scope = new EIds(eId);
    if (node instanceof Paragraph paragraph) kind(paragraph, e);
    node.heading().ifPresent(heading -> numberAndHeading(heading, e, scope));
    if (!node.sentences().isEmpty()) {
      Element sentences = region.sentencesInContent ? add(e, "content", "eId", scope.within("content")) : e;
      for (Sentence sentence : node.sentences()) {
        // the means of derivation (a query) is a block named sql, as the original certification has it; every other sentence is a p
        Element text = sentence instanceof DerivationSentence ? add(sentences, "block", "name", "sql") : add(sentences, "p");
        sentence(text, scope, sentence);
      }
    }
    List<? extends Node> children = node.children();
    List<String> eIds = scope.eIdsOf(children, region.element);
    for (int i = 0; i < children.size(); i++) node(e, region, children.get(i), eIds.get(i));
  }

  /** The numeral of a heading, if it has one, is a {@code num}; its words, if it has any, are a {@code heading}, without the space that separates them from the numeral. */
  private void numberAndHeading(Heading heading, Element element, EIds scope) {
    heading.numeral().ifPresent(numeral -> add(element, "num").setTextContent(numeral.text()));
    if (!heading.words().isEmpty()) inline(add(element, "heading", "eId", scope.within("heading")), scope, heading.words());
  }

  // ------------------------------------------------------------------------------------------------ the text of an element

  /** The spans of a sentence, clause after clause. */
  private static List<Span> spans(Sentence sentence) {
    List<Span> spans = new ArrayList<>();
    for (Clause clause : sentence.clauses()) spans.addAll(clause.spans());
    return spans;
  }

  /** A run of the spans of a sentence, from the first to the one before {@code to}, that an element of Akoma Ntoso marks, with the attributes of the element. */
  private record Mark(int from, int to, String element, String... attributes) { }

  /**
   * The run of spans of a clause that is not punctuation at its start or its end: what the clause is about, without the colon of its label, the spaces and the full
   * stop. It is marked by the element, and the punctuation stays text of the {@code p}.
   */
  private static List<Mark> core(List<Clause> clauses, int clause, String element, String... attributes) {
    int offset = clauses.subList(0, clause).stream().mapToInt(c -> c.spans().size()).sum();
    List<Span> spans = clauses.get(clause).spans();
    int from = 0;
    while (from < spans.size() && spans.get(from) instanceof Punctuation) from++;
    int to = spans.size();
    while (to > from && spans.get(to - 1) instanceof Punctuation) to--;
    return from < to ? List.of(new Mark(offset + from, offset + to, element, attributes)) : List.of();
  }

  /**
   * The runs of spans of a sentence for which the vocabulary has an element, in order. This is one of the two places where the renderer knows the kinds of
   * sentence by name (the other is {@link #kind}): the sentences of the identity (the category of the paper, the court, who presents the paper, when) and of the
   * signature (the state of the paper, who signs). The element holds what the sentence is about, which is its last clause (the value of a label), except for the state
   * of the paper, which is its first (the label {@code Signed:}; the sentence {@code Unsigned.} has one clause). Any other sentence has no mark: it is text.
   */
  private List<Mark> marks(Sentence sentence) {
    List<Clause> clauses = sentence.clauses();
    int last = clauses.size() - 1;
    if (sentence instanceof CategorySentence) return core(clauses, last, "docType");
    if (sentence instanceof CourtSentence) return core(clauses, last, "courtType");
    if (sentence instanceof ProponentSentence) return core(clauses, last, "docProponent", options.proponent().map(reference -> new String[] {"refersTo", reference.refersTo()}).orElse(new String[0]));
    if (sentence instanceof DateSentence date) return core(clauses, last, "docDate", "date", DateTimeFormatter.ISO_LOCAL_DATE.format(date.value()));
    if (sentence instanceof UnsignedSentence) return core(clauses, 0, "docStatus");
    if (sentence instanceof SignedSentence signed) {
      int date = spans(sentence).indexOf(signed.date());
      return List.of(core(clauses, 0, "docStatus").getFirst(), new Mark(date, date + 1, "date", "date", DateTimeFormatter.ISO_LOCAL_DATE.format(signed.value())));
    }
    if (sentence instanceof SignerSentence) return core(clauses, last, "signature");
    return List.of();
  }

  /** A sentence as the content of a {@code p}: its text exactly, with the elements that {@link #marks} gives around the runs that it marks. */
  private void sentence(Element p, EIds scope, Sentence sentence) {
    List<Span> spans = spans(sentence);
    int from = 0;
    for (Mark mark : marks(sentence)) {
      inline(p, scope, spans.subList(from, mark.from()));
      inline(add(p, mark.element(), mark.attributes()), scope, spans.subList(mark.from(), mark.to()));
      from = mark.to();
    }
    inline(p, scope, spans.subList(from, spans.size()));
  }

  /**
   * The content of an element that holds text: the text of each span exactly as it is, so that the text of a {@code p} is the text of the sentence it was made
   * from, with nothing added and nothing left out (the DOM's normalisation joins the adjacent text nodes); and a {@code ref} for each datum that links to its
   * source, whose href the link policy gives.
   */
  private void inline(Element parent, EIds scope, List<? extends Span> spans) {
    for (Span span : spans) {
      if (span instanceof Datum datum && datum.link().isPresent()) {
        URI href = Checks.link(options.links().href(datum.link().orElseThrow()), "the href of a link");
        add(parent, "ref", "eId", scope.next("ref"), "href", href.toString()).setTextContent(datum.text());
      } else {
        parent.appendChild(parent.getOwnerDocument().createTextNode(span.text()));
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ the kinds of paragraph

  /**
   * Marks a paragraph with its kind where its id does not give it.
   *
   * <p>The {@code default} arm of this switch is the one place where the open family of nodes shows. {@code Node}, {@code Paragraph} and the other interfaces of the document
   * are not sealed, because a sealed interface needs the records that implement it in its own package (or in a named module, with a {@code module-info}), and the 25 records that
   * are nodes are in four packages ({@code document.paper}, {@code document.representations}, {@code document.signature}, and the interfaces are in {@code document}); so
   * the compiler cannot say that this switch is exhaustive. Every paragraph that a {@code Document} holds is one of the eleven that are named here, since the records that hold
   * nodes name the types that they hold, and so the arm cannot be reached by any document today. It is for the paragraph that a future type adds: that is refused, and not
   * written without the mark that its kind needs. (The paragraph of the identity is the preface, and never comes here.)
   */
  private void kind(Paragraph paragraph, Element element) {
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
      case LeadInParagraph leadIn -> { }
      case InquiryAccountParagraph account -> { }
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
