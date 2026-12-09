package io.github.metavacua.rule11.document.paper;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.representations.RepresentationsPart;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.rule.ProvisionId;
import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Sha256;

/**
 * The document of a paper: its identity, then subdivision (a) of the rule, then subdivision (b), in the rule's order. P is the state-specific part,
 * the signature: {@code Document<UnsignedPart>} for an unsigned paper and {@code Document<SignedPart>} for a signed one. A method that needs a signed
 * document says so in its signature, and the compiler refuses an unsigned one.
 */
@Provision({ProvisionId.T_TITLE})
public record Document<P extends SignaturePart>(String id, Identity identity, P signature, RepresentationsPart representations) implements Node {

  public Document {
    Checks.identifier(id, "a document id");
    Objects.requireNonNull(identity, "identity");
    Objects.requireNonNull(signature, "signature");
    Objects.requireNonNull(representations, "representations");
    requireDistinctNodeIds(id, List.of(identity, signature, representations));
  }

  /** {@link Node#id()} is unique within a document, and so is the {@code data-id} that a format writes: two nodes of one id are refused. */
  private static void requireDistinctNodeIds(String documentId, List<? extends Node> topLevel) {
    Set<String> seen = new HashSet<>(Set.of(documentId));
    topLevel.stream().flatMap(Node::descendants).forEach(node -> {
      if (!seen.add(node.id())) throw new IllegalArgumentException("two nodes of the document have the id '" + node.id() + "'");
    });
  }

  @Override public Level level() { return Level.DOCUMENT; }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Node> children() { return List.of(identity, signature, representations); }
  @Override public List<Sentence> sentences() { return List.of(); }

  /**
   * What a signature binds: the identity and subdivision (b), each heading and each sentence on a line of its own. Subdivision (a) holds the
   * signature itself, so it is not part of what is signed.
   */
  public String signedContent() {
    return Stream.of(identity, representations).flatMap(Node::descendants)
        .flatMap(node -> Stream.concat(node.heading().map(Heading::text).stream(), node.sentences().stream().map(Sentence::text)))
        .map(line -> line + '\n').collect(Collectors.joining());
  }

  /** The digest that a signer's tool computes over {@link #signedContent()}. */
  public Sha256 contentDigest() { return Sha256.of(signedContent()); }
}
