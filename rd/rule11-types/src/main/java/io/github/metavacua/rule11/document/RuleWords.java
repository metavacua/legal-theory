package io.github.metavacua.rule11.document;

import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * The closed vocabulary of the words that a document takes from the rule. Each constant is a fragment of the wording of one provision, and
 * {@code RuleWordsTest} checks that it is verbatim in the rule's text and in the phrase of the provision it names. A document can say something in
 * the rule's words only by using one of these constants, so it cannot misquote the rule.
 */
public enum RuleWords {
  SIGNATURE(ProvisionId.A_CAPTION, "Signature"),
  REPRESENTATIONS_TO_THE_COURT(ProvisionId.B_CAPTION, "Representations to the Court"),
  PLEADING(ProvisionId.A_S1_PAPER, "pleading"),
  WRITTEN_MOTION(ProvisionId.A_S1_PAPER, "written motion"),
  OTHER_PAPER(ProvisionId.A_S1_PAPER, "other paper"),
  THE_PAPER(ProvisionId.A_S2, "the paper"),
  THE_COURT(ProvisionId.B_LEAD_PRESENTING, "the court"),
  PRESENTING_A_PAPER(ProvisionId.B_LEAD_PRESENTING, "By presenting to the court a pleading, written motion, or other paper"),
  ACTS_OF_PRESENTING(ProvisionId.B_LEAD_ACTS, "whether by signing, filing, submitting, or later advocating it"),
  THE_SIGNER_CERTIFIES(ProvisionId.B_LEAD_CERTIFIER, "an attorney or unrepresented party certifies that"),
  THE_STANDARD_OF_KNOWLEDGE(ProvisionId.B_LEAD_STANDARD, "to the best of the person's knowledge, information, and belief"),
  AN_INQUIRY_REASONABLE_UNDER_THE_CIRCUMSTANCES(ProvisionId.B_LEAD_INQUIRY, "formed after an inquiry reasonable under the circumstances"),
  ATTORNEY_OF_RECORD(ProvisionId.A_S1_SIGNED, "attorney of record"),
  UNREPRESENTED_PARTY(ProvisionId.B_LEAD_CERTIFIER, "unrepresented party"),
  ADDRESS_EMAIL_AND_TELEPHONE(ProvisionId.A_S2, "address, e-mail address, and telephone number"),
  SIGNED(ProvisionId.A_S1_SIGNED, "signed"),
  UNSIGNED(ProvisionId.A_S4_UNSIGNED, "unsigned"),
  AFFIDAVIT(ProvisionId.A_S3, "affidavit"),
  NOT_BEING_PRESENTED_FOR_ANY_IMPROPER_PURPOSE(ProvisionId.B_1_PURPOSE, "not being presented for any improper purpose"),
  LEGAL_CONTENTIONS(ProvisionId.B_2_CONTENTIONS, "claims, defenses, and other legal contentions"),
  EXTENDING(ProvisionId.B_2_MODES, "extending"),
  MODIFYING(ProvisionId.B_2_MODES, "modifying"),
  REVERSING(ProvisionId.B_2_MODES, "reversing"),
  ESTABLISHING_NEW_LAW(ProvisionId.B_2_MODES, "establishing new law"),
  WARRANTED_BY(ProvisionId.B_2_EXISTING, "warranted by"),
  EXISTING_LAW(ProvisionId.B_2_EXISTING, "existing law"),
  FACTUAL_CONTENTIONS(ProvisionId.B_3_CONTENTIONS, "factual contentions"),
  EVIDENTIARY_SUPPORT(ProvisionId.B_3_SUPPORT, "evidentiary support"),
  SPECIFICALLY_SO_IDENTIFIED(ProvisionId.B_3_IDENTIFIED, "specifically so identified"),
  WILL_LIKELY_HAVE_EVIDENTIARY_SUPPORT(ProvisionId.B_3_ANTICIPATED, "will likely have evidentiary support"),
  FURTHER_INVESTIGATION_OR_DISCOVERY(ProvisionId.B_3_ANTICIPATED, "further investigation or discovery"),
  DENIALS_OF_FACTUAL_CONTENTIONS(ProvisionId.B_4_DENIALS, "denials of factual contentions"),
  WARRANTED_ON_THE_EVIDENCE(ProvisionId.B_4_WARRANTED, "warranted on the evidence"),
  BELIEF_OR_LACK_OF_INFORMATION(ProvisionId.B_4_BELIEF, "reasonably based on belief or a lack of information");

  private final ProvisionId provision;
  private final String fragment;

  RuleWords(ProvisionId provision, String fragment) {
    this.provision = provision;
    this.fragment = fragment;
  }

  /** The provision whose wording contains the fragment. */
  public ProvisionId provision() { return provision; }

  /** The fragment, as it stands in the rule. */
  public String fragment() { return fragment; }

  /** The fragment with its first letter capitalised, as a label or a heading. */
  public String capitalised() { return Character.toUpperCase(fragment.charAt(0)) + fragment.substring(1); }
}
