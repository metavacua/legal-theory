package io.github.metavacua.rule11.verify;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.render.DomWriter;
import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * Writes the structure of the document's types as a RELAX NG grammar (ISO/IEC 19757-2, XML syntax) for the XHTML that {@code spec/xhtml-format.md}
 * specifies. A node record is a {@code section} whose {@code data-type} is the simple name of the record, with the children its components give, in
 * the order and with the multiplicity of the components; a paragraph holds sentences instead, each a {@code p} named by its record; a sealed interface
 * is a choice; the document is one {@code article} for each state its type parameter allows, so that the unsigned part can stand only in an unsigned
 * document. What a sentence is made of is the same for all (see {@link SpanGrammar}).
 *
 * <p>The grammar is built as a DOM of the JDK (see {@link RngPatterns}) and written by {@link DomWriter}: it is never assembled as text.
 */
final class RelaxNgWriter {

  private static final String XHTML = "http://www.w3.org/1999/xhtml";
  private static final String XML = "http://www.w3.org/XML/1998/namespace";
  private static final String XSD = "http://www.w3.org/2001/XMLSchema-datatypes";

  /** The grammar for a structure, as the text of an XML document. */
  String write(Structure structure) {
    DomWriter writer = new DomWriter();
    Document dom = writer.newDocument();
    dom.appendChild(new Build(new RngPatterns(dom), structure).grammar());
    StringBuilder out = new StringBuilder();
    try {
      writer.write(dom, Set.of(), out);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toString();
  }

  /** The name of a definition: the simple name of the type, and for a nested type the names of its enclosing types before it, as in {@code DenialsBody.Stated}. */
  static String defineName(Class<?> type) {
    return type.getEnclosingClass() == null ? type.getSimpleName() : defineName(type.getEnclosingClass()) + "." + type.getSimpleName();
  }

  /** The grammar of one structure, built in one DOM. */
  private static final class Build {

    private final RngPatterns rng;
    private final SpanGrammar spans;
    private final Structure structure;

    Build(RngPatterns rng, Structure structure) {
      this.rng = rng;
      this.spans = new SpanGrammar(rng);
      this.structure = structure;
    }

    Element grammar() {
      String root = defineName(structure.root());
      List<RngDefine> all = new ArrayList<>();
      all.add(html(root));
      all.add(new RngDefine("identifier", rng.define("identifier", rng.stringPattern(SpanGrammar.ID))));
      all.addAll(rootDefines());
      Map<Class<?>, Integer> headings = headingLevels(structure);
      Set<Integer> used = new TreeSet<>();
      for (Definition d : structure.definitions()) {
        switch (d) {
          case Definition.NodeDef n -> {
            if (n.type() != structure.root()) {
              int level = headings.get(n.type());
              used.add(level);
              all.add(node(n, level));
            }
          }
          case Definition.GroupDef g -> all.add(new RngDefine(defineName(g.type()), define(g, patterns(g.content()))));
          case Definition.ChoiceDef c -> all.add(new RngDefine(defineName(c.type()), define(c, List.of(choiceOf(c)))));
          case Definition.SentenceDef s -> all.add(sentence(s));
        }
      }
      for (int level : used) {
        all.add(new RngDefine("heading-h" + level, rng.define("heading-h" + level, rng.element("h" + level, spans.headingContent()))));
      }
      all.addAll(spans.defines());

      List<Node> children = new ArrayList<>();
      children.add(rng.documentation("Generated from the Java types of the document by StructureExporter, by reflection (test scope). Do not edit: "
          + "run mvn -Dtest=StructureExportTest -Drule11.update=true test to regenerate it. The XHTML it describes is specified in spec/xhtml-format.md."));
      children.add(rng.wrap("start", rng.ref("html")));
      for (RngDefine d : reachable(all)) children.add(d.element());
      return rng.pattern("grammar", children, "ns", XHTML, "datatypeLibrary", XSD);
    }

    // ------------------------------------------------------------------------------------------------ the envelope and the root

    private RngDefine html(String root) {
      Element head = rng.element("head", rng.element("meta", rng.attributeValue("charset", "utf-8")),
          rng.element("title", rng.text()), rng.element("style", rng.text()));
      Element lang = rng.attribute("lang", rng.pattern("data", List.of(), "type", "language"));
      Element xmlLang = rng.pattern("attribute", List.of(rng.pattern("data", List.of(), "type", "language")), "name", "lang", "ns", XML);
      return new RngDefine("html", rng.define("html", rng.element("html", lang, xmlLang, head, rng.element("body", rng.ref(defineName(structure.root()))))));
    }

    /** The document: one {@code article} for each state of the root's type parameter, or one if it has none. */
    private List<RngDefine> rootDefines() {
      String root = defineName(structure.root());
      List<RngDefine> out = new ArrayList<>();
      List<Structure.RootVariant> variants = structure.variants();
      boolean stateful = !(variants.size() == 1 && variants.getFirst().state().isEmpty());
      List<Node> refs = new ArrayList<>();
      for (Structure.RootVariant v : variants) {
        String name = stateful ? root + "." + v.state() : root;
        List<Node> content = new ArrayList<>();
        content.add(rng.attributeValue("data-type", structure.root().getSimpleName()));
        if (stateful) content.add(rng.attributeValue("data-state", v.state()));
        content.add(rng.attribute("data-id", rng.ref("identifier")));
        content.addAll(patterns(v.content()));
        Element article = rng.element("article", content.toArray(new Node[0]));
        out.add(new RngDefine(name, rng.define(name, rng.documentation(documentation(structure.definition(structure.root()), "state " + v.state() + ", the signature part is " + v.argument().getSimpleName())), article)));
        refs.add(rng.ref(name));
      }
      if (stateful) out.add(0, new RngDefine(root, rng.define(root, rng.choice(refs))));
      return out;
    }

    // ------------------------------------------------------------------------------------------------ nodes, groups, choices, sentences

    private RngDefine node(Definition.NodeDef n, int headingLevel) {
      List<Node> content = new ArrayList<>();
      content.add(rng.attributeValue("data-level", n.level().name().toLowerCase(Locale.ROOT)));
      content.add(rng.attributeValue("data-type", n.type().getSimpleName()));
      content.add(rng.attribute("data-id", rng.ref("identifier")));
      content.add(rng.wrap("optional", rng.ref("heading-h" + headingLevel)));
      content.addAll(patterns(n.content()));
      String name = defineName(n.type());
      return new RngDefine(name, rng.define(name, rng.documentation(documentation(n, "level " + n.level().name().toLowerCase(Locale.ROOT))),
          rng.element("section", content.toArray(new Node[0]))));
    }

    private RngDefine sentence(Definition.SentenceDef s) {
      String name = defineName(s.type());
      return new RngDefine(name, rng.define(name, rng.documentation(documentation(s, "a sentence")),
          rng.element("p", rng.attributeValue("data-type", s.type().getSimpleName()), spans.sentenceContent())));
    }

    private Element define(Definition d, List<Node> content) {
      String name = defineName(d.type());
      List<Node> all = new ArrayList<>();
      all.add(rng.documentation(documentation(d, d.kind().label())));
      all.addAll(content.isEmpty() ? List.of(rng.empty()) : content);
      return rng.define(name, all.toArray(new Node[0]));
    }

    private Element choiceOf(Definition.ChoiceDef c) {
      List<Node> refs = new ArrayList<>();
      for (Class<?> alternative : c.alternatives()) refs.add(rng.ref(defineName(alternative)));
      return rng.choice(refs);
    }

    /** The patterns that a shape stands for, in order. */
    private List<Node> patterns(Shape shape) {
      return switch (shape) {
        case Shape.Ref r -> List.of(rng.ref(defineName(r.type())));
        case Shape.Sequence q -> {
          List<Node> out = new ArrayList<>();
          for (Shape item : q.items()) out.addAll(patterns(item));
          yield out;
        }
        case Shape.Repeat rep -> List.of(rng.wrap(nameOf(rep.multiplicity()), rng.group(patterns(rep.body()))));
      };
    }

    private static String nameOf(Multiplicity m) {
      return switch (m) {
        case ONE -> throw new IllegalArgumentException("a repetition is never exactly one");
        case OPTIONAL -> "optional";
        case MANY -> "zeroOrMore";
        case ONE_OR_MORE -> "oneOrMore";
      };
    }

    private static String documentation(Definition d, String what) {
      StringBuilder sb = new StringBuilder(d.type().getName()).append(" (").append(what).append(')');
      if (!d.provisions().isEmpty()) {
        sb.append("; provisions");
        for (ProvisionId p : d.provisions()) sb.append(' ').append(p.id());
      }
      return sb.toString();
    }

    // ------------------------------------------------------------------------------------------------ heading levels

    /**
     * The heading element of each node: h1 for the section that stands directly in the document (the title), h2 for a part, h3 for a section, h4 for a
     * subsection or for a paragraph that stands in a section, h5 for a paragraph that stands in a subsection. The level of the parent decides, and
     * {@link StructureExporter} has refused a structure in which a type stands at two levels.
     */
    private static Map<Class<?>, Integer> headingLevels(Structure structure) {
      Map<Class<?>, Integer> out = new LinkedHashMap<>();
      for (Map.Entry<Class<?>, Set<Level>> e : structure.parentLevels().entrySet()) {
        Level parent = e.getValue().iterator().next();
        Definition d = structure.definition(e.getKey());
        if (d instanceof Definition.NodeDef n) out.put(n.type(), headingLevel(n.level(), parent));
      }
      return out;
    }

    private static int headingLevel(Level level, Level parent) {
      return switch (level) {
        case DOCUMENT -> throw new IllegalArgumentException("the document is not a child of anything");
        case PART -> 2;
        case SECTION -> parent == Level.DOCUMENT ? 1 : 3;
        case SUBSECTION -> 4;
        case PARAGRAPH -> parent == Level.SUBSECTION ? 5 : 4;
      };
    }

    // ------------------------------------------------------------------------------------------------ definitions that nothing refers to

    /** The definitions reachable from {@code html}, in their order: a grammar with a definition that nothing uses is noise to its reader. */
    private static List<RngDefine> reachable(List<RngDefine> all) {
      Map<String, RngDefine> byName = new LinkedHashMap<>();
      for (RngDefine d : all) byName.put(d.name(), d);
      Set<String> seen = new LinkedHashSet<>();
      List<String> todo = new ArrayList<>(List.of("html"));
      while (!todo.isEmpty()) {
        String name = todo.remove(todo.size() - 1);
        if (!seen.add(name)) continue;
        RngDefine d = byName.get(name);
        if (d == null) throw new IllegalStateException("the grammar refers to " + name + ", which it does not define");
        NodeList refs = d.element().getElementsByTagNameNS(RngPatterns.NAMESPACE, "ref");
        for (int i = 0; i < refs.getLength(); i++) todo.add(((Element) refs.item(i)).getAttribute("name"));
      }
      List<RngDefine> out = new ArrayList<>();
      for (RngDefine d : all) if (seen.contains(d.name())) out.add(d);
      return out;
    }
  }
}
