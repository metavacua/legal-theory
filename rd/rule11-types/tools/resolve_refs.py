"""Whether the relative references of an Akoma Ntoso document name something that exists.

Usage: python3 -I resolve_refs.py <doc.akn.xml> <base_dir>

Every ref/@href of the document is looked at, and so is every TLCReference/@href of its metadata (the reference of the metadata that names the matter, which is
a file; the other kinds of reference of the metadata, TLCPerson, TLCRole and TLCConcept, name things of the Akoma Ntoso ontology by a path that is not a file, and are
not looked at). One that is an absolute URI (it starts with a scheme: http:, https:, ni:, mailto:, urn:, ...) is not a file and is not checked; neither is one that is
only a fragment ('#new-law'). Any other is a path relative to <base_dir> (for the regenerated certification, the directory of the matter), with a fragment
('#section') or a query removed, and it must name a file or a directory that exists.

Prints how many relative references were checked and each that does not resolve. Exit status: 0 if all resolve, 1 if one does not, 2 if the document
cannot be read or the arguments are wrong.
"""
import os
import re
import sys
from urllib.parse import unquote

from lxml import etree

NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}
SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def relative_target(href):
    """The path that a relative href names, or None if it is not a path (an absolute URI, or only a fragment)."""
    if SCHEME.match(href) or href.startswith("#"):
        return None
    return unquote(re.split(r"[#?]", href, maxsplit=1)[0])


def main(argv):
    if len(argv) != 3:
        print("Usage: python3 -I resolve_refs.py <doc.akn.xml> <base_dir>", file=sys.stderr)
        return 2
    try:
        doc = etree.parse(argv[1])
    except (OSError, etree.XMLSyntaxError) as e:
        print("cannot read the document: %s" % e, file=sys.stderr)
        return 2
    base = argv[2]
    checked, unresolved = 0, []
    for href in doc.xpath("//a:ref/@href | //a:TLCReference/@href", namespaces=NS):
        target = relative_target(href)
        if target is None:
            continue
        checked += 1
        if not os.path.exists(os.path.normpath(os.path.join(base, target))):
            unresolved.append(href)
    if unresolved:
        print("%d of %d relative references do not resolve from %s:" % (len(unresolved), checked, base))
        for href in unresolved:
            print("  - %s" % href)
        return 1
    print("all %d relative references resolve from %s" % (checked, base))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
