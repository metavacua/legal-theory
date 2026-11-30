"""Whether a document satisfies an ISO Schematron schema, by lxml (the ISO XSLT 1.0 skeleton, run by libxslt).

Usage: python3 -I schematron_check.py <rules.sch> <document.xml>
Prints PASS, or FAIL and the text of every failed assertion; the exit status is 0 for PASS and 1 for FAIL.
"""
import sys

from lxml import etree, isoschematron

SVRL = {"svrl": "http://purl.oclc.org/dsdl/svrl"}

schema = isoschematron.Schematron(etree.parse(sys.argv[1]), store_report=True)
passed = schema.validate(etree.parse(sys.argv[2]))
print("PASS" if passed else "FAIL")
if not passed:
    for text in schema.validation_report.xpath("//svrl:failed-assert/svrl:text", namespaces=SVRL):
        print("  -", " ".join("".join(text.itertext()).split()))
sys.exit(0 if passed else 1)
