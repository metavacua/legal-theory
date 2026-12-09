<?xml version="1.0" encoding="UTF-8"?>
<!--
  What the Akoma Ntoso schema (akomantoso30.xsd) cannot state about a document that AknRenderer writes from the document of a paper under Federal Rule of
  Civil Procedure 11. The XSD describes any Akoma Ntoso document: it allows a paragraph with no content, a contention with no warrant, and a signature part that
  says nothing. These rules say what a document of Rule 11 must hold, and what its state (unsigned or signed) must show. They decide structure, and nothing
  about whether what a paper says is true, warranted or well argued.

  Every assert has an id, so that a test, or a reader of a report, can say which rule a document broke. The rules are written in XPath 1.0 and use no feature of
  Schematron beyond rule, assert and let, so that other engines can run them (lxml's ISO Schematron runs them in the tests and in run.sh; libxml2's own Schematron cannot compile them: it has no let, and it takes no predicate or axis in a context).

  How the renderer marks the paragraphs whose id the type does not fix (see AknRenderer):
    legal-contention (with refersTo)  factual-contention  likely-evidentiary-support  warranted-denial  belief-denial  signer
  The other paragraphs are known by their fixed id, which is their GUID (the application's own identifier of the node, which the other formats and the database know
  it by; the eId is made from the place of the element by the Naming Convention, and the rules read it for its syntax and its numbers, and not for what it names):
  a_unsigned, a_signed, a_verification, b_1_1, b_4_none.

  Where the parts are: subdivision (b) is the part of the main body, and subdivision (a), Signature, is the block container of the conclusions, where the vocabulary
  has "closing formulas, date and signature". The state of the paper is the docStatus in it, and a signer is a signature.
