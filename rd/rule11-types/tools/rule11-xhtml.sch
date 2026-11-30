<?xml version="1.0" encoding="UTF-8"?>
<!--
  Rule 11 of the Federal Rules of Civil Procedure: what a paper must be, and what its state is. ISO Schematron (ISO/IEC 19757-3), XPath 1.0.

  This is the second implementation of Oracle 2 (the first is tools/structure_check.py). The assertions are written by hand from the TEXT OF THE RULE
  (sources/frcp11.txt) and from the format in spec/xhtml-format.md. They do not use the Java types, the composer or the renderer, so that a mistake in
  the code that built a document is not repeated here. Every message begins with the provision of Rule 11 that it is a violation of, and every assertion
  has a role, the code that structure_check.py gives the same finding.

  The nearest ancestor or preceding sibling that has some property is written (axis::step[property])[last()], and not axis::step[property][1]: the two are the
  same in XPath 1.0 (a position on a reverse axis counts from the nearest), but the JDK's XSLT processor takes the farthest for the second form when another
  predicate comes before the position, which the comparison of the two engines found (tools/Schematron.java against tools/schematron_check.py).

  What XPath 1.0 cannot do, this file does not do, and says so: it cannot compute the SHA-256 digest that a signature binds (it checks the digest's form;
  structure_check.py recomputes it), and it cannot read a file (it holds a copy of the rule's text and of the outline's phrases, which
  tools/structure_check.py, run with the option check-schematron, checks against sources/frcp11.txt and spec/rule11-outline.tsv).

  Run it with lxml, together with the other oracles:  python3 -I tools/structure_check.py DOCUMENT.xhtml, with the option all
