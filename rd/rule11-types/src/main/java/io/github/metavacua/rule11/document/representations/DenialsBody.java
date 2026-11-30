package io.github.metavacua.rule11.document.representations;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Node;

/** What stands under (b)(4): nothing, the signer's statement that there are no denials, or the denials, grouped by the rule's two alternatives. */
public sealed interface DenialsBody permits DenialsBody.Empty, DenialsBody.Stated, DenialsBody.Listed {

  List<Node> children();

  /** The paper says nothing about denials. */
  record Empty() implements DenialsBody {
    @Override public List<Node> children() { return List.of(); }
  }

  /** The paper states that it has no denials. */
  record Stated(NoDenialsParagraph paragraph) implements DenialsBody {
    public Stated {
      Objects.requireNonNull(paragraph, "paragraph");
    }

    @Override public List<Node> children() { return List.of(paragraph); }
  }

  /** The paper denies factual contentions: warranted on the evidence, or reasonably based on belief or a lack of information, or both. At least one. */
  record Listed(Optional<WarrantedDenialsSubsection> warranted, Optional<BeliefDenialsSubsection> belief) implements DenialsBody {
    public Listed {
      Objects.requireNonNull(warranted, "warranted");
      Objects.requireNonNull(belief, "belief");
      if (warranted.isEmpty() && belief.isEmpty()) throw new IllegalArgumentException("a paper that lists denials lists at least one");
    }

    @Override public List<Node> children() {
      List<Node> l = new ArrayList<>();
      warranted.ifPresent(l::add);
      belief.ifPresent(l::add);
      return List.copyOf(l);
    }
  }
}
