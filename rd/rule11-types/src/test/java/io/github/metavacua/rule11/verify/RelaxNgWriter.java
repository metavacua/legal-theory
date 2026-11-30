package io.github.metavacua.rule11.verify;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlWriter;
import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * Writes the structure of the document's types as a RELAX NG grammar (ISO/IEC 19757-2, XML syntax) for the XHTML that {@code spec/xhtml-format.md}
 * specifies. A node record is a {@code section} whose {@code data-type} is the simple name of the record, with the children its components give, in
 * the order and with the multiplicity of the components; a paragraph holds sentences instead, each a {@code p} named by its record; a sealed interface
 * is a choice; the document is one {@code article} for each state its type parameter allows, so that the unsigned part can stand only in an unsigned
 * document. What a sentence is made of is the same for all (see {@link SpanGrammar}).
 *
 * <p>The grammar is built as {@link XmlElement} trees and written by {@link XmlWriter}: it is never assembled as text.
 */
final class RelaxNgWriter {

  private static final String XHTML = "http://www.w3.org/1999/xhtml";
  private static final String XML = "http://www.w3.org/XML/1998/namespace";
  private static final String XSD = "http://www.w3.org/2001/XMLSchema-datatypes";

  private final SpanGrammar spans = new SpanGrammar();

  /** The grammar for a structure, as the text of an XML document. */
  String write(Structure structure) {
    StringWriter out = new StringWriter();
    try {
      new XmlWriter().write(grammar(structure), out);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toString();
  }

  /** The grammar for a structure, as a tree. */
  XmlElement grammar(Structure structure) {
    String root = defineName(structure.root());
    List<RngDefine> all = new ArrayList<>();
    all.add(html(root));
    all.add(new RngDefine("identifier", RngPatterns.define("identifier", RngPatterns.stringPattern(SpanGrammar.ID))));
    all.addAll(rootDefines(structure));
    Map<Class<?>, Integer> headings = headingLevels(structure);
    Set<Integer> used = new TreeSet<>();
    for (Definition d : structure.definitions()) {
      switch (d) {
        case Definition.NodeDef n -> {
          if (n.type() != structure.root()) {
            int level = headings.get(n.type());
            used.add(level);
            all.add(node(structure, n, level));
          }
        }
        case Definition.GroupDef g -> all.add(new RngDefine(defineName(g.type()), define(g, patterns(g.content()))));
        case Definition.ChoiceDef c -> all.add(new RngDefine(defineName(c.type()), define(c, List.of(choiceOf(c)))));
        case Definition.SentenceDef s -> all.add(sentence(s));
      }
    }
    for (int level : used) {
      all.add(new RngDefine("heading-h" + level, RngPatterns.define("heading-h" + level, RngPatterns.element("h" + level, spans.headingContent()))));
    }
    all.addAll(spans.defines());
    List<RngDefine> reachable = reachable(all);

    List<XmlNode> children = new ArrayList<>();
    children.add(RngPatterns.documentation("Generated from the Java types of the document by StructureExporter, by reflection (test scope). Do not edit: "
        + "run mvn -Dtest=StructureExportTest -Drule11.update=true test to regenerate it. The XHTML it describes is specified in spec/xhtml-format.md."));
    children.add(XmlElement.of(RngTag.START).child(RngPatterns.ref("html")).build());
    for (RngDefine d : reachable) children.add(d.element());
    return XmlElement.of(RngTag.GRAMMAR).attr("ns", XHTML).attr("datatypeLibrary", XSD).children(children).build();
  }

  // ------------------------------------------------------------------------------------------------ the envelope and the root

  private static RngDefine html(String root) {
    XmlElement head = RngPatterns.element("head", RngPatterns.element("meta", RngPatterns.attributeValue("charset", "utf-8")),
        RngPatterns.element("title", RngPatterns.text()), RngPatterns.element("style", RngPatterns.text()));
    XmlElement lang = RngPatterns.attribute("lang", XmlElement.of(RngTag.DATA).attr("type", "language").build());
    XmlElement xmlLang = XmlElement.of(RngTag.ATTRIBUTE).attr("name", "lang").attr("ns", XML).child(XmlElement.of(RngTag.DATA).attr("type", "language").build()).build();
    return new RngDefine("html", RngPatterns.define("html", RngPatterns.element("html", lang, xmlLang, head, RngPatterns.element("body", RngPatterns.ref(root)))));
  }

  /** The document: one {@code article} for each state of the root's type parameter, or one if it has none. */
  private List<RngDefine> rootDefines(Structure structure) {
    String root = defineName(structure.root());
    List<RngDefine> out = new ArrayList<>();
    List<Structure.RootVariant> variants = structure.variants();
    boolean stateful = !(variants.size() == 1 && variants.get(0).state().isEmpty());
    List<XmlNode> refs = new ArrayList<>();
    for (Structure.RootVariant v : variants) {
      String name = stateful ? root + "." + v.state() : root;
      List<XmlNode> content = new ArrayList<>();
      content.add(RngPatterns.attributeValue("data-type", structure.root().getSimpleName()));
      if (stateful) content.add(RngPatterns.attributeValue("data-state", v.state()));
      content.add(RngPatterns.attribute("data-id", RngPatterns.ref("identifier")));
      content.addAll(patterns(v.content()));
      XmlElement article = RngPatterns.element("article", content.toArray(new XmlNode[0]));
      out.add(new RngDefine(name, RngPatterns.define(name, RngPatterns.documentation(documentation(structure.definition(structure.root()), "state " + v.state() + ", the signature part is " + v.argument().getSimpleName())), article)));
      refs.add(RngPatterns.ref(name));
    }
    if (stateful) out.add(0, new RngDefine(root, RngPatterns.define(root, RngPatterns.choice(refs))));
    return out;
  }

  // ------------------------------------------------------------------------------------------------ nodes, groups, choices, sentences

  private RngDefine node(Structure structure, Definition.NodeDef n, int headingLevel) {
    List<XmlNode> content = new ArrayList<>();
    content.add(RngPatterns.attributeValue("data-level", n.level().name().toLowerCase(Locale.ROOT)));
    content.add(RngPatterns.attributeValue("data-type", n.type().getSimpleName()));
    content.add(RngPatterns.attribute("data-id", RngPatterns.ref("identifier")));
    content.add(RngPatterns.wrap(RngTag.OPTIONAL, RngPatterns.ref("heading-h" + headingLevel)));
    content.addAll(patterns(n.content()));
    String name = defineName(n.type());
    return new RngDefine(name, RngPatterns.define(name, RngPatterns.documentation(documentation(n, "level " + n.level().name().toLowerCase(Locale.ROOT))),
        RngPatterns.element("section", content.toArray(new XmlNode[0]))));
  }

  private RngDefine sentence(Definition.SentenceDef s) {
    String name = defineName(s.type());
    return new RngDefine(name, RngPatterns.define(name, RngPatterns.documentation(documentation(s, "a sentence")),
        RngPatterns.element("p", RngPatterns.attributeValue("data-type", s.type().getSimpleName()), spans.sentenceContent())));
  }

  private static XmlElement define(Definition d, List<XmlNode> content) {
    String name = defineName(d.type());
    List<XmlNode> all = new ArrayList<>();
    all.add(RngPatterns.documentation(documentation(d, d.kind().label())));
    all.addAll(content.isEmpty() ? List.of(RngPatterns.empty()) : content);
    return RngPatterns.define(name, all.toArray(new XmlNode[0]));
  }

  private static XmlElement choiceOf(Definition.ChoiceDef c) {
    List<XmlNode> refs = new ArrayList<>();
    for (Class<?> alternative : c.alternatives()) refs.add(RngPatterns.ref(defineName(alternative)));
    return RngPatterns.choice(refs);
  }

  /** The patterns that a shape stands for, in order. */
  private List<XmlNode> patterns(Shape shape) {
    return switch (shape) {
      case Shape.Ref r -> List.of(RngPatterns.ref(defineName(r.type())));
      case Shape.Sequence q -> {
        List<XmlNode> out = new ArrayList<>();
        for (Shape item : q.items()) out.addAll(patterns(item));
        yield out;
      }
      case Shape.Alternatives a -> {
        List<XmlNode> options = new ArrayList<>();
        for (Shape option : a.options()) options.add(RngPatterns.group(patterns(option)));
        yield List.of(RngPatterns.choice(options));
      }
      case Shape.Repeat rep -> List.of(RngPatterns.wrap(tagOf(rep.multiplicity()), RngPatterns.group(patterns(rep.body()))));
    };
  }

  private static RngTag tagOf(Multiplicity m) {
    return switch (m) {
      case ONE -> throw new IllegalArgumentException("a repetition is never exactly one");
      case OPTIONAL -> RngTag.OPTIONAL;
      case MANY -> RngTag.ZERO_OR_MORE;
      case ONE_OR_MORE -> RngTag.ONE_OR_MORE;
    };
  }

  /** The name of a definition: the simple name of the type, and for a nested type the names of its enclosing types before it, as in {@code DenialsBody.Stated}. */
  static String defineName(Class<?> type) {
    return type.getEnclosingClass() == null ? type.getSimpleName() : defineName(type.getEnclosingClass()) + "." + type.getSimpleName();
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
      Set<String> refs = new LinkedHashSet<>();
      refsIn(d.element(), refs);
      todo.addAll(refs);
    }
    List<RngDefine> out = new ArrayList<>();
    for (RngDefine d : all) if (seen.contains(d.name())) out.add(d);
    return out;
  }

  private static void refsIn(XmlElement e, Set<String> out) {
    if (e.tag() == RngTag.REF) out.add(e.attributes().get("name"));
    for (XmlNode child : e.children()) if (child instanceof XmlElement c) refsIn(c, out);
  }
}