-->
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt1" schemaVersion="ISO19757-3">
  <sch:title>Rule 11: the structure of a paper, and the state it is in</sch:title>
  <sch:ns prefix="h" uri="http://www.w3.org/1999/xhtml"/>

  <sch:let name="lower" value="'abcdefghijklmnopqrstuvwxyz'"/>
  <sch:let name="upper" value="'ABCDEFGHIJKLMNOPQRSTUVWXYZ'"/>
  <!-- the characters that separate words, and as many blanks to put in their place; a hyphen does not separate words (e-mail), so "warranted-by" is not "warranted by" -->
  <sch:let name="punctuation" value='",.;:()&apos;"'/>
  <sch:let name="blanks" value="'       '"/>
  <sch:let name="rule" value='"Rule 11. Signing Pleadings, Motions, and Other Papers; Representations to the Court; Sanctions (a) Signature. Every pleading, written motion, and other paper must be signed by at least one attorney of record in the attorney&apos;s name-or by a party personally if the party is unrepresented. The paper must state the signer&apos;s address, e-mail address, and telephone number. Unless a rule or statute specifically states otherwise, a pleading need not be verified or accompanied by an affidavit. The court must strike an unsigned paper unless the omission is promptly corrected after being called to the attorney&apos;s or party&apos;s attention. (b) Representations to the Court. By presenting to the court a pleading, written motion, or other paper-whether by signing, filing, submitting, or later advocating it-an attorney or unrepresented party certifies that to the best of the person&apos;s knowledge, information, and belief, formed after an inquiry reasonable under the circumstances: (1) it is not being presented for any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation; (2) the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument for extending, modifying, or reversing existing law or for establishing new law; (3) the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and (4) the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information. (c) Sanctions. (1) In General. If, after notice and a reasonable opportunity to respond, the court determines that Rule 11(b) has been violated, the court may impose an appropriate sanction on any attorney, law firm, or party that violated the rule or is responsible for the violation. Absent exceptional circumstances, a law firm must be held jointly responsible for a violation committed by its partner, associate, or employee. (2) Motion for Sanctions. A motion for sanctions must be made separately from any other motion and must describe the specific conduct that allegedly violates Rule 11(b). The motion must be served under Rule 5, but it must not be filed or be presented to the court if the challenged paper, claim, defense, contention, or denial is withdrawn or appropriately corrected within 21 days after service or within another time the court sets. If warranted, the court may award to the prevailing party the reasonable expenses, including attorney&apos;s fees, incurred for the motion. (3) On the Court&apos;s Initiative. On its own, the court may order an attorney, law firm, or party to show cause why conduct specifically described in the order has not violated Rule 11(b). (4) Nature of a Sanction. A sanction imposed under this rule must be limited to what suffices to deter repetition of the conduct or comparable conduct by others similarly situated. The sanction may include nonmonetary directives; an order to pay a penalty into court; or, if imposed on motion and warranted for effective deterrence, an order directing payment to the movant of part or all of the reasonable attorney&apos;s fees and other expenses directly resulting from the violation. (5) Limitations on Monetary Sanctions. The court must not impose a monetary sanction: (A) against a represented party for violating Rule 11(b)(2); or (B) on its own, unless it issued the show-cause order under Rule 11(c)(3) before voluntary dismissal or settlement of the claims made by or against the party that is, or whose attorneys are, to be sanctioned. (6) Requirements for an Order. An order imposing a sanction must describe the sanctioned conduct and explain the basis for the sanction. (d) Inapplicability to Discovery. This rule does not apply to disclosures and discovery requests, responses, objections, and motions under Rules 26 through 37."'/>
  <sch:let name="provisions" value='" t.title a.caption a.s1.paper a.s1.signed a.s1.unrep a.s2 a.s3 a.s4.act a.s4.unsigned a.s4.corrected b.caption b.lead.presenting b.lead.acts b.lead.certifier b.lead.standard b.lead.inquiry b.1.purpose b.1.examples b.2.contentions b.2.existing b.2.argument b.2.modes b.3.contentions b.3.support b.3.identified b.3.anticipated b.4.denials b.4.warranted b.4.identified b.4.belief c.caption c.1.caption c.1.s1 c.1.s2 c.2.caption c.2.s1 c.2.s2.service c.2.s2.bar c.2.s2.units c.2.s2.events c.2.s2.period c.2.s3 c.3.caption c.3.s1 c.4.caption c.4.s1 c.4.s2 c.5.caption c.5.lead c.5.A c.5.B c.6.caption c.6.s1 d.caption d.s1 "'/>
  <sch:let name="ruleWords" value="concat(' ', normalize-space(translate($rule, $punctuation, $blanks)), ' ')"/>

  <!-- ====================================================================================================================== the file -->
  <sch:pattern id="pattern-envelope">
    <!-- The shape of the file (spec/xhtml-format.md) -->
    <sch:rule context="h:html">
      <sch:assert id="env-body" role="envelope" test="count(h:head)=1 and count(h:body)=1 and count(h:body/*)=1 and count(h:body/h:article)=1">Rule 11 [t.title]: the document is an html element with one head and a body that holds one article, the document</sch:assert>
      <sch:assert id="env-head" role="envelope" test="count(h:head/*)=3 and h:head/*[1][self::h:meta] and h:head/*[2][self::h:title] and h:head/*[3][self::h:style]">Rule 11 [t.title]: the head holds a meta, a title and a style, in that order</sch:assert>
      <sch:assert id="env-title" role="envelope" test="string(h:head/h:title)=string(h:body/h:article/h:section[1]/h:h1)">Rule 11(a) [a.s1.paper]: the title in the head is the title of the paper, which is the heading of the identity</sch:assert>
    </sch:rule>
    <sch:rule context="h:article">
      <sch:assert id="env-type" role="envelope" test="@data-type='Document'">Rule 11 [t.title]: the article is the document, and its data-type is 'Document'</sch:assert>
      <sch:assert id="env-state-value" role="state" test="@data-state='signed' or @data-state='unsigned'">Rule 11(a) [a.s4.unsigned]: a paper is signed or unsigned, and the document says which in data-state</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-elements">
    <!-- Nothing but the elements and attributes of the format -->
    <sch:rule context="h:article//*">
      <sch:assert id="el-known" role="elements" test="self::h:section or self::h:p or self::h:span or self::h:h1 or self::h:h2 or self::h:h3 or self::h:h4 or self::h:h5">Rule 11 [t.title]: an element that the format does not have: <sch:value-of select="local-name()"/></sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-span">
    <sch:rule context="h:article//h:span">
      <sch:assert id="el-span" role="elements" test="(@data-level='clause' and not(@class)) or (not(@data-level) and (@class='rule' or @class='content' or @class='datum' or @class='numeral' or @class='punctuation'))">Rule 11 [t.title]: a span is a clause or has one of the five classes (rule, content, datum, numeral, punctuation)</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-section">
    <sch:rule context="h:article//h:section">
      <sch:assert id="el-section-attributes" role="elements" test="count(@*)=3 and @data-level and @data-type and @data-id">Rule 11 [t.title]: a section has data-level, data-type and data-id, and no other attribute</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-sentence">
    <sch:rule context="h:article//h:p">
      <sch:assert id="el-p-attributes" role="elements" test="count(@*)=1 and @data-type">Rule 11 [t.title]: a sentence has a data-type and no other attribute</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-heading">
    <sch:rule context="h:article//h:h1 | h:article//h:h2 | h:article//h:h3 | h:article//h:h4 | h:article//h:h5">
      <sch:assert id="el-heading-attributes" role="elements" test="count(@*)=0">Rule 11 [t.title]: a heading has no attributes</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-text-outside-spans">
    <!-- No text outside spans; no white space added in sentences, headings, clauses or spans -->
    <sch:rule context="h:p | h:h1 | h:h2 | h:h3 | h:h4 | h:h5 | h:span[@data-level='clause']">
      <sch:assert id="text-outside" role="text-outside" test="not(text()[normalize-space(.)!=''])">Rule 11 [t.title]: text outside a span, in <sch:value-of select="local-name()"/>: <sch:value-of select="normalize-space(text()[normalize-space(.)!=''][1])"/></sch:assert>
      <sch:assert id="whitespace-added" role="whitespace" test="not(text())">Rule 11 [t.title]: white space was added inside <sch:value-of select="local-name()"/>; the text of a sentence is the concatenation of its spans</sch:assert>
    </sch:rule>
    <sch:rule context="h:article | h:section">
      <sch:assert id="text-in-block" role="text-outside" test="not(text()[normalize-space(.)!=''])">Rule 11 [t.title]: text outside a span, in <sch:value-of select="local-name()"/>: <sch:value-of select="normalize-space(text()[normalize-space(.)!=''][1])"/></sch:assert>
    </sch:rule>
    <sch:rule context="h:span[@class]">
      <sch:assert id="span-leaf" role="elements" test="not(*)">Rule 11 [t.title]: a span holds text and nothing else</sch:assert>
      <sch:assert id="span-text" role="elements" test="string-length(.) &gt; 0">Rule 11 [t.title]: a span is not empty</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-sentence-place">
    <sch:rule context="h:p">
      <sch:assert id="sentence-in-paragraph" role="sentence-place" test="parent::h:section[@data-level='paragraph']">Rule 11(b) [b.caption]: a sentence is in a paragraph, and this one is not</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-sentences-only-in-paragraphs">
    <sch:rule context="h:section[@data-level='paragraph']">
      <sch:assert id="paragraph-holds-sentences" role="sentence-place" test="not(h:section)">Rule 11(b) [b.caption]: a paragraph holds sentences, not sections</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-no-sentences-in-sections">
    <sch:rule context="h:section[not(@data-level='paragraph')]">
      <sch:assert id="section-holds-no-sentence" role="sentence-place" test="not(h:p)">Rule 11(b) [b.caption]: only a paragraph holds sentences; this is a <sch:value-of select="@data-level"/></sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== the rule's own words -->
  <sch:pattern id="pattern-rule-spans">
    <!-- Every span of the rule's words names its words and its provision, and is a verbatim fragment of the rule -->
    <sch:rule context="h:span[@class='rule']">
      <sch:let name="w" value="normalize-space(translate(., $punctuation, $blanks))"/>
      <sch:let name="wlow" value="concat(translate(substring($w, 1, 1), $upper, $lower), substring($w, 2))"/>
      <sch:let name="wup" value="concat(translate(substring($w, 1, 1), $lower, $upper), substring($w, 2))"/>
      <sch:assert id="rule-words" role="rule-span" test="@data-words and string-length(@data-words) &gt; 0">Rule 11 [t.title]: a rule span names its words in data-words</sch:assert>
      <sch:assert id="rule-provision" role="rule-span" test="@data-provision and contains($provisions, concat(' ', @data-provision, ' '))">Rule 11 [t.title]: a rule span names, in data-provision, a provision that the outline of the rule has: <sch:value-of select="@data-provision"/></sch:assert>
      <sch:assert id="rule-padding" role="whitespace" test=". = normalize-space(.)">Rule 11 [t.title]: white space was added to the rule's words '<sch:value-of select="."/>'</sch:assert>
      <sch:assert id="rule-verbatim" role="rule-span" test="contains($ruleWords, concat(' ', $w, ' ')) or contains($ruleWords, concat(' ', $wlow, ' ')) or contains($ruleWords, concat(' ', $wup, ' '))">Rule 11 [t.title]: '<sch:value-of select="."/>' is not a verbatim fragment of the rule</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- the phrase of a provision contains the words of a span that cites it (an abstract pattern, instantiated once for each provision of the outline) -->
  <sch:pattern abstract="true" id="outline-phrase">
    <sch:rule context="h:span[@class='rule'][@data-provision='$provisionid']">
      <sch:let name="w" value="normalize-space(translate(., $punctuation, $blanks))"/>
      <sch:let name="wlow" value="concat(translate(substring($w, 1, 1), $upper, $lower), substring($w, 2))"/>
      <sch:let name="wup" value="concat(translate(substring($w, 1, 1), $lower, $upper), substring($w, 2))"/>
      <sch:assert role="rule-span" test="contains(concat(' ', normalize-space(translate($phrasetext, $punctuation, $blanks)), ' '), concat(' ', $w, ' ')) or contains(concat(' ', normalize-space(translate($phrasetext, $punctuation, $blanks)), ' '), concat(' ', $wlow, ' ')) or contains(concat(' ', normalize-space(translate($phrasetext, $punctuation, $blanks)), ' '), concat(' ', $wup, ' '))">$citation [$provisionid]: '<sch:value-of select="."/>' is not a verbatim fragment of the phrase of provision $provisionid</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-t-title"><sch:param name="provisionid" value="t.title"/><sch:param name="citation" value="Rule 11"/><sch:param name="phrasetext" value='"Signing Pleadings, Motions, and Other Papers; Representations to the Court; Sanctions"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-caption"><sch:param name="provisionid" value="a.caption"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"Signature."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s1-paper"><sch:param name="provisionid" value="a.s1.paper"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"Every pleading, written motion, and other paper"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s1-signed"><sch:param name="provisionid" value="a.s1.signed"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"must be signed by at least one attorney of record in the attorney&apos;s name"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s1-unrep"><sch:param name="provisionid" value="a.s1.unrep"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"or by a party personally if the party is unrepresented"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s2"><sch:param name="provisionid" value="a.s2"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"The paper must state the signer&apos;s address, e-mail address, and telephone number."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s3"><sch:param name="provisionid" value="a.s3"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"Unless a rule or statute specifically states otherwise, a pleading need not be verified or accompanied by an affidavit."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s4-act"><sch:param name="provisionid" value="a.s4.act"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"The court must strike"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s4-unsigned"><sch:param name="provisionid" value="a.s4.unsigned"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"an unsigned paper"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-a-s4-corrected"><sch:param name="provisionid" value="a.s4.corrected"/><sch:param name="citation" value="Rule 11(a)"/><sch:param name="phrasetext" value='"unless the omission is promptly corrected after being called to the attorney&apos;s or party&apos;s attention."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-caption"><sch:param name="provisionid" value="b.caption"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"Representations to the Court."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-lead-presenting"><sch:param name="provisionid" value="b.lead.presenting"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"By presenting to the court a pleading, written motion, or other paper"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-lead-acts"><sch:param name="provisionid" value="b.lead.acts"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"whether by signing, filing, submitting, or later advocating it"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-lead-certifier"><sch:param name="provisionid" value="b.lead.certifier"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"an attorney or unrepresented party certifies that"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-lead-standard"><sch:param name="provisionid" value="b.lead.standard"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"to the best of the person&apos;s knowledge, information, and belief,"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-lead-inquiry"><sch:param name="provisionid" value="b.lead.inquiry"/><sch:param name="citation" value="Rule 11(b)"/><sch:param name="phrasetext" value='"formed after an inquiry reasonable under the circumstances:"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-1-purpose"><sch:param name="provisionid" value="b.1.purpose"/><sch:param name="citation" value="Rule 11(b)(1)"/><sch:param name="phrasetext" value='"it is not being presented for any improper purpose,"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-1-examples"><sch:param name="provisionid" value="b.1.examples"/><sch:param name="citation" value="Rule 11(b)(1)"/><sch:param name="phrasetext" value='"such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation;"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-2-contentions"><sch:param name="provisionid" value="b.2.contentions"/><sch:param name="citation" value="Rule 11(b)(2)"/><sch:param name="phrasetext" value='"the claims, defenses, and other legal contentions"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-2-existing"><sch:param name="provisionid" value="b.2.existing"/><sch:param name="citation" value="Rule 11(b)(2)"/><sch:param name="phrasetext" value='"are warranted by existing law"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-2-argument"><sch:param name="provisionid" value="b.2.argument"/><sch:param name="citation" value="Rule 11(b)(2)"/><sch:param name="phrasetext" value='"or by a nonfrivolous argument for"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-2-modes"><sch:param name="provisionid" value="b.2.modes"/><sch:param name="citation" value="Rule 11(b)(2)"/><sch:param name="phrasetext" value='"extending, modifying, or reversing existing law or for establishing new law;"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-3-contentions"><sch:param name="provisionid" value="b.3.contentions"/><sch:param name="citation" value="Rule 11(b)(3)"/><sch:param name="phrasetext" value='"the factual contentions"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-3-support"><sch:param name="provisionid" value="b.3.support"/><sch:param name="citation" value="Rule 11(b)(3)"/><sch:param name="phrasetext" value='"have evidentiary support"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-3-identified"><sch:param name="provisionid" value="b.3.identified"/><sch:param name="citation" value="Rule 11(b)(3)"/><sch:param name="phrasetext" value='"or, if specifically so identified,"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-3-anticipated"><sch:param name="provisionid" value="b.3.anticipated"/><sch:param name="citation" value="Rule 11(b)(3)"/><sch:param name="phrasetext" value='"will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-4-denials"><sch:param name="provisionid" value="b.4.denials"/><sch:param name="citation" value="Rule 11(b)(4)"/><sch:param name="phrasetext" value='"the denials of factual contentions"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-4-warranted"><sch:param name="provisionid" value="b.4.warranted"/><sch:param name="citation" value="Rule 11(b)(4)"/><sch:param name="phrasetext" value='"are warranted on the evidence"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-4-identified"><sch:param name="provisionid" value="b.4.identified"/><sch:param name="citation" value="Rule 11(b)(4)"/><sch:param name="phrasetext" value='"or, if specifically so identified,"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-b-4-belief"><sch:param name="provisionid" value="b.4.belief"/><sch:param name="citation" value="Rule 11(b)(4)"/><sch:param name="phrasetext" value='"are reasonably based on belief or a lack of information."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-caption"><sch:param name="provisionid" value="c.caption"/><sch:param name="citation" value="Rule 11(c)"/><sch:param name="phrasetext" value='"Sanctions."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-1-caption"><sch:param name="provisionid" value="c.1.caption"/><sch:param name="citation" value="Rule 11(c)(1)"/><sch:param name="phrasetext" value='"In General."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-1-s1"><sch:param name="provisionid" value="c.1.s1"/><sch:param name="citation" value="Rule 11(c)(1)"/><sch:param name="phrasetext" value='"If, after notice and a reasonable opportunity to respond, the court determines that Rule 11(b) has been violated, the court may impose an appropriate sanction on any attorney, law firm, or party that violated the rule or is responsible for the violation."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-1-s2"><sch:param name="provisionid" value="c.1.s2"/><sch:param name="citation" value="Rule 11(c)(1)"/><sch:param name="phrasetext" value='"Absent exceptional circumstances, a law firm must be held jointly responsible for a violation committed by its partner, associate, or employee."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-caption"><sch:param name="provisionid" value="c.2.caption"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"Motion for Sanctions."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s1"><sch:param name="provisionid" value="c.2.s1"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"A motion for sanctions must be made separately from any other motion and must describe the specific conduct that allegedly violates Rule 11(b)."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s2-service"><sch:param name="provisionid" value="c.2.s2.service"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"The motion must be served under Rule 5,"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s2-bar"><sch:param name="provisionid" value="c.2.s2.bar"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"but it must not be filed or be presented to the court if"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s2-units"><sch:param name="provisionid" value="c.2.s2.units"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"the challenged paper, claim, defense, contention, or denial"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s2-events"><sch:param name="provisionid" value="c.2.s2.events"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"is withdrawn or appropriately corrected"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s2-period"><sch:param name="provisionid" value="c.2.s2.period"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"within 21 days after service or within another time the court sets."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-2-s3"><sch:param name="provisionid" value="c.2.s3"/><sch:param name="citation" value="Rule 11(c)(2)"/><sch:param name="phrasetext" value='"If warranted, the court may award to the prevailing party the reasonable expenses, including attorney&apos;s fees, incurred for the motion."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-3-caption"><sch:param name="provisionid" value="c.3.caption"/><sch:param name="citation" value="Rule 11(c)(3)"/><sch:param name="phrasetext" value='"On the Court&apos;s Initiative."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-3-s1"><sch:param name="provisionid" value="c.3.s1"/><sch:param name="citation" value="Rule 11(c)(3)"/><sch:param name="phrasetext" value='"On its own, the court may order an attorney, law firm, or party to show cause why conduct specifically described in the order has not violated Rule 11(b)."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-4-caption"><sch:param name="provisionid" value="c.4.caption"/><sch:param name="citation" value="Rule 11(c)(4)"/><sch:param name="phrasetext" value='"Nature of a Sanction."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-4-s1"><sch:param name="provisionid" value="c.4.s1"/><sch:param name="citation" value="Rule 11(c)(4)"/><sch:param name="phrasetext" value='"A sanction imposed under this rule must be limited to what suffices to deter repetition of the conduct or comparable conduct by others similarly situated."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-4-s2"><sch:param name="provisionid" value="c.4.s2"/><sch:param name="citation" value="Rule 11(c)(4)"/><sch:param name="phrasetext" value='"The sanction may include nonmonetary directives; an order to pay a penalty into court; or, if imposed on motion and warranted for effective deterrence, an order directing payment to the movant of part or all of the reasonable attorney&apos;s fees and other expenses directly resulting from the violation."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-5-caption"><sch:param name="provisionid" value="c.5.caption"/><sch:param name="citation" value="Rule 11(c)(5)"/><sch:param name="phrasetext" value='"Limitations on Monetary Sanctions."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-5-lead"><sch:param name="provisionid" value="c.5.lead"/><sch:param name="citation" value="Rule 11(c)(5)"/><sch:param name="phrasetext" value='"The court must not impose a monetary sanction:"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-5-A"><sch:param name="provisionid" value="c.5.A"/><sch:param name="citation" value="Rule 11(c)(5)"/><sch:param name="phrasetext" value='"against a represented party for violating Rule 11(b)(2); or"'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-5-B"><sch:param name="provisionid" value="c.5.B"/><sch:param name="citation" value="Rule 11(c)(5)"/><sch:param name="phrasetext" value='"on its own, unless it issued the show-cause order under Rule 11(c)(3) before voluntary dismissal or settlement of the claims made by or against the party that is, or whose attorneys are, to be sanctioned."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-6-caption"><sch:param name="provisionid" value="c.6.caption"/><sch:param name="citation" value="Rule 11(c)(6)"/><sch:param name="phrasetext" value='"Requirements for an Order."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-c-6-s1"><sch:param name="provisionid" value="c.6.s1"/><sch:param name="citation" value="Rule 11(c)(6)"/><sch:param name="phrasetext" value='"An order imposing a sanction must describe the sanctioned conduct and explain the basis for the sanction."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-d-caption"><sch:param name="provisionid" value="d.caption"/><sch:param name="citation" value="Rule 11(d)"/><sch:param name="phrasetext" value='"Inapplicability to Discovery."'/></sch:pattern>
  <sch:pattern is-a="outline-phrase" id="phrase-d-s1"><sch:param name="provisionid" value="d.s1"/><sch:param name="citation" value="Rule 11(d)"/><sch:param name="phrasetext" value='"This rule does not apply to disclosures and discovery requests, responses, objections, and motions under Rules 26 through 37."'/></sch:pattern>

  <sch:pattern id="pattern-numerals">
    <!-- Numerals have their forms: a subdivision label such as (b)(2), or an item number such as 7. -->
    <sch:rule context="h:span[@class='numeral']">
      <sch:assert id="numeral-form" role="numeral" test="(starts-with(., '(') and substring(., string-length(.))=')' and translate(., '()abcdefghijklmnopqrstuvwxyz0123456789', '')='' and not(contains(., '()'))) or (string-length(.) &gt; 1 and substring(., string-length(.))='.' and translate(substring(., 1, string-length(.) - 1), '0123456789', '')='')">Rule 11 [t.title]: '<sch:value-of select="."/>' is neither a subdivision label such as (b)(2) nor an item number such as 7.</sch:assert>
    </sch:rule>
    <sch:rule context="h:span[@class='punctuation']">
      <sch:assert id="punctuation-form" role="whitespace" test="string-length(.) &gt; 0 and translate(., ' .,:;()&#8212;-', '')='' and not(contains(., '  '))">Rule 11 [t.title]: '<sch:value-of select="."/>' is not punctuation with single spaces</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== origins -->
  <sch:pattern id="pattern-origins">
    <!-- Every content and datum span says where its text comes from, in a form of the format, and the owner is the paper or the paragraph -->
    <sch:rule context="h:span[@class='content' or @class='datum']">
      <sch:let name="owner" value="substring-before(@data-origin, '/')"/>
      <sch:let name="path" value="substring-after(@data-origin, '/')"/>
      <sch:let name="ofPaper" value="$path='title' or $path='court' or $path='proponent' or $path='matter' or $path='date' or $path='purpose' or $path='denials' or starts-with($path, 'affidavit/') or starts-with($path, 'signature/') or starts-with($path, 'signer[')"/>
      <sch:let name="ofParagraph" value="$path='text' or $path='heading' or $path='denies' or $path='source' or starts-with($path, 'warrant[') or starts-with($path, 'support/') or starts-with($path, 'identification')"/>
      <sch:assert id="origin-present" role="origin" test="@data-origin and $owner != '' and $path != ''">Rule 11 [t.title]: a content or datum span has a data-origin, owner/path</sch:assert>
      <sch:assert id="origin-form" role="origin" test="not(@data-origin) or $ofPaper or $ofParagraph">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' is not one of the forms in spec/xhtml-format.md</sch:assert>
      <sch:assert id="origin-owner-paper" role="origin" test="not($ofPaper) or $owner = ancestor::h:article/@data-id">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' belongs to the paper, and its owner is not the id of the document</sch:assert>
      <sch:assert id="origin-owner-paragraph" role="origin" test="$ofPaper or not($ofParagraph) or $owner = (ancestor::h:section[@data-level='paragraph'])[last()]/@data-id">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' belongs to a paragraph, and its owner is not the id of the paragraph it stands in</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-digest">
    <sch:rule context="h:span[@class='datum'][substring(@data-origin, string-length(@data-origin) - 15)='signature/digest']">
      <sch:assert id="digest-form" role="digest" test="starts-with(., 'sha256:') and string-length(.)=71 and translate(substring(., 8), '0123456789abcdef', '')=''">Rule 11(a) [a.s1.signed]: the digest that a signature binds is shown as sha256: and 64 hexadecimal digits (its value is recomputed by structure_check.py, which XPath 1.0 cannot)</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== identifiers, levels, headings, item numbers -->
  <sch:pattern id="pattern-identifiers">
    <!-- Identifiers are unique in the document -->
    <sch:rule context="h:article | h:section">
      <sch:assert id="id-form" role="ids" test="string-length(@data-id) &gt; 0 and translate(@data-id, 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789._-', '')='' and contains('abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789', substring(@data-id, 1, 1))">Rule 11 [t.title]: '<sch:value-of select="@data-id"/>' is not an identifier</sch:assert>
      <sch:assert id="id-unique" role="ids" test="count(//*[@data-id=current()/@data-id])=1">Rule 11 [t.title]: the id '<sch:value-of select="@data-id"/>' is used twice in the document</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-heading-levels">
    <!-- h1 is the title; h2 a part; h3 a section; h4 a subsection, or a paragraph in a section; h5 a paragraph in a subsection -->
    <sch:rule context="h:section[@data-id='identity']">
      <sch:assert id="heading-identity" role="heading" test="h:h1 and not(h:h2 or h:h3 or h:h4 or h:h5) and count(h:h1)=1">Rule 11(a) [a.s1.paper]: the title of the paper is the h1 heading of the identity</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-level='part']">
      <sch:assert id="heading-part" role="heading" test="count(h:h2)=1 and not(h:h1 or h:h3 or h:h4 or h:h5)">Rule 11 [t.title]: a part has one heading, an h2</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-level='section'][not(@data-id='identity')]">
      <sch:assert id="heading-section" role="heading" test="count(h:h3)=1 and not(h:h1 or h:h2 or h:h4 or h:h5)">Rule 11 [t.title]: a section has one heading, an h3</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-level='subsection']">
      <sch:assert id="heading-subsection" role="heading" test="count(h:h4)=1 and not(h:h1 or h:h2 or h:h3 or h:h5)">Rule 11 [t.title]: a subsection has one heading, an h4</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-level='paragraph'][parent::h:section[@data-level='subsection']]">
      <sch:assert id="heading-paragraph-in-subsection" role="heading" test="not(h:h1 or h:h2 or h:h3 or h:h4)">Rule 11 [t.title]: a paragraph in a subsection has an h5 heading, or none</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-level='paragraph'][not(parent::h:section[@data-level='subsection'])]">
      <sch:assert id="heading-paragraph" role="heading" test="not(h:h1 or h:h2 or h:h3 or h:h5)">Rule 11 [t.title]: a paragraph in a section has an h4 heading, or none</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-captions">
    <!-- The captions that the rule gives its subdivisions -->
    <sch:rule context="h:section[@data-id='a']">
      <sch:assert id="caption-a" role="heading" test="string(h:h2)='(a) Signature'">Rule 11(a) [a.caption]: the heading of subdivision (a) is '(a) Signature'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b']">
      <sch:assert id="caption-b" role="heading" test="string(h:h2)='(b) Representations to the Court'">Rule 11(b) [b.caption]: the heading of subdivision (b) is '(b) Representations to the Court'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_1']">
      <sch:assert id="caption-b1" role="heading" test="string(h:h3)='(b)(1) Improper purpose'">Rule 11(b)(1) [b.1.purpose]: the heading of paragraph (1) is '(b)(1) Improper purpose'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_2']">
      <sch:assert id="caption-b2" role="heading" test="string(h:h3)='(b)(2) Claims, defenses, and other legal contentions'">Rule 11(b)(2) [b.2.contentions]: the heading of paragraph (2) is '(b)(2) Claims, defenses, and other legal contentions'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_3']">
      <sch:assert id="caption-b3" role="heading" test="string(h:h3)='(b)(3) Factual contentions'">Rule 11(b)(3) [b.3.contentions]: the heading of paragraph (3) is '(b)(3) Factual contentions'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_4']">
      <sch:assert id="caption-b4" role="heading" test="string(h:h3)='(b)(4) Denials of factual contentions'">Rule 11(b)(4) [b.4.denials]: the heading of paragraph (4) is '(b)(4) Denials of factual contentions'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SupportedSubsection']">
      <sch:assert id="caption-supported" role="heading" test="string(h:h4)='Evidentiary support'">Rule 11(b)(3) [b.3.support]: the factual contentions that have evidentiary support are under the heading 'Evidentiary support'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='IdentifiedSubsection']">
      <sch:assert id="caption-identified" role="heading" test="string(h:h4)='Specifically so identified'">Rule 11(b)(3) [b.3.identified]: the factual contentions that are specifically so identified are under the heading 'Specifically so identified'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='WarrantedDenialsSubsection']">
      <sch:assert id="caption-warranted" role="heading" test="string(h:h4)='Warranted on the evidence'">Rule 11(b)(4) [b.4.warranted]: the denials that are warranted on the evidence are under the heading 'Warranted on the evidence'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='BeliefDenialsSubsection']">
      <sch:assert id="caption-belief" role="heading" test="string(h:h4)='Specifically so identified'">Rule 11(b)(4) [b.4.identified]: the denials that are specifically so identified are under the heading 'Specifically so identified'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='LegalContentionParagraph' or @data-type='SupportedParagraph' or @data-type='IdentifiedParagraph' or @data-type='WarrantedDenialParagraph' or @data-type='BeliefDenialParagraph']">
      <sch:assert id="caption-item" role="numeral" test="*[self::h:h4 or self::h:h5]/h:span[1][@class='numeral'] and translate(substring(*[self::h:h4 or self::h:h5]/h:span[1], string-length(*[self::h:h4 or self::h:h5]/h:span[1])), '.', '')=''">Rule 11(b) [b.caption]: an item of paragraph (2), (3) or (4) begins with its number, such as 7.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-item-numbers-ascend">
    <!-- Item numbers within a section ascend -->
    <sch:rule context="h:section[@data-level='paragraph'][*[self::h:h4 or self::h:h5]/h:span[1][@class='numeral']]">
      <sch:let name="n" value="number(substring-before(*[self::h:h4 or self::h:h5]/h:span[1], '.'))"/>
      <sch:let name="previous" value="(preceding-sibling::h:section[@data-level='paragraph'][*[self::h:h4 or self::h:h5]/h:span[1][@class='numeral']])[last()]"/>
      <sch:assert id="items-ascend" role="item-numbers" test="not($previous) or number(substring-before($previous/*[self::h:h4 or self::h:h5]/h:span[1], '.')) &lt; $n">Rule 11(b) [b.caption]: item numbers ascend within a section, and <sch:value-of select="$n"/> does not follow a smaller number</sch:assert>
      <sch:assert id="items-unique" role="item-numbers" test="count(ancestor::h:section[@data-id='b_3' or @data-id='b_4']//h:section[@data-level='paragraph'][*[self::h:h4 or self::h:h5]/h:span[1]=current()/*[self::h:h4 or self::h:h5]/h:span[1]]) &lt;= 1">Rule 11(b) [b.caption]: item number <sch:value-of select="$n"/> is used twice in the section</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== 11(a) -->
  <sch:pattern id="pattern-a-order">
    <!-- Rule 11(a): the identity, then subdivision (a), then subdivision (b) -->
    <sch:rule context="h:article">
      <sch:assert id="a-order" role="order" test="count(h:section)=3 and h:section[1]/@data-id='identity' and h:section[2]/@data-id='a' and h:section[3]/@data-id='b' and h:section[1]/@data-type='Identity' and h:section[3]/@data-type='RepresentationsPart'">Rule 11(a) [a.caption]: after the identity come subdivision (a) and then subdivision (b), in that order</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-a-identity">
    <!-- Rule 11(a) and (b): the paper says what it is (a pleading, written motion, or other paper) and to what court it is presented -->
    <sch:rule context="h:section[@data-type='IdentityParagraph']">
      <sch:assert id="a-category" role="order" test="h:p[1]='Pleading.' or h:p[1]='Written motion.' or h:p[1]='Other paper.'">Rule 11(a) [a.s1.paper]: the paper is a pleading, a written motion, or another paper, and its first sentence says which</sch:assert>
      <sch:assert id="a-court" role="order" test="h:p[2]/h:span[1][h:span[1][@class='rule'][.='The court']][substring(., string-length(.))=':'] and h:p[2]//h:span[@class='datum']">Rule 11(b) [b.lead.presenting]: the paper is presented to a court, and its second sentence labelled 'The court' says which</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-a-state-unsigned">
    <!-- Rule 11(a): an unsigned paper -->
    <sch:rule context="h:article[@data-state='unsigned']">
      <sch:assert id="a-unsigned-part" role="state" test="h:section[@data-id='a']/@data-type='UnsignedPart'">Rule 11(a) [a.s4.unsigned]: the document says it is unsigned and subdivision (a) is not that of an unsigned paper</sch:assert>
      <sch:assert id="a-unsigned-sentence" role="unsigned" test="h:section[@data-id='a']//h:p[.='Unsigned.'][h:span[1]/h:span[1][@class='rule'][.='Unsigned']]">Rule 11(a) [a.s4.unsigned]: an unsigned paper has the sentence 'Unsigned.'</sch:assert>
      <sch:assert id="a-unsigned-no-signer" role="unsigned" test="not(.//h:section[@data-type='SignerParagraph'])">Rule 11(a) [a.s1.signed]: an unsigned paper has no signer paragraph</sch:assert>
      <sch:assert id="a-unsigned-no-signed" role="unsigned" test="not(.//h:p[h:span[1]/h:span[1][@class='rule'][.='Signed']]) and not(.//h:section[@data-type='SignedParagraph'])">Rule 11(a) [a.s1.signed]: an unsigned paper has no 'Signed:' sentence</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='UnsignedParagraph']">
      <sch:assert id="a-unsigned-slot" role="unsigned" test="h:p[h:span[1][h:span[1][@class='rule'][.='Address, e-mail address, and telephone number']][substring(., string-length(.))=':']] and not(.//h:span[@class='datum'])">Rule 11(a) [a.s2]: an unsigned paper has the slot for the signer's address, e-mail address, and telephone number, and the slot is empty</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-a-state-signed">
    <!-- Rule 11(a): a signed paper -->
    <sch:rule context="h:article[@data-state='signed']">
      <sch:assert id="a-signed-part" role="state" test="h:section[@data-id='a']/@data-type='SignedPart'">Rule 11(a) [a.s1.signed]: the document says it is signed and subdivision (a) is not that of a signed paper</sch:assert>
      <sch:assert id="a-signed-signer" role="signed" test="h:section[@data-id='a']/h:section[@data-type='SignerParagraph']">Rule 11(a) [a.s1.signed]: a signed paper has at least one signer paragraph: it is signed by at least one attorney of record, or by a party personally if the party is unrepresented</sch:assert>
      <sch:assert id="a-signed-no-unsigned" role="signed" test="not(.//h:p[.='Unsigned.'])">Rule 11(a) [a.s4.unsigned]: a signed paper does not have the sentence 'Unsigned.'</sch:assert>
      <sch:assert id="a-signed-signed" role="signed" test="count(h:section[@data-id='a']/h:section[@data-type='SignedParagraph'])=1">Rule 11(a) [a.s1.signed]: a signed paper has one paragraph that says it is signed</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SignerParagraph']">
      <sch:assert id="a-signer-capacity" role="signed" test="count(.//h:span[@class='rule'][.='attorney of record' or .='unrepresented party'])=1">Rule 11(a) [a.s1.signed]: a signer says in what capacity the signer signs: as an attorney of record, or as an unrepresented party</sch:assert>
      <sch:assert id="a-signer-contact" role="signed" test="count(h:p[h:span[1][h:span[1][@class='rule'][.='Address, e-mail address, and telephone number']][substring(., string-length(.))=':']])=1">Rule 11(a) [a.s2]: the paper must state the signer's address, e-mail address, and telephone number, in one sentence of the signer's paragraph</sch:assert>
      <sch:assert id="a-signer-address" role="signed" test="count(.//h:span[@class='datum'][contains(@data-origin, '/contact/address')][string-length(normalize-space(.)) &gt; 0])=1">Rule 11(a) [a.s2]: the paper must state the signer's address</sch:assert>
      <sch:assert id="a-signer-email" role="signed" test="count(.//h:span[@class='datum'][contains(@data-origin, '/contact/email')][contains(., '@')])=1">Rule 11(a) [a.s2]: the paper must state the signer's e-mail address</sch:assert>
      <sch:assert id="a-signer-telephone" role="signed" test="count(.//h:span[@class='datum'][contains(@data-origin, '/contact/telephone')][string-length(normalize-space(.)) &gt; 0])=1">Rule 11(a) [a.s2]: the paper must state the signer's telephone number</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SignedParagraph']/h:p">
      <sch:assert id="a-signed-label" role="signed" test="h:span[1][h:span[1][@class='rule'][.='Signed']][substring(., string-length(.))=':']">Rule 11(a) [a.s1.signed]: the signed paragraph says 'Signed:'</sch:assert>
      <sch:assert id="a-signed-date" role="signed" test="count(.//h:span[@class='datum'][contains(@data-origin, '/signature/date')])=1 and count(.//h:span[@class='datum'][contains(@data-origin, '/signature/digest')])=1">Rule 11(a) [a.s1.signed]: the 'Signed:' sentence has the date of the signature and the digest of the signed content, once each</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-a-part-order">
    <sch:rule context="h:section[@data-type='SignedPart']">
      <sch:assert id="a-signed-order" role="order" test="not(h:section[@data-type='SignerParagraph']/preceding-sibling::h:section[@data-type='SignedParagraph' or @data-type='VerificationParagraph']) and not(h:section[@data-type='SignedParagraph']/preceding-sibling::h:section[@data-type='VerificationParagraph']) and count(h:section)=count(h:section[@data-type='SignerParagraph' or @data-type='SignedParagraph' or @data-type='VerificationParagraph'])">Rule 11(a) [a.s1.signed]: subdivision (a) of a signed paper has its signer paragraphs, then the paragraph that says it is signed, then the affidavit, if any</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='UnsignedPart']">
      <sch:assert id="a-unsigned-order" role="order" test="h:section[1]/@data-type='UnsignedParagraph' and count(h:section)=count(h:section[@data-type='UnsignedParagraph' or @data-type='VerificationParagraph']) and count(h:section[@data-type='UnsignedParagraph'])=1">Rule 11(a) [a.s4.unsigned]: subdivision (a) of an unsigned paper has the paragraph that says it is unsigned, then the affidavit, if any</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-a-affidavit">
    <!-- Rule 11(a): a pleading need not be verified or accompanied by an affidavit unless a rule or statute says so; if it is, the paragraph has an affidavit sentence -->
    <sch:rule context="h:section[@data-type='VerificationParagraph']">
      <sch:assert id="a-affidavit" role="affidavit" test="h:p[h:span[1][h:span[1][@class='rule'][.='Affidavit']][substring(., string-length(.))=':']] and .//h:span[@class='datum'][contains(@data-origin, 'affidavit/declarant')] and .//h:span[@class='content'][contains(@data-origin, 'affidavit/text')]">Rule 11(a) [a.s3]: a paragraph of verification has a sentence labelled 'Affidavit', which says who declares and what is declared</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== 11(b) -->
  <sch:pattern id="pattern-b-order">
    <!-- Rule 11(b): paragraphs (1) to (4), in order -->
    <sch:rule context="h:section[@data-id='b']">
      <sch:assert id="b-order" role="order" test="count(h:section)=4 and h:section[1]/@data-id='b_1' and h:section[2]/@data-id='b_2' and h:section[3]/@data-id='b_3' and h:section[4]/@data-id='b_4'">Rule 11(b) [b.caption]: subdivision (b) has paragraphs (1) to (4), in that order</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_3']">
      <sch:assert id="b3-order" role="order" test="not(h:section[@data-type='SupportedSubsection']/preceding-sibling::h:section[@data-type='IdentifiedSubsection']) and count(h:section)=count(h:section[@data-type='SupportedSubsection' or @data-type='IdentifiedSubsection'])">Rule 11(b)(3) [b.3.identified]: the factual contentions are under 'Evidentiary support' and then under 'Specifically so identified'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_4']">
      <sch:assert id="b4-order" role="order" test="not(h:section[@data-type='WarrantedDenialsSubsection']/preceding-sibling::h:section[@data-type='BeliefDenialsSubsection']) and (count(h:section)=0 or (count(h:section)=1 and h:section[@data-type='NoDenialsParagraph']) or count(h:section)=count(h:section[@data-type='WarrantedDenialsSubsection' or @data-type='BeliefDenialsSubsection']))">Rule 11(b)(4) [b.4.denials]: the denials are under 'Warranted on the evidence' and then under 'Specifically so identified', or the paper states that it has none</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b1-purpose">
    <sch:rule context="h:section[@data-id='b_1']">
      <sch:assert id="b1-purpose" role="purpose" test="count(h:section)=1 and count(h:section/h:p)=1 and h:section/h:p//h:span[@class='content'][contains(@data-origin, '/purpose')]">Rule 11(b)(1) [b.1.purpose]: the paper's purpose is stated once, in the signer's own words</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b2-legal-contentions">
    <!-- Rule 11(b)(2): every legal contention is warranted by existing law or by a nonfrivolous argument -->
    <sch:rule context="h:section[@data-id='b_2']/h:section">
      <sch:assert id="b2-contention-first" role="warrant" test="h:p[1]//h:span[@class='content'][contains(@data-origin, '/text')]">Rule 11(b)(2) [b.2.contentions]: a legal contention begins with the contention, in the author's words</sch:assert>
      <sch:assert id="b2-warrant" role="warrant" test="h:p[h:span[1][h:span[1][@class='rule'][.='Warranted by']][substring(., string-length(.))=':']]">Rule 11(b)(2) [b.2.existing]: the legal contention <sch:value-of select="@data-id"/> has no sentence labelled 'Warranted by': it must be warranted by existing law or by a nonfrivolous argument</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-b2-warrants">
    <sch:rule context="h:section[@data-id='b_2']/h:section/h:p[h:span[1][h:span[1][@class='rule'][.='Warranted by']]]">
      <sch:assert id="b2-authority" role="authority" test="not(.//h:span[@class='rule'][.='existing law']) or .//h:span[@class='datum'][contains(@data-origin, '/authorities/')]">Rule 11(b)(2) [b.2.existing]: a warrant by existing law names at least one authority</sch:assert>
      <sch:assert id="b2-argument" role="warrant" test=".//h:span[@class='rule'][.='existing law'] or .//h:span[@class='content'][contains(@data-origin, '/argument')]">Rule 11(b)(2) [b.2.argument]: a warrant by a nonfrivolous argument states the argument</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b2-anchors">
    <sch:rule context="h:section[@data-id='b_2']/h:section/h:p[h:span[1][h:span[1][@class='rule'][.='Existing law']]]">
      <sch:assert id="b2-anchors" role="authority" test=".//h:span[@class='datum'][contains(@data-origin, '/anchors/')]">Rule 11(b)(2) [b.2.existing]: the existing law that a nonfrivolous argument builds on is named</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b3-support">
    <!-- Rule 11(b)(3): factual contentions have evidentiary support or, if specifically so identified, will likely have it -->
    <sch:rule context="h:section[@data-id='b_3']/h:section[h:h4='Evidentiary support']/h:section">
      <sch:assert id="b3-support-sentence" role="support" test="h:p[h:span[1][h:span[1][@class='rule'][.='Evidentiary support']][substring(., string-length(.))=':']]">Rule 11(b)(3) [b.3.support]: the factual contention <sch:value-of select="@data-id"/> is under 'Evidentiary support' and has no 'Evidentiary support:' sentence</sch:assert>
      <sch:assert id="b3-support-item" role="support" test="h:p[h:span[1][h:span[1][@class='rule'][.='Evidentiary support']]]//h:span[@class='datum'][contains(@data-origin, '/support/')]">Rule 11(b)(3) [b.3.support]: the 'Evidentiary support:' sentence names at least one item of evidence</sch:assert>
      <sch:assert id="b3-support-type" role="support" test="@data-type='SupportedParagraph'">Rule 11(b)(3) [b.3.support]: a paragraph under 'Evidentiary support' is a SupportedParagraph</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_3']/h:section[h:h4='Specifically so identified']/h:section">
      <sch:assert id="b3-identified-no-support" role="identified" test="not(h:p[h:span[1][h:span[1][@class='rule'][.='Evidentiary support']][substring(., string-length(.))=':']])">Rule 11(b)(3) [b.3.identified]: a factual contention specifically so identified has no 'Evidentiary support:' sentence; its support is anticipated, not evidenced</sch:assert>
      <sch:assert id="b3-identified-type" role="identified" test="@data-type='IdentifiedParagraph'">Rule 11(b)(3) [b.3.identified]: a paragraph under 'Specifically so identified' is an IdentifiedParagraph</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b4-denials">
    <!-- Rule 11(b)(4): denials are warranted on the evidence or, if specifically so identified, reasonably based on belief or a lack of information -->
    <sch:rule context="h:section[@data-id='b_4']/h:section[h:h4='Warranted on the evidence']/h:section">
      <sch:assert id="b4-warranted-sentence" role="denial" test="h:p[h:span[1][h:span[1][@class='rule'][.='Warranted on the evidence']][substring(., string-length(.))=':']]">Rule 11(b)(4) [b.4.warranted]: the denial <sch:value-of select="@data-id"/> is under 'Warranted on the evidence' and has no 'Warranted on the evidence:' sentence</sch:assert>
      <sch:assert id="b4-warranted-item" role="denial" test="h:p[h:span[1][h:span[1][@class='rule'][.='Warranted on the evidence']]]//h:span[@class='datum'][contains(@data-origin, '/support/')]">Rule 11(b)(4) [b.4.warranted]: the 'Warranted on the evidence:' sentence names at least one item of evidence</sch:assert>
      <sch:assert id="b4-warranted-no-belief" role="denial" test="not(h:p[h:span[1]/h:span[1][@class='rule'][.='Reasonably based on belief or a lack of information']])">Rule 11(b)(4) [b.4.warranted]: a denial warranted on the evidence is not also based on belief or a lack of information</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_4']/h:section[h:h4='Specifically so identified']/h:section">
      <sch:assert id="b4-belief-sentence" role="denial" test="h:p[h:span[1][h:span[1][@class='rule'][.='Reasonably based on belief or a lack of information']][substring(., string-length(.))=':']]">Rule 11(b)(4) [b.4.belief]: the denial <sch:value-of select="@data-id"/> is under 'Specifically so identified' and has no sentence saying that it is reasonably based on belief or a lack of information</sch:assert>
      <sch:assert id="b4-belief-what" role="denial" test="h:p[h:span[1]/h:span[1][@class='rule'][.='Reasonably based on belief or a lack of information']]//h:span[@class='content'][contains(@data-origin, '/identification/what')]">Rule 11(b)(4) [b.4.belief]: the belief sentence says what is identified</sch:assert>
      <sch:assert id="b4-belief-no-warranted" role="denial" test="not(h:p[h:span[1]/h:span[1][@class='rule'][.='Warranted on the evidence']])">Rule 11(b)(4) [b.4.belief]: a denial specifically so identified has no 'Warranted on the evidence:' sentence</sch:assert>
    </sch:rule>
  </sch:pattern>
</sch:schema>
