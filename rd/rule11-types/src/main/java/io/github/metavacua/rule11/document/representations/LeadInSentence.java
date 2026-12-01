package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_ACTS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_CERTIFIER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_STANDARD;

import java.util.List;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/**
 * The lead-in of Rule 11(b), in the rule's words and nothing else: "By presenting to the court a pleading, written motion, or other paper--whether by signing,
 * filing, submitting, or later advocating it--an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief,
 * formed after an inquiry reasonable under the circumstances:". It says who certifies, to what standard and after what inquiry; one clause for each of the five
 * phrases that the outline gives it, in the rule's order. It has no component, because the rule's words are the same for every paper.
 */
@Provision({B_LEAD_PRESENTING, B_LEAD_ACTS, B_LEAD_CERTIFIER, B_LEAD_STANDARD, B_LEAD_INQUIRY})
public record LeadInSentence() implements Sentence {

  @Override public List<Clause> clauses() {
    return List.of(
        Clause.of(RuleSpan.inline(RuleWords.PRESENTING_A_PAPER)),
        Clause.of(Punctuation.EM_DASH, RuleSpan.inline(RuleWords.ACTS_OF_PRESENTING), Punctuation.EM_DASH),
        Clause.of(RuleSpan.inline(RuleWords.THE_SIGNER_CERTIFIES)),
        Clause.of(Punctuation.SPACE, RuleSpan.inline(RuleWords.THE_STANDARD_OF_KNOWLEDGE), Punctuation.COMMA_SPACE),
        Clause.of(RuleSpan.inline(RuleWords.AN_INQUIRY_REASONABLE_UNDER_THE_CIRCUMSTANCES), Punctuation.COLON));
  }
}
