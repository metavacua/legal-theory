"""The tree that tools/render_md.py writes for the committed law, made once for all tests."""
import functools
import os

from tools import render_md

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LAW = os.path.join(ROOT, 'src', 'law', 'us-ca')
TREE = os.path.join(ROOT, 'law', 'us-ca')


@functools.lru_cache(None)
def committed():
    out = {}
    for folder, _, names in os.walk(TREE):
        for name in names:
            path = os.path.join(folder, name)
            with open(path, encoding='utf-8', newline='') as f:
                out[os.path.relpath(path, TREE)] = f.read()
    return out


@functools.lru_cache(None)
def rendered():
    return dict(render_md.Writer(LAW).pages())
