"""Whether the relative references of an Akoma Ntoso document name something that exists, from the directory that the document is in.

Usage: python3 -I resolve_refs.py <doc.akn.xml>...

A reference in a file is relative to the file: it resolves from the directory that the file is in, wherever the repository is, and not from another directory that
a person happens to know it was written for. Every ref/@href of the document is looked at, and so is every TLCReference/@href of its metadata (the reference of the
metadata that names the matter, which is a file; the other kinds of reference of the metadata, TLCPerson, TLCRole and TLCConcept, name things of the Akoma Ntoso
ontology by a path from the root of a server, which is not a file, and are not looked at). One that is an absolute URI (it starts with a scheme: http:, https:, ni:,
mailto:, urn:, ...), a path from the root of a server (it starts with a slash) or only a fragment ('#new-law') is not a file of the repository and is not checked. Any
other is a path relative to the directory of the document, with a fragment ('#section') or a query removed, and it must name a file or a directory that exists.

For each document it prints how many relative references were checked and each that does not resolve. Exit status: 0 if all resolve, 1 if one does not, 2 if a
document cannot be read or there is none.
"""
import os
import re
import sys
from urllib.parse import unquote

from lxml import etree

NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}
SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def relative_target(href):
    """The path that a relative href names, or None if it is not a path of the repository (a URI, a path from the root of a server, or only a fragment)."""
    if SCHEME.match(href) or href.startswith("#") or href.startswith("/"):
        return None
    return unquote(re.split(r"[#?]", href, maxsplit=1)[0])


def unresolved(path):
    """(checked, the hrefs that do not resolve) for the document at the path, from the directory that it is in."""
    doc = etree.parse(path)
    base = os.path.dirname(os.path.abspath(path))
    checked, missing = 0, []
    for href in doc.xpath("//a:ref/@href | //a:TLCReference/@href", namespaces=NS):
        target = relative_target(href)
        if target is None:
            continue
        checked += 1
        if not os.path.exists(os.path.normpath(os.path.join(base, target))):
            missing.append(href)
    return checked, missing


def main(argv):
    if len(argv) < 2:
        print("Usage: python3 -I resolve_refs.py <doc.akn.xml>...", file=sys.stderr)
        return 2
    status = 0
    for path in argv[1:]:
        try:
            checked, missing = unresolved(path)
        except (OSError, etree.XMLSyntaxError) as e:
            print("cannot read the document: %s" % e, file=sys.stderr)
            return 2
        where = os.path.dirname(path) or "."
        if missing:
            print("%s: %d of %d relative references do not resolve from %s:" % (path, len(missing), checked, where))
            for href in missing:
                print("  - %s" % href)
            status = 1
        else:
            print("%s: all %d relative references resolve from %s" % (path, checked, where))
    return status


if __name__ == "__main__":
    sys.exit(main(sys.argv))
