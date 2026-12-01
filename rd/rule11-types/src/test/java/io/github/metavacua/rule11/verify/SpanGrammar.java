package io.github.metavacua.rule11.verify;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Origin;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.domain.RecordSampler;

/**
 * The part of the grammar that is the same for every sentence and every heading: a sentence is clauses, a clause is spans, and a span is of one of the
 * five classes of the {@link Span} type, each with the attributes that its record has. It is read from the types ({@code Sentence.clauses()},
 * {@code Clause}, {@code Heading}, the permitted records of {@code Span}, the constants of {@code RuleWords} and {@code Punctuation}). The one thing it
 * does not read is how a record is named in XHTML, which {@code spec/xhtml-format.md} fixes: the record {@code RuleSpan} is the class "rule".
 */
final class SpanGrammar {

  private final RngPatterns rng;

  SpanGrammar(RngPatterns rng) { this.rng = rng; }

  /** An identifier: letters, digits, '.', '_' and '-', starting with a letter or digit. The hyphen is escaped, as XML Schema's regular expressions require inside a class. */
  private static final String IDENTIFIER = "[A-Za-z0-9][A-Za-z0-9._\\-]*";

  /** The pattern of an origin, {@code owner/path}: an identifier, a slash, and a path that has a visible character. */
  static final String ORIGIN = IDENTIFIER + "/.*[^ \\t\\n\\r].*";

  /** The pattern of the identifier of a node or of a paper. */
  static final String ID = IDENTIFIER;

  /** The definitions that every sentence and heading shares: {@code clause}, {@code span}, and the {@code origin} datatype. */
  List<RngDefine> defines() {
    List<RngDefine> out = new ArrayList<>();
    out.add(new RngDefine("clause", rng.define("clause", rng.element("span", rng.attributeValue("data-level", "clause"),
        repeated(componentMultiplicity(Clause.class, "spans"), rng.ref("span"))))));
    out.add(new RngDefine("span", rng.define("span", rng.element("span", spanChoice()))));
    out.add(new RngDefine("origin", rng.define("origin", rng.stringPattern(ORIGIN))));
    return out;
  }

  /** The content of a sentence: the clauses, with the multiplicity of {@code Sentence.clauses()}. */
  Element sentenceContent() {
    try {
      Sentence.class.getMethod("clauses");   // the contract of Sentence.clauses() is one or more clauses; SentencesTest checks it for every kind of sentence
      return repeated(Multiplicity.ONE_OR_MORE, rng.ref("clause"));
    } catch (NoSuchMethodException e) {
      throw new IllegalStateException("Sentence has no method clauses()", e);
    }
  }

  /**
   * The content of a heading: its spans, which are its numeral if it has one (a span), the space that separates the numeral from the words if it has both (a
   * punctuation span), and its words (spans). The record says that the numeral is optional and the words are any number of them; the constructor is asked whether a heading
   * may have neither, and refuses it, so the content is one or more spans of any class.
   */
  Element headingContent() {
    Multiplicity numeral = componentMultiplicity(Heading.class, "numeral");
    Multiplicity words = componentMultiplicity(Heading.class, "words");
    if (numeral != Multiplicity.OPTIONAL || words != Multiplicity.MANY) {
      throw new IllegalStateException("the grammar reads a heading as an optional numeral and any number of words, and Heading has " + numeral + " and " + words);
    }
    return repeated(emptyHeadingIsRefused() ? Multiplicity.ONE_OR_MORE : Multiplicity.MANY, rng.ref("span"));
  }

  private static boolean emptyHeadingIsRefused() {
    try {
      new RecordSampler().construct(Heading.class, new Object[] {Optional.empty(), List.of()});
      return false;
    } catch (IllegalArgumentException refused) {
      return true;
    }
  }

  /** The classes of span that the grammar defines, in the order of the grammar. */
  List<String> classNames() { return permittedSpans().stream().map(SpanGrammar::className).toList(); }

