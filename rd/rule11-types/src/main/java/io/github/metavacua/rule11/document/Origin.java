package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Id;

/** Where a piece of text comes from: the identity of an object of the model, and the path to the field within it, such as {@code rule11b2_para_2/warrant[1]/argument}. */
public record Origin(String owner, String path) {

  public Origin {
    Checks.identifier(owner, "the owner of an origin");
    Checks.nonBlank(path, "the path of an origin");
  }

  /** The origin of a text in the field of the thing that this identity names. */
  public static Origin of(Id owner, String path) { return new Origin(Objects.requireNonNull(owner, "owner").value(), path); }

  @Override public String toString() { return owner + "/" + path; }
}
