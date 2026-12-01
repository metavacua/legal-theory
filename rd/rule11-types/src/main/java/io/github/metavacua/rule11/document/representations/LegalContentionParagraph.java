package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** One legal contention, then at least one warrant. The contention comes first and the warrants after it, because the components are in that order. */
@Provision(B_2_CONTENTIONS)
public record LegalContentionParagraph(String id, int number, Optional<Content> title, StatementSentence contention, List<WarrantPart> warrants) implements Paragraph {

  public LegalContentionParagraph {
    Checks.identifier(id, "a paragraph id");
    Checks.itemNumber(number, "a paragraph");
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(contention, "contention");
    Objects.requireNonNull(warrants, "warrants");
    warrants = List.copyOf(warrants);
    if (warrants.isEmpty()) throw new IllegalArgumentException("a legal contention is warranted by at least one existing-law citation or argument");
  }

  @Override public Optional<Heading> heading() {
    return Optional.of(title.map(t -> Heading.of(Numeral.item(number), Punctuation.SPACE, t)).orElseGet(() -> Heading.of(Numeral.item(number))));
  }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(contention));
    for (WarrantPart w : warrants) all.addAll(w.sentences());
    return List.copyOf(all);
  }

  /** Whether any warrant is an argument for establishing new law. */
  public boolean establishesNewLaw() { return warrants.stream().anyMatch(w -> w instanceof ArgumentWarrant a && a.mode() == Mode.ESTABLISHING_NEW_LAW); }
}
