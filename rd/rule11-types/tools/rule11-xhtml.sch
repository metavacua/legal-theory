<?xml version="1.0" encoding="UTF-8"?>
<!--
  Rule 11 of the Federal Rules of Civil Procedure: what a paper must be, and what its state is. ISO Schematron (ISO/IEC 19757-3), XPath 1.0.

  This is Oracle 2: the statement, by hand, of every assertion about the structure of a document that XPath 1.0 can state. The assertions are written from the TEXT
  OF THE RULE (sources/frcp11.txt) and from the format in spec/xhtml-format.md. They do not use the Java types, the composer or the renderer, so that a mistake in
  the code that built a document is not repeated here. Every message begins with the provision of Rule 11 that it is a violation of, and every assertion has a role,
  the code of the kind of finding. The rules are run on two XSLT engines that share no code (the JDK's, by tools/Schematron.java, and libxslt, through lxml, by
  tools/schematron_check.py), and a test requires them to agree.

  What XPath 1.0 cannot say, tools/structure_check.py says, in Python, and this file does not: it cannot compute the SHA-256 digest that a signature binds (this file
  checks the digest's form); it cannot read a file, so that every word of the rule that a document uses is a verbatim fragment of the rule and of the phrase of its
  provision is checked there, from sources/frcp11.txt and spec/rule11-outline.tsv, and not here; it has no regular expressions, so the forms of the origins (and who
  owns them) and of the numerals are checked there exactly and here more coarsely; and the Markdown beside a document is read only there. The item numbers and the
  captions of the headings are stated in both (there, the spans of each caption as well).

  The nearest ancestor or preceding sibling that has some property is written (axis::step[property])[last()], and not axis::step[property][1]: the two are the
  same in XPath 1.0 (a position on a reverse axis counts from the nearest), but the JDK's XSLT processor takes the farthest for the second form when another
  predicate comes before the position, which the comparison of the two engines found.

  Run it:  java tools/Schematron.java tools/rule11-xhtml.sch DOCUMENT.xhtml    or    python3 -I tools/schematron_check.py tools/rule11-xhtml.sch DOCUMENT.xhtml
-->
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt1" schemaVersion="ISO19757-3">
  <sch:title>Rule 11: the structure of a paper, and the state it is in</sch:title>
  <sch:ns prefix="h" uri="http://www.w3.org/1999/xhtml"/>


  <!-- ====================================================================================================================== the file -->
  <sch:pattern id="pattern-root">
    <sch:rule context="/*">
      <sch:assert id="env-root" role="envelope" test="self::h:html">Rule 11 [t.title]: the document is an XHTML html element</sch:assert>
    </sch:rule>
  </sch:pattern>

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
  <sch:pattern id="pattern-elements-markup">
    <!-- The context is an element, never comment() or processing-instruction(): the ISO skeleton does not make those the context of a rule, and an assertion there never fires -->
    <sch:rule context="h:article | h:article//*">
      <sch:assert id="markup-not-element" role="text-outside" test="not(comment() or processing-instruction())">Rule 11 [t.title]: markup that is not an element (a comment or an instruction) inside the <sch:value-of select="local-name()"/></sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-attributes">
    <!-- Each kind of element has the attributes of the format and no other (a section, a sentence and a heading are asserted below) -->
    <sch:rule context="h:article">
      <sch:assert id="el-article-attributes" role="elements" test="not(@*[not(name()='data-type' or name()='data-state' or name()='data-id')])">Rule 11 [t.title]: the article has data-type, data-state and data-id, and no other attribute</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:span[@data-level='clause']">
      <sch:assert id="el-clause-attributes" role="elements" test="count(@*)=1">Rule 11 [t.title]: a clause has a data-level and no other attribute</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:span[@class='rule']">
      <sch:assert id="el-rule-attributes" role="elements" test="not(@*[not(name()='class' or name()='data-words' or name()='data-provision')])">Rule 11 [t.title]: a span of the rule's words has class, data-words and data-provision, and no other attribute</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:span[@class='content']">
      <sch:assert id="el-content-attributes" role="elements" test="not(@*[not(name()='class' or name()='data-origin')])">Rule 11 [t.title]: a content span has class and data-origin, and no other attribute</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:span[@class='datum']">
      <sch:assert id="el-datum-attributes" role="elements" test="not(@*[not(name()='class' or name()='data-origin' or name()='data-link')])">Rule 11 [t.title]: a datum span has class, data-origin and data-link, and no other attribute</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:span[@class='numeral' or @class='punctuation']">
      <sch:assert id="el-numeral-attributes" role="elements" test="count(@*)=1">Rule 11 [t.title]: a numeral and a punctuation span have a class and no other attribute</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-elements-children">
    <!-- What each kind of element holds -->
    <sch:rule context="h:article | h:article//h:section">
      <sch:assert id="el-block-children" role="elements" test="not(*[not(self::h:section or self::h:p or self::h:h1 or self::h:h2 or self::h:h3 or self::h:h4 or self::h:h5)])">Rule 11 [t.title]: a section holds sections, sentences and a heading, and nothing else</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:p">
      <sch:assert id="el-p-children" role="elements" test="not(*[not(self::h:span[@data-level='clause'])])">Rule 11 [t.title]: a sentence holds clauses, and nothing else</sch:assert>
    </sch:rule>
    <sch:rule context="h:article//h:h1 | h:article//h:h2 | h:article//h:h3 | h:article//h:h4 | h:article//h:h5 | h:article//h:span[@data-level='clause']">
      <sch:assert id="el-span-children" role="elements" test="not(*[not(self::h:span[@class='rule' or @class='content' or @class='datum' or @class='numeral' or @class='punctuation'])])">Rule 11 [t.title]: a heading and a clause hold spans of the five classes, and nothing else</sch:assert>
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
    <!-- Every span of the rule's words names its words and its provision. That the words are a verbatim fragment of the rule, and of the phrase of the provision that
         the span names, and that the provision is one that the outline of the rule has, are checked by tools/structure_check.py, which reads the rule. -->
    <sch:rule context="h:span[@class='rule']">
      <sch:assert id="rule-words" role="rule-span" test="@data-words and string-length(@data-words) &gt; 0">Rule 11 [t.title]: a rule span names its words in data-words</sch:assert>
      <sch:assert id="rule-provision" role="rule-span" test="@data-provision and string-length(@data-provision) &gt; 0">Rule 11 [t.title]: a rule span names, in data-provision, the provision of the rule that it quotes</sch:assert>
      <sch:assert id="rule-padding" role="whitespace" test=". = normalize-space(.)">Rule 11 [t.title]: white space was added to the rule's words '<sch:value-of select="."/>'</sch:assert>
    </sch:rule>
  </sch:pattern>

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
      <sch:let name="ofPaper" value="$path='title' or $path='court' or $path='proponent' or $path='matter' or $path='date' or $path='purpose' or $path='inquiry' or $path='denials' or starts-with($path, 'affidavit/') or starts-with($path, 'signature/') or starts-with($path, 'signer[')"/>
      <sch:let name="ofParagraph" value="$path='text' or $path='heading' or $path='denies' or $path='source' or starts-with($path, 'warrant[') or starts-with($path, 'support/') or starts-with($path, 'derivation/') or starts-with($path, 'identification')"/>
      <sch:assert id="origin-present" role="origin" test="@data-origin and $owner != '' and $path != ''">Rule 11 [t.title]: a content or datum span has a data-origin, owner/path</sch:assert>
      <sch:assert id="content-text" role="elements" test="not(@class='content') or normalize-space(.) != ''">Rule 11 [t.title]: a content span has text</sch:assert>
      <sch:assert id="origin-form" role="origin" test="not(@data-origin) or $ofPaper or $ofParagraph">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' is not one of the forms in spec/xhtml-format.md</sch:assert>
      <sch:assert id="origin-owner-paper" role="origin" test="not($ofPaper) or $owner = ancestor::h:article/@data-id">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' belongs to the paper, and its owner is not the id of the document</sch:assert>
      <sch:assert id="origin-derivation" role="origin" test="not(starts-with($path, 'derivation/')) or (@class='content' and (ancestor::h:p)[last()]/@data-type='DerivationSentence')">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' is a derivation, which is the author's text and stands in a sentence of its own</sch:assert>
      <sch:assert id="origin-derivation-item" role="origin" test="not(starts-with($path, 'derivation/')) or (ancestor::h:section[@data-level='paragraph'])[last()]//h:span[@class='datum'][@data-origin = concat($owner, '/support/', substring-after($path, 'derivation/'))]">Rule 11 [t.title]: the derivation '<sch:value-of select="@data-origin"/>' is of an item of evidence that the paragraph does not cite as its support</sch:assert>
      <sch:assert id="origin-owner-paragraph" role="origin" test="$ofPaper or not($ofParagraph) or $owner = (ancestor::h:section[@data-level='paragraph'])[last()]/@data-id">Rule 11 [t.title]: the origin '<sch:value-of select="@data-origin"/>' belongs to a paragraph, and its owner is not the id of the paragraph it stands in</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-digest">
    <sch:rule context="h:span[@class='datum'][substring(@data-origin, string-length(@data-origin) - 15)='signature/digest']">
      <sch:assert id="digest-form" role="digest" test="starts-with(., 'sha256:') and string-length(.)=71 and translate(substring(., 8), '0123456789abcdef', '')=''">Rule 11(a) [a.s1.signed]: the digest that a signature binds is shown as sha256: and 64 hexadecimal digits (its value is recomputed by structure_check.py, which XPath 1.0 cannot)</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ====================================================================================================================== identifiers, levels, headings, item numbers -->
  <!-- ====================================================================================================================== the kinds of node, and what each holds -->
  <sch:pattern id="pattern-kinds">
    <sch:rule context="h:article//h:section">
      <sch:assert id="kind-level" role="order" test="((@data-type='Identity' or @data-type='LeadInSection' or @data-type='PurposeSection' or @data-type='LegalContentionsSection' or @data-type='FactualContentionsSection' or @data-type='DenialsSection') and @data-level='section') or ((@data-type='SignedPart' or @data-type='UnsignedPart' or @data-type='RepresentationsPart') and @data-level='part') or ((@data-type='SupportedSubsection' or @data-type='IdentifiedSubsection' or @data-type='WarrantedDenialsSubsection' or @data-type='BeliefDenialsSubsection') and @data-level='subsection') or ((@data-type='IdentityParagraph' or @data-type='UnsignedParagraph' or @data-type='SignerParagraph' or @data-type='SignedParagraph' or @data-type='VerificationParagraph' or @data-type='LeadInParagraph' or @data-type='InquiryAccountParagraph' or @data-type='PurposeParagraph' or @data-type='LegalContentionParagraph' or @data-type='SupportedParagraph' or @data-type='IdentifiedParagraph' or @data-type='NoDenialsParagraph' or @data-type='WarrantedDenialParagraph' or @data-type='BeliefDenialParagraph') and @data-level='paragraph')">Rule 11 [t.title]: a section is a node of a kind that the document has, at the level that the kind has</sch:assert>
      <sch:assert id="heading-first" role="heading" test="not(*[self::h:h1 or self::h:h2 or self::h:h3 or self::h:h4 or self::h:h5][preceding-sibling::*])">Rule 11 [t.title]: a heading is the first element of its node</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-unnumbered-paragraphs">
    <sch:rule context="h:section[@data-type='IdentityParagraph' or @data-type='UnsignedParagraph' or @data-type='SignerParagraph' or @data-type='SignedParagraph' or @data-type='VerificationParagraph' or @data-type='LeadInParagraph' or @data-type='InquiryAccountParagraph' or @data-type='PurposeParagraph' or @data-type='NoDenialsParagraph']">
      <sch:assert id="no-heading" role="heading" test="not(h:h1 or h:h2 or h:h3 or h:h4 or h:h5)">Rule 11 [t.title]: a paragraph that is not an item (the identity, the signature, the affidavit, the lead-in and the account of the inquiry, the purpose, the statement that there are no denials) has no heading</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-node-models">
    <!-- What each kind of node holds, in the order that the rule gives. The order of the parts of (a) and of (b) is also asserted where each is described below. -->
    <sch:rule context="h:section[@data-type='Identity']">
      <sch:assert id="model-identity" role="order" test="count(h:section)=1 and h:section[1]/@data-type='IdentityParagraph'">Rule 11(a) [a.s1.paper]: the identity holds one paragraph, which says what the paper is and to what court it is presented</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='LeadInSection']">
      <sch:assert id="model-lead-in" role="order" test="h:section[1]/@data-type='LeadInParagraph' and (count(h:section)=1 or (count(h:section)=2 and h:section[2]/@data-type='InquiryAccountParagraph'))">Rule 11(b) [b.lead.inquiry]: the lead-in of (b) holds the paragraph of the rule's own words, and then, if the signer gives one, the paragraph of the signer's account of the inquiry</sch:assert>
      <sch:assert id="lead-in-no-heading" role="heading" test="not(h:h1 or h:h2 or h:h3 or h:h4 or h:h5)">Rule 11(b) [b.lead.presenting]: the rule gives the lead-in of (b) no number and no caption, so the lead-in has no heading</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='LegalContentionsSection']">
      <sch:assert id="model-legal-contentions" role="order" test="not(h:section[not(@data-type='LegalContentionParagraph')])">Rule 11(b)(2) [b.2.contentions]: a paragraph of (b)(2) is a legal contention</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SupportedSubsection']">
      <sch:assert id="model-supported" role="order" test="count(h:section)&gt;=1 and not(h:section[not(@data-type='SupportedParagraph')])">Rule 11(b)(3) [b.3.support]: the factual contentions that have evidentiary support are one or more supported paragraphs</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='IdentifiedSubsection']">
      <sch:assert id="model-identified" role="order" test="count(h:section)&gt;=1 and not(h:section[not(@data-type='IdentifiedParagraph')])">Rule 11(b)(3) [b.3.identified]: the factual contentions that are specifically so identified are one or more identified paragraphs</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='WarrantedDenialsSubsection']">
      <sch:assert id="model-warranted-denials" role="order" test="count(h:section)&gt;=1 and not(h:section[not(@data-type='WarrantedDenialParagraph')])">Rule 11(b)(4) [b.4.warranted]: the denials that are warranted on the evidence are one or more warranted denials</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='BeliefDenialsSubsection']">
      <sch:assert id="model-belief-denials" role="order" test="count(h:section)&gt;=1 and not(h:section[not(@data-type='BeliefDenialParagraph')])">Rule 11(b)(4) [b.4.identified]: the denials that are specifically so identified are one or more denials on belief</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="pattern-sentence-models">
    <!-- The sentences that each kind of paragraph holds, in the order that the rule gives -->
    <sch:rule context="h:section[@data-type='IdentityParagraph']">
      <sch:assert id="sentences-of-IdentityParagraph" role="order" test="(count(h:p)=5 and h:p[1]/@data-type='CategorySentence' and h:p[2]/@data-type='CourtSentence' and h:p[3]/@data-type='ProponentSentence' and h:p[4]/@data-type='DateSentence' and h:p[5]/@data-type='MatterSentence') or (count(h:p)=4 and h:p[1]/@data-type='CategorySentence' and h:p[2]/@data-type='ProponentSentence' and h:p[3]/@data-type='DateSentence' and h:p[4]/@data-type='MatterSentence')">Rule 11(b) [b.lead.presenting]: the identity holds the sentences that say what the paper is, to what court it is presented if it names one, by whom, when, and in what matter</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='UnsignedParagraph']">
      <sch:assert id="sentences-of-UnsignedParagraph" role="order" test="count(h:p)=2 and h:p[1]/@data-type='UnsignedSentence' and h:p[2]/@data-type='EmptyContactSentence'">Rule 11(a) [a.s4.unsigned]: the paragraph of an unsigned paper holds the sentence that says so, and the empty slot for the signer's address, e-mail address and telephone number</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SignerParagraph']">
      <sch:assert id="sentences-of-SignerParagraph" role="order" test="count(h:p)=2 and h:p[1]/@data-type='SignerSentence' and h:p[2]/@data-type='ContactSentence'">Rule 11(a) [a.s1.signed]: a signer's paragraph holds the sentence that names the signer and the capacity, and the sentence that states the contact details</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SignedParagraph']">
      <sch:assert id="sentences-of-SignedParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='SignedSentence'">Rule 11(a) [a.s1.signed]: the paragraph that says the paper is signed holds that sentence only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='VerificationParagraph']">
      <sch:assert id="sentences-of-VerificationParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='VerificationSentence'">Rule 11(a) [a.s3]: the paragraph of verification holds the affidavit sentence only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='LeadInParagraph']">
      <sch:assert id="sentences-of-LeadInParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='LeadInSentence'">Rule 11(b) [b.lead.presenting]: the paragraph of the lead-in holds the lead-in sentence only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='InquiryAccountParagraph']">
      <sch:assert id="sentences-of-InquiryAccountParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='InquiryAccountSentence'">Rule 11(b) [b.lead.inquiry]: the paragraph of the signer's account of the inquiry holds that sentence only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='PurposeParagraph']">
      <sch:assert id="sentences-of-PurposeParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='StatementSentence'">Rule 11(b)(1) [b.1.purpose]: the paragraph of the purpose holds the statement of the purpose only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='NoDenialsParagraph']">
      <sch:assert id="sentences-of-NoDenialsParagraph" role="order" test="count(h:p)=1 and h:p[1]/@data-type='StatementSentence'">Rule 11(b)(4) [b.4.denials]: the paragraph that states that the paper has no denials holds that statement only</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='WarrantedDenialParagraph']">
      <sch:assert id="sentences-of-WarrantedDenialParagraph" role="order" test="count(h:p)&gt;=2 and h:p[1]/@data-type='StatementSentence' and h:p[2]/@data-type='WarrantedOnEvidenceSentence' and not(h:p[position()&gt;2][not(@data-type='DerivationSentence')])">Rule 11(b)(4) [b.4.warranted]: a denial warranted on the evidence holds the denial, the sentence that names the evidence, and then, for each item of evidence that has one, the means by which it yields what the denial rests on</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='BeliefDenialParagraph']">
      <sch:assert id="sentences-of-BeliefDenialParagraph" role="order" test="count(h:p)=2 and h:p[1]/@data-type='StatementSentence' and h:p[2]/@data-type='BeliefSentence'">Rule 11(b)(4) [b.4.belief]: a denial on belief holds the denial, and the sentence that says what is identified</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='LegalContentionParagraph']">
      <sch:assert id="sentences-of-LegalContentionParagraph" role="order" test="h:p[1]/@data-type='StatementSentence' and count(h:p)&gt;=2 and not(h:p[position()&gt;1][not(@data-type='ExistingLawSentence' or @data-type='ArgumentSentence' or @data-type='AnchorsSentence')]) and not(h:p[@data-type='AnchorsSentence'][not(preceding-sibling::h:p[1][@data-type='ArgumentSentence'])])">Rule 11(b)(2) [b.2.existing]: a legal contention holds the contention, then one or more warrants, each a sentence of existing law or a sentence of argument (which may be followed by a sentence of the existing law that it builds on)</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='SupportedParagraph']">
      <sch:assert id="sentences-of-SupportedParagraph" role="order" test="count(h:p)&gt;=2 and h:p[1]/@data-type='StatementSentence' and h:p[2]/@data-type='SupportSentence' and not(h:p[position()&gt;2][not(@data-type='DerivationSentence')])">Rule 11(b)(3) [b.3.support]: a factual contention that has evidentiary support holds the contention, the sentence that names the support, and then, for each item of evidence that has one, the means by which it yields what the contention states: the rule's two alternatives are exclusive, so it states no identification</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='IdentifiedParagraph']">
      <sch:assert id="sentences-of-IdentifiedParagraph" role="order" test="h:p[1]/@data-type='StatementSentence' and not(h:p[position()&gt;1][not(@data-type='SpecificSentence' or @data-type='LikelySentence' or @data-type='PlanSentence' or @data-type='IdentifiedAtSentence')]) and count(h:p[@data-type='SpecificSentence'])&lt;=1 and count(h:p[@data-type='LikelySentence'])&lt;=1 and count(h:p[@data-type='PlanSentence'])&lt;=1 and count(h:p[@data-type='IdentifiedAtSentence'])&lt;=1 and not(h:p[@data-type='SpecificSentence'][preceding-sibling::h:p[@data-type='LikelySentence' or @data-type='PlanSentence' or @data-type='IdentifiedAtSentence']]) and not(h:p[@data-type='LikelySentence'][preceding-sibling::h:p[@data-type='PlanSentence' or @data-type='IdentifiedAtSentence']]) and not(h:p[@data-type='PlanSentence'][preceding-sibling::h:p[@data-type='IdentifiedAtSentence']])">Rule 11(b)(3) [b.3.identified]: a factual contention that is specifically so identified holds the contention, which is what identifies it, and then, in this order and each once at most, what else is identified, why support is likely, the further investigation or discovery, and where the identification is made</sch:assert>
    </sch:rule>
  </sch:pattern>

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
    <sch:rule context="h:section[@data-level='section'][not(@data-id='identity') and not(@data-id='b_lead')]">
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
      <sch:assert id="caption-b1" role="heading" test="string(h:h3)='(b)(1) Not being presented for any improper purpose'">Rule 11(b)(1) [b.1.purpose]: the heading of paragraph (1) is the rule's own words, '(b)(1) Not being presented for any improper purpose'</sch:assert>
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
      <sch:assert id="a-category" role="order" test="h:p[1]='The paper: pleading.' or h:p[1]='The paper: written motion.' or h:p[1]='The paper: other paper.'">Rule 11(a) [a.s1.paper]: the paper is a pleading, a written motion, or another paper, and its first sentence says which, in the rule's words, after the label 'The paper:'</sch:assert>
      <sch:assert id="a-category-words" role="order" test="h:p[1]/h:span[1][h:span[1][@class='rule'][.='The paper']][substring(., string-length(.))=':'] and count(h:p[1]//h:span[@class='rule'])=2 and not(h:p[1]//h:span[@class='content' or @class='datum' or @class='numeral'])">Rule 11(a) [a.s1.paper]: the category sentence is the label 'The paper:' and the category, both in the rule's words</sch:assert>
      <sch:assert id="a-court" role="order" test="not(h:p[@data-type='CourtSentence']) or (h:p[2]/h:span[1][h:span[1][@class='rule'][.='The court']][substring(., string-length(.))=':'] and h:p[2]//h:span[@class='datum'])">Rule 11(b) [b.lead.presenting]: if the paper names a court, its second sentence is labelled 'The court' and says which</sch:assert>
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
      <sch:assert id="a-signer-name" role="signed" test="count(.//h:span[@class='datum'][contains(@data-origin, '/name')])=1">Rule 11(a) [a.s1.signed]: a signer paragraph names its signer once</sch:assert>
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
      <sch:assert id="a-signed-order" role="order" test="count(h:section[@data-type='VerificationParagraph'])&lt;=1 and not(h:section[@data-type='SignerParagraph']/preceding-sibling::h:section[@data-type='SignedParagraph' or @data-type='VerificationParagraph']) and not(h:section[@data-type='SignedParagraph']/preceding-sibling::h:section[@data-type='VerificationParagraph']) and count(h:section)=count(h:section[@data-type='SignerParagraph' or @data-type='SignedParagraph' or @data-type='VerificationParagraph'])">Rule 11(a) [a.s1.signed]: subdivision (a) of a signed paper has its signer paragraphs, then the paragraph that says it is signed, then the affidavit, if any</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='UnsignedPart']">
      <sch:assert id="a-unsigned-order" role="order" test="h:section[1]/@data-type='UnsignedParagraph' and count(h:section[@data-type='VerificationParagraph'])&lt;=1 and count(h:section)=count(h:section[@data-type='UnsignedParagraph' or @data-type='VerificationParagraph']) and count(h:section[@data-type='UnsignedParagraph'])=1">Rule 11(a) [a.s4.unsigned]: subdivision (a) of an unsigned paper has the paragraph that says it is unsigned, then the affidavit, if any</sch:assert>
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
    <!-- Rule 11(b): the lead-in, then paragraphs (1) to (4), in order -->
    <sch:rule context="h:section[@data-id='b']">
      <sch:assert id="b-order" role="order" test="count(h:section)=5 and h:section[1]/@data-id='b_lead' and h:section[2]/@data-id='b_1' and h:section[3]/@data-id='b_2' and h:section[4]/@data-id='b_3' and h:section[5]/@data-id='b_4' and h:section[1]/@data-type='LeadInSection' and h:section[2]/@data-type='PurposeSection' and h:section[3]/@data-type='LegalContentionsSection' and h:section[4]/@data-type='FactualContentionsSection' and h:section[5]/@data-type='DenialsSection'">Rule 11(b) [b.caption]: subdivision (b) has its lead-in, and then paragraphs (1) to (4), in that order</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_3']">
      <sch:assert id="b3-order" role="order" test="count(h:section[@data-type='SupportedSubsection'])&lt;=1 and count(h:section[@data-type='IdentifiedSubsection'])&lt;=1 and not(h:section[@data-type='SupportedSubsection']/preceding-sibling::h:section[@data-type='IdentifiedSubsection']) and count(h:section)=count(h:section[@data-type='SupportedSubsection' or @data-type='IdentifiedSubsection'])">Rule 11(b)(3) [b.3.identified]: the factual contentions are under 'Evidentiary support' and then under 'Specifically so identified'</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-id='b_4']">
      <sch:assert id="b4-order" role="order" test="count(h:section[@data-type='WarrantedDenialsSubsection'])&lt;=1 and count(h:section[@data-type='BeliefDenialsSubsection'])&lt;=1 and not(h:section[@data-type='WarrantedDenialsSubsection']/preceding-sibling::h:section[@data-type='BeliefDenialsSubsection']) and (count(h:section)=0 or (count(h:section)=1 and h:section[@data-type='NoDenialsParagraph']) or count(h:section)=count(h:section[@data-type='WarrantedDenialsSubsection' or @data-type='BeliefDenialsSubsection']))">Rule 11(b)(4) [b.4.denials]: the denials are under 'Warranted on the evidence' and then under 'Specifically so identified', or the paper states that it has none</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b-lead-in">
    <!-- Rule 11(b), the lead-in: the sentence is the rule's own words, the five phrases that the outline gives it, in the rule's order, with punctuation between them and nothing else.
         That the words are the rule's (and the sentence is the whole of what the rule says before paragraph (1)) is checked by tools/structure_check.py, which reads the rule. -->
    <sch:rule context="h:section[@data-type='LeadInParagraph']/h:p[@data-type='LeadInSentence']">
      <sch:assert id="lead-in-phrases" role="lead-in" test="count(.//h:span[@class='rule'])=5 and (.//h:span[@class='rule'])[1]/@data-provision='b.lead.presenting' and (.//h:span[@class='rule'])[2]/@data-provision='b.lead.acts' and (.//h:span[@class='rule'])[3]/@data-provision='b.lead.certifier' and (.//h:span[@class='rule'])[4]/@data-provision='b.lead.standard' and (.//h:span[@class='rule'])[5]/@data-provision='b.lead.inquiry'">Rule 11(b) [b.lead.presenting]: the lead-in says, in the rule's order, that the paper is presented to the court by one of four acts (b.lead.presenting, b.lead.acts), that the signer certifies (b.lead.certifier), to the best of the person's knowledge, information, and belief (b.lead.standard), after an inquiry reasonable under the circumstances (b.lead.inquiry)</sch:assert>
      <sch:assert id="lead-in-only-the-rule" role="lead-in" test="not(.//h:span[@class='content' or @class='datum' or @class='numeral'])">Rule 11(b) [b.lead.presenting]: the lead-in is the rule's words and punctuation only: no text of the author, no datum and no numeral</sch:assert>
    </sch:rule>
    <sch:rule context="h:section[@data-type='InquiryAccountParagraph']">
      <sch:assert id="inquiry-account" role="inquiry" test="count(h:p)=1 and h:p//h:span[@class='content'][contains(@data-origin, '/inquiry')] and not(h:p//h:span[@class='rule' or @class='datum'])">Rule 11(b) [b.lead.inquiry]: the signer's account of the inquiry is the signer's own text, and nothing else</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-b1-purpose">
    <sch:rule context="h:section[@data-id='b_1']">
      <sch:assert id="b1-purpose" role="purpose" test="count(h:section)=1 and h:section/@data-type='PurposeParagraph' and count(h:section/h:p)=1 and h:section/h:p//h:span[@class='content'][contains(@data-origin, '/purpose')]">Rule 11(b)(1) [b.1.purpose]: the paper's purpose is stated once, in the signer's own words</sch:assert>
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

  <sch:pattern id="pattern-b3-place-of-identification">
    <!-- Rule 11(b)(3): the place where an identification is made is a datum and a full stop, and is not labelled: a label would say that the place is what is identified -->
    <sch:rule context="h:p[@data-type='IdentifiedAtSentence']">
      <sch:assert id="identified-at-sentence" role="identified" test="count(h:span)=1 and h:span[1]/h:span[1][@class='datum'] and count(h:span[1]/h:span)=2 and not(.//h:span[@class='rule' or @class='content' or @class='numeral']) and substring(., string-length(.))='.'">Rule 11(b)(3) [b.3.identified]: the place where an identification is made is the datum that names it and a full stop, and has no label</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-evidence-digests">
    <!-- Rule 11(b)(3), (b)(4): an item of evidence that has a digest shows the whole of it, 64 hexadecimal digits: eight digits do not identify a file -->
    <sch:rule context="h:span[@class='datum'][contains(@data-origin, '/support/')][contains(., 'SHA-256 ')]">
      <sch:assert id="evidence-digest-whole" role="evidence" test="string-length(substring(substring-after(., 'SHA-256 '), 1, 64))=64 and translate(substring(substring-after(., 'SHA-256 '), 1, 64), '0123456789abcdef', '')=''">Rule 11(b)(3) [b.3.support]: an item of evidence shows the SHA-256 of its file whole, 64 hexadecimal digits after 'SHA-256 ', and never a part of it</sch:assert>
    </sch:rule>
  </sch:pattern>

  <sch:pattern id="pattern-derivations">
    <!-- Rule 11(b)(3), (b)(4): the means by which an item of evidence yields what is stated (a query) is the author's own text, kept as written: one content span, no label and no punctuation -->
    <sch:rule context="h:p[@data-type='DerivationSentence']">
      <sch:assert id="derivation-sentence" role="derivation" test="count(h:span)=1 and count(h:span/h:span)=1 and h:span/h:span[@class='content'] and starts-with(substring-after(h:span/h:span/@data-origin, '/'), 'derivation/')">Rule 11(b)(3) [b.3.support]: the means of derivation of an item of evidence is the author's own text, in one content span whose origin is a derivation, and it has no label and no punctuation of its own</sch:assert>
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