  private static Multiplicity componentMultiplicity(Class<?> record, String name) {
    for (RecordComponent rc : record.getRecordComponents()) if (rc.getName().equals(name)) return StructureExporter.outerMultiplicity(rc);
    throw new IllegalStateException(record.getSimpleName() + " has no component " + name);
  }

  private Element repeated(Multiplicity m, Element body) {
    return switch (m) {
      case ONE -> body;
      case OPTIONAL -> rng.wrap("optional", body);
      case MANY -> rng.wrap("zeroOrMore", body);
      case ONE_OR_MORE -> rng.wrap("oneOrMore", body);
    };
  }

  // ------------------------------------------------------------------------------------------------ the classes of span

  private static List<Class<?>> permittedSpans() {
    List<Class<?>> permitted = new ArrayList<>(List.of(Span.class.getPermittedSubclasses()));
    permitted.sort(Comparator.comparing(Class::getSimpleName));
    return permitted;
  }

  private Element spanChoice() {
    List<Node> alternatives = new ArrayList<>();
    for (Class<?> span : permittedSpans()) alternatives.add(rng.group(pattern(span)));
    return rng.choice(alternatives);
  }

  private List<Node> pattern(Class<?> span) {
    List<Node> out = new ArrayList<>();
    out.add(rng.attributeValue("class", className(span)));
    if (span == RuleSpan.class) {
      out.add(ruleWords());
    } else if (span == Content.class) {
      out.add(originAttribute(Content.class));
      out.add(rng.text());
    } else if (span == Datum.class) {
      out.add(originAttribute(Datum.class));
      for (RecordComponent rc : Datum.class.getRecordComponents()) {
        if (rc.getName().equals("link") && StructureExporter.outerMultiplicity(rc) == Multiplicity.OPTIONAL) {
          out.add(rng.wrap("optional", rng.attribute("data-link", rng.text())));
        }
      }
      out.add(rng.text());
    } else if (span == Numeral.class) {   // both kinds of numeral, a label and an item, are the class "numeral" and hold text
      out.add(rng.text());
    } else if (span == Punctuation.class) {
      List<Node> values = new ArrayList<>();
      for (Punctuation p : Punctuation.values()) values.add(rng.value(p.text()));
      out.add(rng.choice(values));
    } else {
      throw new IllegalStateException("the XHTML format has no class of span for " + span.getName() + ": extend spec/xhtml-format.md and SpanGrammar");
    }
    return out;
  }

  /** A span with an origin names it in {@code data-origin}; its record says so by having a component of type {@link Origin}. */
  private Element originAttribute(Class<?> span) {
    for (RecordComponent rc : span.getRecordComponents()) if (rc.getType() == Origin.class) return rng.attribute("data-origin", rng.ref("origin"));
    throw new IllegalStateException(span.getSimpleName() + " has no component of type Origin");
  }

  /**
   * Each constant of {@link RuleWords} is a rule span with its own {@code data-words} (the constant's name), the {@code data-provision} of the provision
   * it comes from, and the words of its fragment, as they stand in the rule or with a capital letter: whichever the span carries.
   */
  private Element ruleWords() {
    List<Node> constants = new ArrayList<>();
    for (RuleWords w : RuleWords.values()) {
      List<Node> forms = new ArrayList<>();
      forms.add(rng.value(w.fragment()));
      if (!w.capitalised().equals(w.fragment())) forms.add(rng.value(w.capitalised()));
      constants.add(rng.group(List.of(rng.attributeValue("data-words", w.name()), rng.attributeValue("data-provision", w.provision().id()), rng.choice(forms))));
    }
    return rng.choice(constants);
  }

  /** The class of a span in XHTML: the simple name of its type without the suffix "Span", in lower case ({@code RuleSpan} is "rule"). */
  private static String className(Class<?> span) {
    String name = span.getSimpleName();
    if (name.endsWith("Span")) name = name.substring(0, name.length() - 4);
    return name.toLowerCase(Locale.ROOT);
  }
}
