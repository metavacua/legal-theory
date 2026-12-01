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
  The other paragraphs are known by their fixed eId: a_unsigned, a_signed, a_verification, b_1_1, b_4_none.
-->
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt" schemaVersion="ISO19757-3">
  <sch:title>Akoma Ntoso document of a paper under Rule 11</sch:title>
  <sch:ns prefix="a" uri="http://docs.oasis-open.org/legaldocml/ns/akn/3.0"/>

  <!-- ========================================================================================== identifiers -->
  <sch:pattern id="identifiers">
    <!-- The XSD has a uniqueness constraint on eId under doc; it is restated here so that this file alone says what a document of Rule 11 is. -->
    <sch:rule context="a:*[@eId]">
      <sch:assert id="eid-unique" test="not(@eId = preceding::a:*/@eId) and not(@eId = ancestor::a:*/@eId)">The eId <sch:value-of select="@eId"/> is the eId of another element: every eId is unique.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== the document and the preface -->
  <sch:pattern id="document">
    <sch:rule context="a:akomaNtoso/a:doc/a:mainBody">
      <sch:assert id="main-body-parts" test="count(a:part) = 2 and a:part[1]/@eId = 'a' and a:part[2]/@eId = 'b' and count(*) = 2">The main body of a document of Rule 11 is subdivision (a), Signature, then subdivision (b), Representations to the Court: the parts a and b, in that order, and nothing else.</sch:assert>
    </sch:rule>
    <sch:rule context="a:akomaNtoso/a:doc/a:preface">
      <sch:assert id="preface-identity" test="a:p[1]/a:docTitle and count(a:p//a:docProponent) = 1 and count(a:p//a:docDate) = 1">The preface identifies the paper: the title, then who presents it and when.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (a) Signature -->
  <sch:pattern id="signature">
    <sch:rule context="a:part[@eId = 'a']">
      <sch:assert id="signature-states-state" test="a:paragraph/a:content/a:p[normalize-space(.) = 'Unsigned.'] or a:paragraph/a:content/a:p[starts-with(normalize-space(.), 'Signed:')]">Subdivision (a) says that the paper is unsigned ('Unsigned.') or that it is signed ('Signed:').</sch:assert>
      <sch:assert id="signature-not-both" test="not(a:paragraph/a:content/a:p[normalize-space(.) = 'Unsigned.'] and a:paragraph/a:content/a:p[starts-with(normalize-space(.), 'Signed:')])">Subdivision (a) says that the paper is unsigned and that it is signed.</sch:assert>
      <sch:assert id="signed-has-signer" test="not(a:paragraph/a:content/a:p[starts-with(normalize-space(.), 'Signed:')]) or a:paragraph[@class = 'signer']">A signed paper has a paragraph for at least one signer ("must be signed by at least one attorney of record ... or by a party personally").</sch:assert>
      <sch:assert id="unsigned-has-no-signer" test="not(a:paragraph/a:content/a:p[normalize-space(.) = 'Unsigned.']) or not(a:paragraph[@class = 'signer'])">An unsigned paper has no signer paragraph.</sch:assert>
    </sch:rule>
    <sch:rule context="a:paragraph[@class = 'signer']">
      <sch:assert id="signer-in-signature" test="parent::a:part/@eId = 'a'">A signer paragraph is in subdivision (a).</sch:assert>
      <sch:assert id="signer-states-contact" test="a:content/a:p[starts-with(normalize-space(.), 'Address, e-mail address, and telephone number:')]">A signer's paragraph states the signer's address, e-mail address and telephone number (Rule 11(a)).</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b) Representations to the Court -->
  <sch:pattern id="representations">
    <sch:rule context="a:part[@eId = 'b']">
      <sch:assert id="representations-sections" test="count(a:section) = 5 and a:section[1]/@eId = 'b_lead' and a:section[2]/@eId = 'b_1' and a:section[3]/@eId = 'b_2' and a:section[4]/@eId = 'b_3' and a:section[5]/@eId = 'b_4' and count(*[not(self::a:num or self::a:heading or self::a:section)]) = 0">Subdivision (b) has its lead-in, and then its four paragraphs, (1) to (4), in the rule's order.</sch:assert>
    </sch:rule>
    <sch:rule context="a:section[@eId = 'b_2']/a:paragraph">
      <sch:assert id="legal-section-holds-legal-contentions" test="@class = 'legal-contention'">A paragraph of (b)(2) is a legal contention.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@eId = 'b_3_supported']/a:paragraph">
      <sch:assert id="supported-subsection-holds-factual-contentions" test="@class = 'factual-contention'">A paragraph of the factual contentions that have evidentiary support is a factual contention.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@eId = 'b_3_identified']/a:paragraph">
      <sch:assert id="identified-subsection-holds-anticipated-contentions" test="@class = 'likely-evidentiary-support'">A paragraph of the factual contentions that are specifically so identified is a contention that will likely have evidentiary support.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@eId = 'b_4_warranted']/a:paragraph">
      <sch:assert id="warranted-subsection-holds-warranted-denials" test="@class = 'warranted-denial'">A paragraph of the denials that are warranted on the evidence is a warranted denial.</sch:assert>
    </sch:rule>
    <sch:rule context="a:subsection[@eId = 'b_4_identified']/a:paragraph">
      <sch:assert id="identified-denials-subsection-holds-belief-denials" test="@class = 'belief-denial'">A paragraph of the denials that are specifically so identified is a denial reasonably based on belief or a lack of information.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(2) legal contentions -->
  <sch:pattern id="legal-contentions">
    <sch:rule context="a:paragraph[@class = 'legal-contention']">
      <sch:assert id="legal-contention-warranted-by" test="a:content/a:p[starts-with(normalize-space(.), 'Warranted by')]">A legal contention is warranted: its content has a sentence that starts with 'Warranted by' ("are warranted by existing law or by a nonfrivolous argument ...").</sch:assert>
      <sch:assert id="legal-contention-refers-to-warrant" test="@refersTo = '#existing-law' or @refersTo = '#extension-of-law' or @refersTo = '#new-law'">A legal contention says what kind of warrant it relies on: #existing-law, #extension-of-law or #new-law.</sch:assert>
      <sch:assert id="legal-contention-in-legal-section" test="parent::a:section/@eId = 'b_2'">A legal contention is in (b)(2).</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(3) factual contentions -->
  <sch:pattern id="factual-contentions">
    <sch:rule context="a:paragraph[@class = 'factual-contention']">
      <sch:assert id="factual-contention-ref" test="a:content//a:ref">A factual contention that has evidentiary support has a ref to its evidence.</sch:assert>
      <sch:assert id="factual-contention-support" test="a:content/a:p[starts-with(normalize-space(.), 'Evidentiary support')]">A factual contention that has evidentiary support states it: its content has a sentence that starts with 'Evidentiary support'.</sch:assert>
      <sch:assert id="factual-contention-in-supported-subsection" test="parent::a:subsection/@eId = 'b_3_supported'">A factual contention that has evidentiary support is in the subsection of (b)(3) for those.</sch:assert>
    </sch:rule>
    <sch:rule context="a:paragraph[@class = 'likely-evidentiary-support']">
      <sch:assert id="anticipated-contention-in-identified-subsection" test="parent::a:subsection/@eId = 'b_3_identified'">A factual contention that will likely have evidentiary support is in the subsection of (b)(3) for those.</sch:assert>
    </sch:rule>
  </sch:pattern>

  <!-- ========================================================================================== (b)(4) denials -->
  <sch:pattern id="denials">
    <sch:rule context="a:paragraph[@class = 'warranted-denial']">
      <sch:assert id="warranted-denial-ref" test="a:content//a:ref">A denial that is warranted on the evidence has a ref to the evidence.</sch:assert>
      <sch:assert id="warranted-denial-in-warranted-subsection" test="parent::a:subsection/@eId = 'b_4_warranted'">A denial that is warranted on the evidence is in the subsection of (b)(4) for those.</sch:assert>
    </sch:rule>
    <sch:rule context="a:paragraph[@class = 'belief-denial']">
      <sch:assert id="belief-denial-in-identified-subsection" test="parent::a:subsection/@eId = 'b_4_identified'">A denial reasonably based on belief or a lack of information is in the subsection of (b)(4) for those.</sch:assert>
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
    <!-- One element test rather than a union of paths in the context: engines differ in what they make of a union there. -->
    <sch:rule context="a:*[(self::a:p or self::a:heading or self::a:num) and not(ancestor::a:meta)]">
      <sch:assert id="text-not-empty" test="normalize-space(.) != ''">A sentence, a heading and a number are not empty.</sch:assert>
      <sch:assert id="text-not-padded" test="normalize-space(substring(., 1, 1)) != '' and normalize-space(substring(., string-length(.), 1)) != ''">No white space is added at the start or at the end of a sentence, a heading or a number.</sch:assert>
    </sch:rule>
  </sch:pattern>
</sch:schema>
