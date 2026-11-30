<?xml version="1.0" encoding="UTF-8"?>
<sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt">
  <sch:ns prefix="a" uri="http://docs.oasis-open.org/legaldocml/ns/akn/3.0"/>
  <sch:pattern id="rule11b3">
    <!-- Rule 11(b)(3): every factual contention carries evidence (a ref) OR is typed as specifically identified anticipated support -->
    <sch:rule context="a:paragraph[@class='factual-contention']">
      <sch:assert test="count(.//a:ref) &gt;= 1">Rule 11(b)(3): factual contention <sch:value-of select="@eId"/> has no evidence reference and is not typed likely-evidentiary-support.</sch:assert>
    </sch:rule>
  </sch:pattern>
</sch:schema>
