package io.github.metavacua.rule11.rule;

/** What the outline of the rule records about how the model treats a phrase of the rule. */
public enum Disposition {
  /** The rule's own caption for a subdivision or a paragraph. */
  CAPTION,
  /** Carried by a type: structure that a paper has. */
  MODELLED,
  /** An act of a court, a movant or a signer. The model does not carry it as behaviour: certifying and signing are human acts, judging and sanctioning are the court's. */
  EXTERNAL_ACT,
  /** An event that can be recorded as inert data. */
  EVENT_RECORD,
  /** Content that a paper of a particular kind must carry. */
  CONTENT_REQUIREMENT,
  /** The scope of the rule: which papers it governs. */
  SCOPE
}
