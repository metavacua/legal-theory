package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_CAPTION;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_UNSIGNED;

import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Part;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Provision;

/**
 * Subdivision (a), Signature. It has two states, and they have different parts: an unsigned paper has the unsigned paragraph, and a signed paper
 * has a paragraph for each signer and the signed paragraph. Either may be followed by a verification paragraph.
 */
@Provision({A_CAPTION, A_S1_SIGNED, A_S3, A_S4_UNSIGNED})
public sealed interface SignaturePart extends Part permits UnsignedPart, SignedPart {

  /** The paragraph of the affidavit, if the paper is verified or accompanied by one. */
  Optional<VerificationParagraph> verification();

  @Override default String id() { return "a"; }

  @Override default Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.label("(a)"), Punctuation.SPACE, RuleSpan.capitalised(RuleWords.SIGNATURE))); }
}
