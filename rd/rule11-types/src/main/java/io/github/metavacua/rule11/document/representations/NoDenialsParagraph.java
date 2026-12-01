package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.rule.NotInRule;
import io.github.metavacua.rule11.shared.StructureId;

/** The signer's statement that the paper denies no factual contention, as written. */
@NotInRule("Subdivision (b)(4) asks that the denials of factual contentions be warranted or identified and does not ask a paper that has none to say so; the statement is the "
    + "author's own, so that a reader knows that the absence of denials is meant.")
public record NoDenialsParagraph(StatementSentence statement) implements Paragraph {

  public NoDenialsParagraph {
    Objects.requireNonNull(statement, "statement");
  }

  @Override public String id() { return StructureId.B_4_NONE.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(statement); }
}
