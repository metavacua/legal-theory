package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.Checks;

/** Where a piece of text comes from: the identity of an object of the model, and the path to the field within it, such as {@code rule11b2_para_2/warrant[1]/argument}. */
public record Origin(String owner, String path) {

  public Origin {
    Checks.identifier(owner, "the owner of an origin");
    Checks.nonBlank(path, "the path of an origin");
  }

  public static Origin of(Object owner, String path) { return new Origin(Objects.toString(owner), path); }

  @Override public String toString() { return owner + "/" + path; }
}
