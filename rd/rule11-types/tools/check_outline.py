"""Verify the Rule 11 outline against the cached rule text and report what the outline does not cover.

Usage: python3 -I check_outline.py [<rule-text.txt> <outline.tsv>]
       (without arguments: sources/frcp11.txt and spec/rule11-outline.tsv of this project)

1. Every phrase in the outline must occur VERBATIM (after normalising whitespace, case, typographic
   quotes and dashes) in the rule text, in document order (a cursor moves forward; the same phrase may
   occur twice, as 'or, if specifically so identified,' does).
2. After consuming every phrase, the residue (what the outline does not mention) is printed, with
   subdivision labels such as (a), (1), (A) removed, so that nothing substantive can be skipped silently.
"""
import os
import re
import sys
import unicodedata


def norm(s: str) -> str:
    s = unicodedata.normalize("NFKC", s)
    for a, b in (("‘", "'"), ("’", "'"), ("“", '"'), ("”", '"'),
                 ("–", "-"), ("—", "-"), ("−", "-"), ("\xa0", " ")):
        s = s.replace(a, b)
    return re.sub(r"\s+", " ", s).strip().lower()


def main(rule_path, outline_path):
    lines = open(rule_path, encoding="utf-8").read().splitlines()
    # the rule itself: from the title line (line 1) to the line before 'Notes'
    end = next((i for i, l in enumerate(lines) if l.strip() == "Notes"), len(lines))
    rule = norm(" ".join(l for l in lines[:end] if l.strip()))
    rows = [r.rstrip("\n").split("\t") for r in open(outline_path, encoding="utf-8").read().splitlines()[1:] if r.strip()]
    cursor, bad, spans = 0, [], []
    for rid, disp, phrase, note in rows:
        p = norm(phrase)
        i = rule.find(p, cursor)
        if i < 0:
            j = rule.find(p)
            bad.append((rid, "NOT FOUND IN ORDER" if j >= 0 else "NOT FOUND", phrase[:70]))
            continue
        spans.append((i, i + len(p)))
        cursor = i + len(p)
    print(f"rows={len(rows)} verbatim_in_order={len(rows) - len(bad)} problems={len(bad)}")
    for b in bad:
        print("  PROBLEM", b)
    # residue
    covered = bytearray(len(rule))
    for a, b in spans:
        for k in range(a, b):
            covered[k] = 1
    residue = "".join(ch if not covered[k] else "\u0000" for k, ch in enumerate(rule))
    parts = [re.sub(r"\([a-z0-9]+\)", "", x).strip(" .;:,-") for x in residue.split("\u0000")]
    parts = [x for x in parts if x]
    print(f"residue fragments after removing labels like (a), (1), (A): {len(parts)}")
    for x in parts:
        print("  RESIDUE:", repr(x))
    print(f"coverage: {sum(covered)}/{len(rule)} characters ({100 * sum(covered) // len(rule)}%)")
    return len(bad)


if __name__ == "__main__":
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    # a phrase of the outline that is not verbatim in the rule fails the run: the exit status is the number of such phrases (capped at 1)
    sys.exit(1 if main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "sources", "frcp11.txt"),
                       sys.argv[2] if len(sys.argv) > 2 else os.path.join(root, "spec", "rule11-outline.tsv")) else 0)
