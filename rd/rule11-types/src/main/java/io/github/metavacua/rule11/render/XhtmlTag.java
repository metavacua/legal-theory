package io.github.metavacua.rule11.render;

import io.github.metavacua.rule11.render.xml.Tag;

/** The elements of XHTML5 that the renderer uses. */
enum XhtmlTag implements Tag {
  HTML("html", false), HEAD("head", false), META("meta", false), TITLE("title", true), STYLE("style", true), BODY("body", false),
  ARTICLE("article", false), SECTION("section", false),
  H1("h1", true), H2("h2", true), H3("h3", true), H4("h4", true), H5("h5", true),
  P("p", true), SPAN("span", true);

  static final String NAMESPACE = "http://www.w3.org/1999/xhtml";

  private final String local;
  private final boolean inline;

  XhtmlTag(String local, boolean inline) {
    this.local = local;
    this.inline = inline;
  }

  @Override public String namespace() { return NAMESPACE; }
  @Override public String local() { return local; }
  @Override public boolean inline() { return inline; }

  static XhtmlTag heading(int level) {
    return switch (level) {
      case 1 -> H1;
      case 2 -> H2;
      case 3 -> H3;
      case 4 -> H4;
      case 5 -> H5;
      default -> throw new IllegalArgumentException("no heading of level " + level);
    };
  }
}
