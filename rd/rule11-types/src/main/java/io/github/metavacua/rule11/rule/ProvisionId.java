package io.github.metavacua.rule11.rule;

/**
 * Every clause and phrase of Federal Rule of Civil Procedure 11 that the outline of the rule records, by id.
 *
 * <p>The constants are written by hand, one for each row of {@code spec/rule11-outline.tsv}; nothing generates them. {@code ProvisionIdTest}
 * checks that they and the file agree row for row, and that every phrase is verbatim in the text of the rule. The Javadoc of each constant is the
 * rule's own wording, so that a type annotated {@code @Provision(A_S2)} can be read against the rule from the IDE.
 * Using an enum rather than strings means that an id that is not in the outline cannot be written.
 */
public enum ProvisionId {
  /** Signing Pleadings, Motions, and Other Papers; Representations to the Court; Sanctions */
  T_TITLE("t.title", Disposition.CAPTION),
  /** Signature. */
  A_CAPTION("a.caption", Disposition.CAPTION),
  /** Every pleading, written motion, and other paper */
  A_S1_PAPER("a.s1.paper", Disposition.MODELLED),
  /** must be signed by at least one attorney of record in the attorney's name */
  A_S1_SIGNED("a.s1.signed", Disposition.MODELLED),
  /** or by a party personally if the party is unrepresented */
  A_S1_UNREP("a.s1.unrep", Disposition.MODELLED),
  /** The paper must state the signer's address, e-mail address, and telephone number. */
  A_S2("a.s2", Disposition.MODELLED),
  /** Unless a rule or statute specifically states otherwise, a pleading need not be verified or accompanied by an affidavit. */
  A_S3("a.s3", Disposition.MODELLED),
  /** The court must strike */
  A_S4_ACT("a.s4.act", Disposition.EXTERNAL_ACT),
  /** an unsigned paper */
  A_S4_UNSIGNED("a.s4.unsigned", Disposition.MODELLED),
  /** unless the omission is promptly corrected after being called to the attorney's or party's attention. */
  A_S4_CORRECTED("a.s4.corrected", Disposition.EVENT_RECORD),
  /** Representations to the Court. */
  B_CAPTION("b.caption", Disposition.CAPTION),
  /** By presenting to the court a pleading, written motion, or other paper */
  B_LEAD_PRESENTING("b.lead.presenting", Disposition.MODELLED),
  /** whether by signing, filing, submitting, or later advocating it */
  B_LEAD_ACTS("b.lead.acts", Disposition.MODELLED),
  /** an attorney or unrepresented party certifies that */
  B_LEAD_CERTIFIER("b.lead.certifier", Disposition.MODELLED),
  /** to the best of the person's knowledge, information, and belief, */
  B_LEAD_STANDARD("b.lead.standard", Disposition.MODELLED),
  /** formed after an inquiry reasonable under the circumstances: */
  B_LEAD_INQUIRY("b.lead.inquiry", Disposition.MODELLED),
  /** it is not being presented for any improper purpose, */
  B_1_PURPOSE("b.1.purpose", Disposition.MODELLED),
  /** such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation; */
  B_1_EXAMPLES("b.1.examples", Disposition.MODELLED),
  /** the claims, defenses, and other legal contentions */
  B_2_CONTENTIONS("b.2.contentions", Disposition.MODELLED),
  /** are warranted by existing law */
  B_2_EXISTING("b.2.existing", Disposition.MODELLED),
  /** or by a nonfrivolous argument for */
  B_2_ARGUMENT("b.2.argument", Disposition.MODELLED),
  /** extending, modifying, or reversing existing law or for establishing new law; */
  B_2_MODES("b.2.modes", Disposition.MODELLED),
  /** the factual contentions */
  B_3_CONTENTIONS("b.3.contentions", Disposition.MODELLED),
  /** have evidentiary support */
  B_3_SUPPORT("b.3.support", Disposition.MODELLED),
  /** or, if specifically so identified, */
  B_3_IDENTIFIED("b.3.identified", Disposition.MODELLED),
  /** will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and */
  B_3_ANTICIPATED("b.3.anticipated", Disposition.MODELLED),
  /** the denials of factual contentions */
  B_4_DENIALS("b.4.denials", Disposition.MODELLED),
  /** are warranted on the evidence */
  B_4_WARRANTED("b.4.warranted", Disposition.MODELLED),
  /** or, if specifically so identified, */
  B_4_IDENTIFIED("b.4.identified", Disposition.MODELLED),
  /** are reasonably based on belief or a lack of information. */
  B_4_BELIEF("b.4.belief", Disposition.MODELLED),
  /** Sanctions. */
  C_CAPTION("c.caption", Disposition.CAPTION),
  /** In General. */
  C_1_CAPTION("c.1.caption", Disposition.CAPTION),
  /** If, after notice and a reasonable opportunity to respond, the court determines that Rule 11(b) has been violated, the court may impose an appropriate sanction on any attorney, law firm, or party that violated the rule or is responsible for the violation. */
  C_1_S1("c.1.s1", Disposition.EXTERNAL_ACT),
  /** Absent exceptional circumstances, a law firm must be held jointly responsible for a violation committed by its partner, associate, or employee. */
  C_1_S2("c.1.s2", Disposition.EXTERNAL_ACT),
  /** Motion for Sanctions. */
  C_2_CAPTION("c.2.caption", Disposition.CAPTION),
  /** A motion for sanctions must be made separately from any other motion and must describe the specific conduct that allegedly violates Rule 11(b). */
  C_2_S1("c.2.s1", Disposition.CONTENT_REQUIREMENT),
  /** The motion must be served under Rule 5, */
  C_2_S2_SERVICE("c.2.s2.service", Disposition.EVENT_RECORD),
  /** but it must not be filed or be presented to the court if */
  C_2_S2_BAR("c.2.s2.bar", Disposition.EXTERNAL_ACT),
  /** the challenged paper, claim, defense, contention, or denial */
  C_2_S2_UNITS("c.2.s2.units", Disposition.MODELLED),
  /** is withdrawn or appropriately corrected */
  C_2_S2_EVENTS("c.2.s2.events", Disposition.EVENT_RECORD),
  /** within 21 days after service or within another time the court sets. */
  C_2_S2_PERIOD("c.2.s2.period", Disposition.MODELLED),
  /** If warranted, the court may award to the prevailing party the reasonable expenses, including attorney's fees, incurred for the motion. */
  C_2_S3("c.2.s3", Disposition.EXTERNAL_ACT),
  /** On the Court's Initiative. */
  C_3_CAPTION("c.3.caption", Disposition.CAPTION),
  /** On its own, the court may order an attorney, law firm, or party to show cause why conduct specifically described in the order has not violated Rule 11(b). */
  C_3_S1("c.3.s1", Disposition.EXTERNAL_ACT),
  /** Nature of a Sanction. */
  C_4_CAPTION("c.4.caption", Disposition.CAPTION),
  /** A sanction imposed under this rule must be limited to what suffices to deter repetition of the conduct or comparable conduct by others similarly situated. */
  C_4_S1("c.4.s1", Disposition.EXTERNAL_ACT),
  /** The sanction may include nonmonetary directives; an order to pay a penalty into court; or, if imposed on motion and warranted for effective deterrence, an order directing payment to the movant of part or all of the reasonable attorney's fees and other expenses directly resulting from the violation. */
  C_4_S2("c.4.s2", Disposition.EXTERNAL_ACT),
  /** Limitations on Monetary Sanctions. */
  C_5_CAPTION("c.5.caption", Disposition.CAPTION),
  /** The court must not impose a monetary sanction: */
  C_5_LEAD("c.5.lead", Disposition.EXTERNAL_ACT),
  /** against a represented party for violating Rule 11(b)(2); or */
  C_5_A("c.5.A", Disposition.EXTERNAL_ACT),
  /** on its own, unless it issued the show-cause order under Rule 11(c)(3) before voluntary dismissal or settlement of the claims made by or against the party that is, or whose attorneys are, to be sanctioned. */
  C_5_B("c.5.B", Disposition.EXTERNAL_ACT),
  /** Requirements for an Order. */
  C_6_CAPTION("c.6.caption", Disposition.CAPTION),
  /** An order imposing a sanction must describe the sanctioned conduct and explain the basis for the sanction. */
  C_6_S1("c.6.s1", Disposition.CONTENT_REQUIREMENT),
  /** Inapplicability to Discovery. */
  D_CAPTION("d.caption", Disposition.CAPTION),
  /** This rule does not apply to disclosures and discovery requests, responses, objections, and motions under Rules 26 through 37. */
  D_S1("d.s1", Disposition.SCOPE);

  private final String id;
  private final Disposition disposition;

  ProvisionId(String id, Disposition disposition) {
    this.id = id;
    this.disposition = disposition;
  }

  /** The id used in the outline file and in the Python tools, such as {@code a.s1.signed}. */
  public String id() { return id; }

  /** What the outline records about how the model treats this phrase. */
  public Disposition disposition() { return disposition; }

  /** The constant for an outline id; throws if the outline has no such id. */
  public static ProvisionId of(String id) {
    for (ProvisionId p : values()) if (p.id.equals(id)) return p;
    throw new IllegalArgumentException("no provision " + id + " in the outline");
  }
}
