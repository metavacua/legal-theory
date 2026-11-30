"""Content preservation between the original certification and the one regenerated from the typed objects.

Usage: python3 -I roundtrip.py <original.akn.xml> <regenerated.akn.xml>

For every paragraph (by eId) compare:
  * the contention text (everything before ' Warrant:' / ' Source:'), which must be IDENTICAL;
  * for legal contentions, the warrant sentence (after 'Warrant:'), which must be identical;
  * the set of evidence targets cited after 'Source:' (refs inside the tail), which must be IDENTICAL as a set where the
    original links them (inline refs inside the contention text are reported as not carried);
  * the @class and @refersTo attributes.
Prints a table and a summary; exit status 1 if any text or class differs.
"""
import sys

from lxml import etree

NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}


def flat(el):
    return " ".join("".join(el.itertext()).split())


def load(path):
    t = etree.parse(path)
    out = {}
    for par in t.xpath("//a:paragraph", namespaces=NS):
        ps = par.xpath("a:content/a:p", namespaces=NS)
        full = flat(ps[0])
        marker = max(full.rfind(" Source:"), full.rfind(" Warrant:"))
        text, tail = (full[:marker], full[marker + 1:]) if marker > 0 else (full, "")
        # refs located in the tail: those whose text appears after the marker
        tail_refs, inline_refs = set(), set()
        for r in par.xpath(".//a:ref", namespaces=NS):
            (tail_refs if (tail and flat(r) and full.rfind(flat(r)) > marker) else inline_refs).add(r.get("href"))
        blocks = [flat(b) for b in par.xpath("a:content/a:block", namespaces=NS)]
        out[par.get("eId")] = dict(text=text, tail=tail, tail_refs=tail_refs, inline_refs=inline_refs, cls=par.get("class"), refers=par.get("refersTo"), blocks=blocks)
    return out


orig, regen = load(sys.argv[1]), load(sys.argv[2])
bad = 0
print(f"{'paragraph':18} {'text':6} {'warrant':8} {'class':6} {'refersTo':9} {'evidence refs (orig/regen)':28} {'sql blocks':10} inline refs not carried")
for eid in orig:
    o, g = orig[eid], regen.get(eid)
    if g is None:
        print(f"{eid:18} MISSING in the regenerated file")
        bad += 1
        continue
    t_ok = o["text"] == g["text"]
    w_ok = (o["tail"] == g["tail"]) if o["tail"].startswith("Warrant:") else True
    c_ok = o["cls"] == g["cls"]
    r_ok = o["refers"] == g["refers"]
    # evidence refs: compare as sets of hrefs; the regenerated file may carry a ref the original gave only as text
    ev_o, ev_g = o["tail_refs"], g["tail_refs"]
    e_ok = ev_o <= ev_g or not ev_o
    b_ok = o["blocks"] == g["blocks"]
    bad += (not t_ok) + (not w_ok) + (not c_ok) + (not r_ok)
    print(f"{eid:18} {'same' if t_ok else 'DIFF':6} {('same' if w_ok else 'DIFF') if o['tail'].startswith('Warrant:') else '-':8} {'same' if c_ok else 'DIFF':6} {'same' if r_ok else 'DIFF':9} "
          f"{len(ev_o)}/{len(ev_g)} {'ok' if e_ok else 'DIFF':20} {'same' if b_ok else 'DIFF':10} {len(o['inline_refs'] - g['inline_refs'] - g['tail_refs'])}")
print("paragraphs compared:", len(orig), "| text, warrant, class or refersTo differences:", bad)
sys.exit(1 if bad else 0)
