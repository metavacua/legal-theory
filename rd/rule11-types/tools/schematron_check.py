"""Whether documents satisfy an ISO Schematron schema, by lxml (the ISO XSLT 1.0 skeleton, run by libxslt).

Usage: python3 -I schematron_check.py <rules.sch> <document.xml>...

The other engine of the two that run the same schema is tools/Schematron.java, which runs the same skeleton (spec/iso-schematron) on the JDK's own XSLT
processor; this program prints exactly what that one prints, so that the two can be compared line by line. For each document it prints "path: PASS" or
"path: FAIL (n failed assert(s))" and then a line for each failed assert, in the order that they fired: "  - [id] message (at location)", where id is the id of
the assert, or its role if it has none, or nothing. The exit status is 0 if every document passes, 1 if one fails, 2 if the schema or a document cannot be read.
"""
import sys

from lxml import etree, isoschematron

SVRL = {"svrl": "http://purl.oclc.org/dsdl/svrl"}


def failed_asserts(schema, document):
    """The failed asserts of the document, each as "[id] message (at location)"."""
    schema.validate(document)
    lines = []
    for failed in schema.validation_report.xpath("//svrl:failed-assert", namespaces=SVRL):
        ident = failed.get("id") or failed.get("role") or ""
        text = " ".join("".join(failed.itertext()).split())
        lines.append("[%s] %s (at %s)" % (ident, text, failed.get("location")))
    return lines


def main(argv):
    if len(argv) < 3:
        print("Usage: python3 -I schematron_check.py <rules.sch> <document.xml>...", file=sys.stderr)
        return 2
    try:
        schema = isoschematron.Schematron(etree.parse(argv[1]), store_report=True)
        failing = 0
        for path in argv[2:]:
            failed = failed_asserts(schema, etree.parse(path))
            print("%s: %s" % (path, "PASS" if not failed else "FAIL (%d failed assert(s))" % len(failed)))
            for line in failed:
                print("  - " + line)
            failing += bool(failed)
        return 1 if failing else 0
    except (OSError, etree.LxmlError) as e:
        print("cannot run the Schematron: %s" % e, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