-->
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt" schemaVersion="ISO19757-3">
  <sch:title>Akoma Ntoso document of a paper under Rule 11</sch:title>
  <sch:ns prefix="a" uri="http://docs.oasis-open.org/legaldocml/ns/akn/3.0"/>

  <!-- ========================================================================================== identifiers -->
  <sch:pattern id="identifiers">
    <!-- The XSD has a uniqueness constraint on eId and on GUID under doc; they are restated here so that this file alone says what a document of Rule 11 is. -->
    <sch:rule context="a:*[@eId]">
      <sch:assert id="eid-unique" test="not(@eId = preceding::a:*/@eId) and not(@eId = ancestor::a:*/@eId)">The eId <sch:value-of select="@eId"/> is the eId of another element: every eId is unique.</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="guids">
    <sch:rule context="a:*[@GUID]">
      <sch:assert id="guid-unique" test="not(@GUID = preceding::a:*/@GUID) and not(@GUID = ancestor::a:*/@GUID)">The GUID <sch:value-of select="@GUID"/> is the GUID of another element: every GUID is unique.</sch:assert>
    </sch:rule>
  </sch:pattern>
  <!-- A rule of a pattern is applied to the elements that no rule before it in the pattern matched, so each of these is a pattern of its own: an element that has an eId and a GUID is read by all of them. -->
  <sch:pattern id="eid-syntax">
    <!-- The syntax of an eId (Naming Convention 5.4): [prefix "__"] element_ref ["_" number]. The prefix is the eId of the element that gives the context, which here
         is the nearest ancestor that is a part, a section, a subsection, a paragraph or a block container (the eId of the document's own elements, in the metadata, are
         the labels of references and are not built so); element_ref is the element's name, short for section, subsection and paragraph (5.4.2); and the number is there
         unless the element is the only one of its name in its context, as a heading and a content are (5.4.3): the number is the last label of the num that the element
         has, or its count among the elements of its name that have none. -->
    <sch:rule context="a:*[@eId][not(ancestor::a:meta)]">
      <sch:let name="context" value="(ancestor::a:*[self::a:part or self::a:section or self::a:subsection or self::a:paragraph or self::a:blockContainer][@eId])[last()]/@eId"/>
      <sch:let name="prefix" value="concat($context, substring('__', 1, 2 * number(string-length($context) &gt; 0)))"/>
      <sch:let name="local" value="substring(@eId, string-length($prefix) + 1)"/>
      <sch:let name="reference" value="substring-before(concat($local, '_'), '_')"/>
      <sch:let name="ordinal" value="substring-after($local, '_')"/>
      <sch:let name="labels" value="concat(' ', normalize-space(translate(a:num[1], '().', '   ')), ' ')"/>
      <sch:assert id="eid-prefix-is-the-context" test="starts-with(@eId, $prefix) and not(contains($local, '__'))">The eId <sch:value-of select="@eId"/> does not begin with the eId of its context and two underscores (<sch:value-of select="$prefix"/>) and then name the element alone (Naming Convention 5.4.1).</sch:assert>
      <sch:assert id="eid-element-reference" test="($reference = 'sec' and self::a:section) or ($reference = 'subsec' and self::a:subsection) or ($reference = 'para' and self::a:paragraph) or ($reference = local-name() and not(self::a:section or self::a:subsection or self::a:paragraph))">The eId <sch:value-of select="@eId"/> does not name the element: the name of a <sch:value-of select="local-name()"/> is its own (a section is sec, a subsection subsec, a paragraph para) (Naming Convention 5.4.2).</sch:assert>
      <sch:assert id="eid-number" test="((self::a:heading or self::a:content) = ($ordinal = '')) and not(contains($ordinal, '_'))">The eId <sch:value-of select="@eId"/> has a number if and only if the element is not the only one of its name in its context, and the number is one (Naming Convention 5.4.3).</sch:assert>
      <!-- An explicitly numbered element has the number that its num gives: the last label of the numeral, without its punctuation ((b)(2) in part b is 2; 7. is 7). -->
      <sch:assert id="eid-number-is-the-numeral" test="not(a:num) or $ordinal = '' or substring($labels, string-length($labels) - string-length($ordinal) - 1) = concat(' ', $ordinal, ' ')">The eId <sch:value-of select="@eId"/> does not have the number that the num of the element gives, which is its last label: <sch:value-of select="a:num[1]"/> (Naming Convention 5.4.3).</sch:assert>
      <!-- An implicitly numbered element (no num) is counted, in Arabic numbers. -->
      <sch:assert id="eid-number-counts" test="a:num or $ordinal = '' or ($ordinal = string(number($ordinal)) and number($ordinal) &gt;= 1)">The eId <sch:value-of select="@eId"/> is of an element that has no num, whose number is its count among the elements of its name in its context, an Arabic number from 1 (Naming Convention 5.4.3).</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== the identification (OASIS Akoma Ntoso Naming Convention 1.0, 4.5 to 4.8) -->
  <sch:pattern id="identification">
    <!-- Every IRI of the identification is a function of the other elements of the document that the convention says it MUST correspond to: the country (FRBRcountry), the
         type of the document (the element below akomaNtoso), its subtype (the name of the doc), the emanating actor (FRBRauthor), the date (FRBRdate) and the number
         (FRBRnumber) of the Work; the language (FRBRlanguage) and the version date (FRBRdate) of the Expression; the format (FRBRformat) of the Manifestation. Each
         stated IRI is compared with the one derived here, so that a defect in one of them is reported by one assert. -->
    <sch:rule context="a:akomaNtoso/a:doc/a:meta/a:identification">
      <sch:let name="work" value="concat('/akn/', a:FRBRWork/a:FRBRcountry/@value, '/', local-name(/a:akomaNtoso/*[1]), '/', ../../@name, '/', substring-after(a:FRBRWork/a:FRBRauthor[1]/@href, '#'), '/', a:FRBRWork/a:FRBRdate/@date, '/', a:FRBRWork/a:FRBRnumber/@value)"/>
      <sch:let name="expression" value="concat($work, '/', a:FRBRExpression/a:FRBRlanguage/@language, '@', a:FRBRExpression/a:FRBRdate/@date)"/>
      <sch:let name="proponent" value="//a:preface//a:docProponent/@refersTo"/>
      <sch:assert id="work-iri" test="a:FRBRWork/a:FRBRuri/@value = $work">The IRI of the Work is <sch:value-of select="a:FRBRWork/a:FRBRuri/@value"/>, and the Naming Convention (4.5) derives <sch:value-of select="$work"/> from the country, the type, the subtype, the author, the date and the number.</sch:assert>
      <sch:assert id="work-this-is-main" test="a:FRBRWork/a:FRBRthis/@value = concat($work, '/!main')">The component of the Work is not the Work's IRI and '/!main' (4.8.1).</sch:assert>
      <sch:assert id="expression-iri" test="a:FRBRExpression/a:FRBRuri/@value = $expression">The IRI of the Expression is not the IRI of the Work, the language, '@' and the date of the version (4.6.1).</sch:assert>
      <sch:assert id="expression-this-is-main" test="a:FRBRExpression/a:FRBRthis/@value = concat($expression, '/!main')">The component of the Expression is not the Expression's IRI and '/!main' (4.8.1).</sch:assert>
      <sch:assert id="manifestation-iri" test="a:FRBRManifestation/a:FRBRuri/@value = concat($expression, '.akn')">The IRI of the Manifestation is not the IRI of the Expression and '.akn' (4.7).</sch:assert>
      <sch:assert id="manifestation-this-is-its-format" test="a:FRBRManifestation/a:FRBRthis/@value = concat($expression, '/!main.', a:FRBRManifestation/a:FRBRformat/@value)">The component of the Manifestation is not the Expression's IRI, '/!main.' and the format that FRBRformat names (4.8.1).</sch:assert>
      <sch:assert id="work-date-is-the-papers" test="a:FRBRWork/a:FRBRdate/@date = //a:preface//a:docDate/@date">The Work is dated as the paper is (the docDate of the preface).</sch:assert>
      <sch:assert id="manifestation-date-is-the-expressions" test="a:FRBRManifestation/a:FRBRdate/@date = a:FRBRExpression/a:FRBRdate/@date">The Manifestation is dated as the Expression is.</sch:assert>
      <sch:assert id="identification-author-is-the-proponent" test="$proponent != '' and @source = $proponent and count(*/a:FRBRauthor) = 3 and not(*/a:FRBRauthor/@href != $proponent)">The author of each level, and the source of the identification, is the proponent of the paper (the refersTo of the docProponent of the preface).</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== the document and the preface -->
  <sch:pattern id="document">
    <sch:rule context="a:akomaNtoso/a:doc">
      <sch:assert id="doc-has-conclusions" test="a:conclusions">A document of Rule 11 has conclusions, where the vocabulary has the signature: subdivision (a), Signature.</sch:assert>
    </sch:rule>
    <sch:rule context="a:akomaNtoso/a:doc/a:mainBody">
      <sch:assert id="main-body-parts" test="count(a:part) = 1 and a:part[1]/@GUID = 'b' and count(*) = 1">The main body of a document of Rule 11 is subdivision (b), Representations to the Court: the part b, and nothing else (subdivision (a), Signature, is in the conclusions).</sch:assert>
    </sch:rule>
    <sch:rule context="a:akomaNtoso/a:doc/a:conclusions">
      <sch:assert id="conclusions-signature" test="count(a:blockContainer) = 1 and a:blockContainer[1]/@GUID = 'a' and count(*) = 1">The conclusions of a document of Rule 11 are subdivision (a), Signature, and nothing else.</sch:assert>
    </sch:rule>
    <sch:rule context="a:akomaNtoso/a:doc/a:preface">
      <sch:assert id="preface-identity" test="a:p[1]/a:docTitle and count(a:p//a:docType) = 1 and count(a:p//a:courtType) &lt;= 1 and count(a:p//a:docProponent) = 1 and count(a:p//a:docDate) = 1">The preface identifies the paper: the title, then its category, the court, who presents it and when, each in the element that the vocabulary has for it.</sch:assert>
    </sch:rule>
    <!-- The element holds the datum and nothing else: the sentence's full stop is text of the p (here the two data that are never written with a stop of their own). -->
    <sch:rule context="a:preface//a:*[self::a:docType or self::a:docDate]">
      <sch:assert id="preface-datum-without-stop" test="substring(., string-length(.)) != '.'">The <sch:value-of select="local-name()"/> holds the datum and not the full stop that ends its sentence.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (a) Signature, in the conclusions -->
  <sch:pattern id="signature">
    <!-- The state of the paper is said in the markup: one docStatus, Unsigned or Signed. A signed paper has a paragraph for each signer, each with one signature (the
         signer and the capacity in which the signer signs); an unsigned paper has neither a signer nor a signature. -->
    <sch:rule context="a:conclusions/a:blockContainer[@GUID = 'a']">
      <sch:assert id="signature-states-state" test="count(.//a:docStatus) = 1 and (normalize-space(.//a:docStatus) = 'Unsigned' or normalize-space(.//a:docStatus) = 'Signed')">Subdivision (a) says once, in a docStatus, whether the paper is unsigned ('Unsigned') or signed ('Signed').</sch:assert>
      <sch:assert id="signed-has-signer" test="normalize-space(.//a:docStatus) != 'Signed' or a:blockContainer[@class = 'signer']">A signed paper has a paragraph for at least one signer ("must be signed by at least one attorney of record ... or by a party personally").</sch:assert>
      <sch:assert id="unsigned-has-no-signer" test="normalize-space(.//a:docStatus) != 'Unsigned' or not(a:blockContainer[@class = 'signer'])">An unsigned paper has no signer paragraph.</sch:assert>
      <sch:assert id="unsigned-has-no-signature" test="normalize-space(.//a:docStatus) != 'Unsigned' or not(.//a:signature)">An unsigned paper has no signature.</sch:assert>
      <sch:assert id="signed-has-a-date" test="normalize-space(.//a:docStatus) != 'Signed' or count(.//a:date) = 1">A signed paper says once, in a date, when it was signed.</sch:assert>
      <sch:assert id="unsigned-has-no-date" test="normalize-space(.//a:docStatus) != 'Unsigned' or not(.//a:date)">An unsigned paper has no date of a signature.</sch:assert>
    </sch:rule>
    <sch:rule context="a:*[@class = 'signer']">
      <sch:assert id="signer-in-signature" test="self::a:blockContainer and parent::a:blockContainer/@GUID = 'a'">A signer paragraph is a paragraph of subdivision (a).</sch:assert>
      <sch:assert id="signer-signs" test="count(a:p/a:signature) = 1">A signer's paragraph has one signature: the signer, and the capacity in which the signer signs.</sch:assert>
      <sch:assert id="signer-states-contact" test="a:p[starts-with(normalize-space(.), 'Address, e-mail address, and telephone number:')]">A signer's paragraph states the signer's address, e-mail address and telephone number (Rule 11(a)).</sch:assert>
    </sch:rule>
    <sch:rule context="a:signature">
      <sch:assert id="signature-is-of-a-signer" test="parent::a:p/parent::a:blockContainer/@class = 'signer'">A signature is the signer's, in a signer's paragraph.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b) Representations to the Court -->
  <sch:pattern id="representations">
    <sch:rule context="a:part[@GUID = 'b']">
      <sch:assert id="representations-sections" test="count(a:section) = 5 and a:section[1]/@GUID = 'b_lead' and a:section[2]/@GUID = 'b_1' and a:section[3]/@GUID = 'b_2' and a:section[4]/@GUID = 'b_3' and a:section[5]/@GUID = 'b_4' and count(*[not(self::a:num or self::a:heading or self::a:section)]) = 0">Subdivision (b) has its lead-in, and then its four paragraphs, (1) to (4), in the rule's order.</sch:assert>
    </sch:rule>
    <sch:rule context="a:section[@GUID = 'b_2']/a:paragraph">
      <sch:assert id="legal-section-holds-legal-contentions" test="@class = 'legal-contention'">A paragraph of (b)(2) is a legal contention.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@GUID = 'b_3_supported']/a:paragraph">
      <sch:assert id="supported-subsection-holds-factual-contentions" test="@class = 'factual-contention'">A paragraph of the factual contentions that have evidentiary support is a factual contention.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@GUID = 'b_3_identified']/a:paragraph">
      <sch:assert id="identified-subsection-holds-anticipated-contentions" test="@class = 'likely-evidentiary-support'">A paragraph of the factual contentions that are specifically so identified is a contention that will likely have evidentiary support.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@GUID = 'b_4_warranted']/a:paragraph">
      <sch:assert id="warranted-subsection-holds-warranted-denials" test="@class = 'warranted-denial'">A paragraph of the denials that are warranted on the evidence is a warranted denial.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@GUID = 'b_4_identified']/a:paragraph">
      <sch:assert id="identified-denials-subsection-holds-belief-denials" test="@class = 'belief-denial'">A paragraph of the denials that are specifically so identified is a denial reasonably based on belief or a lack of information.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(2) legal contentions -->
  <sch:pattern id="legal-contentions">
    <sch:rule context="a:paragraph[@class = 'legal-contention']">
      <sch:assert id="legal-contention-warranted-by" test="a:content/a:p[starts-with(normalize-space(.), 'Warranted by')]">A legal contention is warranted: its content has a sentence that starts with 'Warranted by' ("are warranted by existing law or by a nonfrivolous argument ...").</sch:assert>
      <sch:assert id="legal-contention-refers-to-warrant" test="@refersTo = '#existing-law' or @refersTo = '#extension-of-law' or @refersTo = '#new-law'">A legal contention says what kind of warrant it relies on: #existing-law, #extension-of-law or #new-law.</sch:assert>
      <sch:assert id="legal-contention-in-legal-section" test="parent::a:section/@GUID = 'b_2'">A legal contention is in (b)(2).</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(3) factual contentions -->
  <sch:pattern id="factual-contentions">
    <sch:rule context="a:paragraph[@class = 'factual-contention']">
      <sch:assert id="factual-contention-ref" test="a:content//a:ref">A factual contention that has evidentiary support has a ref to its evidence.</sch:assert>
      <sch:assert id="factual-contention-support" test="a:content/a:p[starts-with(normalize-space(.), 'Evidentiary support')]">A factual contention that has evidentiary support states it: its content has a sentence that starts with 'Evidentiary support'.</sch:assert>
      <sch:assert id="factual-contention-in-supported-subsection" test="parent::a:subsection/@GUID = 'b_3_supported'">A factual contention that has evidentiary support is in the subsection of (b)(3) for those.</sch:assert>
    </sch:rule>
    <sch:rule context="a:paragraph[@class = 'likely-evidentiary-support']">
      <sch:assert id="anticipated-contention-in-identified-subsection" test="parent::a:subsection/@GUID = 'b_3_identified'">A factual contention that will likely have evidentiary support is in the subsection of (b)(3) for those.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(4) denials -->
  <sch:pattern id="denials">
    <sch:rule context="a:paragraph[@class = 'warranted-denial']">
      <sch:assert id="warranted-denial-ref" test="a:content//a:ref">A denial that is warranted on the evidence has a ref to the evidence.</sch:assert>
      <sch:assert id="warranted-denial-in-warranted-subsection" test="parent::a:subsection/@GUID = 'b_4_warranted'">A denial that is warranted on the evidence is in the subsection of (b)(4) for those.</sch:assert>
    </sch:rule>
    <sch:rule context="a:paragraph[@class = 'belief-denial']">
      <sch:assert id="belief-denial-in-identified-subsection" test="parent::a:subsection/@GUID = 'b_4_identified'">A denial reasonably based on belief or a lack of information is in the subsection of (b)(4) for those.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== references to the metadata, and links -->
  <sch:pattern id="references">
    <sch:rule context="a:*[@refersTo]">
      <sch:let name="target" value="substring-after(@refersTo, '#')"/>
      <sch:assert id="refers-to-resolves" test="starts-with(@refersTo, '#') and //a:meta//a:*[@eId = $target]">The refersTo <sch:value-of select="@refersTo"/> does not refer to an element of the metadata.</sch:assert>
    </sch:rule>
  </sch:pattern>
  <sch:pattern id="links">
    <sch:rule context="a:ref">
      <sch:assert id="ref-has-target" test="normalize-space(@href) != ''">A ref has a target.</sch:assert>
      <sch:assert id="ref-has-text" test="normalize-space(.) != ''">A ref says what it refers to.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== what the XSD allows empty, and white space -->
  <sch:pattern id="content">
    <sch:rule context="a:mainBody//a:paragraph">
      <sch:assert id="paragraph-has-sentences" test="a:content/a:p">A paragraph states at least one sentence (the XSD allows a paragraph with an empty content).</sch:assert>
    </sch:rule>
    <sch:rule context="a:conclusions//a:blockContainer[parent::a:blockContainer]">
      <sch:assert id="signature-paragraph-has-sentences" test="a:p">A paragraph of the signature states at least one sentence (the XSD allows a block container with nothing but a number).</sch:assert>
    </sch:rule>
    <!-- One element test rather than a union of paths in the context: engines differ in what they make of a union there. -->
    <sch:rule context="a:*[(self::a:p or self::a:heading or self::a:num) and not(ancestor::a:meta)]">
      <sch:assert id="text-not-empty" test="normalize-space(.) != ''">A sentence, a heading and a number are not empty.</sch:assert>
      <sch:assert id="text-not-padded" test="normalize-space(substring(., 1, 1)) != '' and normalize-space(substring(., string-length(.), 1)) != ''">No white space is added at the start or at the end of a sentence, a heading or a number.</sch:assert>
    </sch:rule>
  </sch:pattern>
</sch:schema>
