"""Usage: python3 -I schematron_check.py <rules.sch> <doc.xml>  -- ISO Schematron via lxml (XSLT 1.0 skeleton)."""
import sys
from lxml import etree, isoschematron
sch = isoschematron.Schematron(etree.parse(sys.argv[1]), store_report=True)
doc = etree.parse(sys.argv[2])
ok = sch.validate(doc)
print("PASS" if ok else "FAIL")
if not ok:
    ns = {"svrl": "http://purl.oclc.org/dsdl/schematron"}
    for m in sch.validation_report.xpath("//svrl:failed-assert/svrl:text", namespaces=ns):
        print("  -", " ".join("".join(m.itertext()).split()))
