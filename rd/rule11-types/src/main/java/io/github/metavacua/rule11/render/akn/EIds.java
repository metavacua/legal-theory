package io.github.metavacua.rule11.render.akn;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Numeral;

/**
 * The context that an element of an Akoma Ntoso document gives to the elements in it, for their eIds, by the OASIS Akoma Ntoso Naming Convention 1.0, section 5.4:
 * {@code [prefix "__"] element_ref ["_" number]}. The prefix is the eId of the element that gives the context, which is this context's; the {@code element_ref} is the
 * name of the element, or the short name that the convention gives it ({@code sec} for a {@code section}); and the number is what the element has in its context: the number
 * that its {@code num} gives, or its count among the elements of its kind that have no {@code num}, or, for an element that is the only one of its kind in its context
 * ({@code heading}, {@code content}), none. The eId of paragraph 1 of subsection 2 of section 3 of part b is {@code part_b__sec_3__subsec_2__para_1}.
 *
 * <p>A context counts the elements that it gives numbers to as it goes, so it is made for one element and used while that element is written.
 */
final class EIds {

  /** The element that each level of a document is written as. The document itself is the {@code doc} element, and no node of a document is a document. */
  private static final Map<Level, String> ELEMENTS = new EnumMap<>(Map.of(Level.PART, "part", Level.SECTION, "section", Level.SUBSECTION, "subsection", Level.PARAGRAPH, "paragraph"));

  /** The names that the convention gives to the elements that the renderer writes where they differ from the element's own (5.4.2). */
  private static final Map<String, String> REFERENCES = Map.of("section", "sec", "subsection", "subsec", "paragraph", "para");

  private final String eId;
  private final Map<String, Integer> counts = new HashMap<>();

  /** The context of an element with this eId; the empty eId is the document, which gives no prefix. */
  EIds(String eId) { this.eId = Objects.requireNonNull(eId, "eId"); }

  /** The element that a node of the document is written as: {@code part}, {@code section}, {@code subsection} or {@code paragraph}. */
  static String elementOf(Node node) {
    return Objects.requireNonNull(ELEMENTS.get(node.level()), () -> "no element for a node of the level " + node.level());
  }

  /**
   * The number that a numeral gives its element: its last label or its item number, without the punctuation (5.4.3): {@code 2} of {@code (b)(2)}, {@code a} of
   * {@code (a)}, {@code 7} of {@code 7.}. The labels before the last are the numbers of the contexts, which the prefix of the eId already holds.
   */
  static String numberOf(Numeral numeral) {
    String text = numeral.text();
    int label = text.lastIndexOf('(');
    return label < 0 ? text.substring(0, text.length() - 1) : text.substring(label + 1, text.length() - 1);
  }

  /** The eId, in this context, of the only element of the name. */
  String within(String name) {
    String reference = REFERENCES.getOrDefault(name, name);
    return eId.isEmpty() ? reference : eId + "__" + reference;
  }

  /** The eId, in this context, of the element of the name that has the number. */
  String within(String name, String number) { return within(name) + "_" + number; }

  /** The eId, in this context, of the next of the elements of the name that have no number of their own: they are counted. */
  String next(String name) { return within(name, String.valueOf(counts.merge(name, 1, Integer::sum))); }

  /**
   * The eIds, in this context, of nodes that stand together in it. A node that has a numeral has the number that the numeral gives. One that has none is counted, from
   * 1, among the nodes of its element that have none, and takes the first count that no node of its element that has a numeral has taken: so the number of a node
   * never depends on nodes of another element, and the number of a node with a numeral never depends on the others.
   */
  List<String> eIdsOf(List<? extends Node> siblings) {
    List<Optional<Numeral>> numerals = siblings.stream().map(node -> node.heading().flatMap(Heading::numeral)).toList();
    Map<String, Set<String>> numbered = new HashMap<>();
    for (int i = 0; i < siblings.size(); i++) {
      String element = elementOf(siblings.get(i));
      numerals.get(i).ifPresent(numeral -> numbered.computeIfAbsent(element, key -> new HashSet<>()).add(numberOf(numeral)));
    }
    Map<String, Integer> counted = new HashMap<>();
    List<String> eIds = new ArrayList<>();
    for (int i = 0; i < siblings.size(); i++) {
      String element = elementOf(siblings.get(i));
      if (numerals.get(i).isPresent()) {
        eIds.add(within(element, numberOf(numerals.get(i).get())));
        continue;
      }
      int count = counted.getOrDefault(element, 1);
      while (numbered.getOrDefault(element, Set.of()).contains(String.valueOf(count))) count++;
      counted.put(element, count + 1);
      eIds.add(within(element, String.valueOf(count)));
    }
    return eIds;
  }
}
