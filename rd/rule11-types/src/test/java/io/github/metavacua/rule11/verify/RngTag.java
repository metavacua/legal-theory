package io.github.metavacua.rule11.verify;

import io.github.metavacua.rule11.render.xml.Tag;

/**
 * The elements of RELAX NG (ISO/IEC 19757-2, XML syntax) that the generated grammar uses, and the one element of the RELAX NG DTD compatibility
 * annotations ({@code documentation}) that it uses to say, in each definition, which Java type and which provisions of the rule it comes from.
 */
enum RngTag implements Tag {
  GRAMMAR("grammar", false), START("start", false), DEFINE("define", false), REF("ref", false), ELEMENT("element", false), ATTRIBUTE("attribute", false),
  CHOICE("choice", false), GROUP("group", false), OPTIONAL("optional", false), ZERO_OR_MORE("zeroOrMore", false), ONE_OR_MORE("oneOrMore", false),
  EMPTY("empty", false), TEXT("text", false), VALUE("value", true), DATA("data", false), PARAM("param", true), DOCUMENTATION("documentation", true);

  /** The namespace of RELAX NG. */
  static final String NAMESPACE = "http://relaxng.org/ns/structure/1.0";

  /** The namespace of the annotations that RELAX NG allows anywhere (a foreign element is ignored by validators). */
  static final String ANNOTATIONS = "http://relaxng.org/ns/compatibility/annotations/1.0";

  private final String local;
  private final boolean inline;

  RngTag(String local, boolean inline) {
    this.local = local;
    this.inline = inline;
  }

  @Override public String namespace() { return this == DOCUMENTATION ? ANNOTATIONS : NAMESPACE; }
  @Override public String local() { return local; }
  @Override public boolean inline() { return inline; }
}
