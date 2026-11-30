package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.shared.Checks;

/** A denial, then the evidence on which it is warranted. */
public record WarrantedDenialParagraph(String id, int number, StatementSentence denial, WarrantedOnEvidenceSentence basis) implements Paragraph {

  public WarrantedDenialParagraph {
    Checks.identifier(id, "a paragraph id");
    Objects.requireNonNull(denial, "denial");
    Objects.requireNonNull(basis, "basis");
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }
  @Override public List<Sentence> sentences() { return List.of(denial, basis); }
}
