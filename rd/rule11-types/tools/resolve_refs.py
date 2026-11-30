"""Usage: python3 -I resolve_refs.py <doc.akn.xml> <base_dir> -- report relative file refs that do not resolve."""
import sys, os
from lxml import etree
NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}
doc, base = etree.parse(sys.argv[1]), sys.argv[2]
bad = []; n = 0
for r in doc.xpath("//a:ref/@href", namespaces=NS):
    if r.startswith(("http://", "https://", "ni:", "#", "mailto:")):
        continue
    n += 1
    path = os.path.normpath(os.path.join(base, r.split("#")[0]))
    if not os.path.exists(path):
        bad.append(r)
print("PASS" if not bad else "FAIL", f"({n} relative refs checked)")
for b in bad: print("  - unresolved:", b)
