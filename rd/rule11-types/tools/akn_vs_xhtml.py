"""Whether an Akoma Ntoso document says what the XHTML document of the same paper says, node by node and sentence by sentence.

Usage: python3 -I akn_vs_xhtml.py --root DIR --matter DIR <doc.akn.xml>...

The two are renderings of one typed document. The XHTML is the format that the oracles of the rule read: every word of the rule in it is a span that names the phrase of
the rule it is, and a RELAX NG grammar, a Schematron and a Python check decide that it has the structure that Rule 11 specifies. The Akoma Ntoso has plain text, which its
own checks (the OASIS schema, spec/rule11-akn.sch) cannot compare with the rule. So the one is compared with the other, and what is the same in both has been checked by the
oracles of the first. For each document it reads the XHTML beside it (the same name, with .xhtml for .akn.xml) and compares:

  nodes      the ids: the GUID of every part, section, subsection, paragraph and block container of the Akoma Ntoso is the data-id of a section of the XHTML, and the other way
             round (the identity is the preface); and the nesting is the same: the same parent and the same children, in the same order. Subdivision (a), Signature, is in the
             conclusions of the Akoma Ntoso and (b) in its main body, whichever way the XHTML orders them: nodes are compared by id and not by place.
  levels     the element of a node is the one that its level gives it: part, section, subsection or paragraph in the main body, and a blockContainer in the conclusions.
  kinds      a paragraph that has a kind has the class that the XHTML's type of it names (LegalContentionParagraph is legal-contention, ...), and any other has none.
  headings   the heading of a node, numeral and words: the num, a space and the heading of the Akoma Ntoso are the heading of the XHTML.
  sentences  the sentences of a node, in order, each by its text exactly: the p of the Akoma Ntoso is the p of the XHTML. (The text of an element that marks a run of a
             sentence, a docType, docProponent, docDate, docStatus or signature, is read with the sentence.)
  links      the links of a sentence: the refs of the Akoma Ntoso are the data that link in the XHTML, in order, with the same text, and naming the same thing. An href names a
             file from the directory of its own file; a link of the XHTML's data-link is a path from the root of the repository, if it is in the matter's directory, or a
             path from the matter's directory, or a URI.
  the paper  the preface is the identity: the title, then each sentence of the identity paragraph; the Work's number is the paper's id; the state of the paper (the one
             docStatus) is the state that the article of the XHTML says (data-state); and a docDate has the date that its text shows.

Prints, for each document, that it says what the XHTML says (and how many nodes, sentences and links were compared), or each difference, with the node and the aspect.
Exit status: 0 if no document has a difference, 1 if one has, 2 if a file cannot be read or the arguments are wrong.
"""
import os
import re
import sys
from datetime import datetime
from urllib.parse import unquote

from lxml import etree

A = "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"
X = "http://www.w3.org/1999/xhtml"
NS = {"a": A, "x": X}
SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")
STRUCTURE = "a:part|a:section|a:subsection|a:paragraph|a:blockContainer"

#: The class that the Akoma Ntoso gives a paragraph, by the type that the XHTML gives it. A type that is not here has no class.
CLASS_OF = {
    "LegalContentionParagraph": "legal-contention",
    "SupportedParagraph": "factual-contention",
    "IdentifiedParagraph": "likely-evidentiary-support",
    "WarrantedDenialParagraph": "warranted-denial",
    "BeliefDenialParagraph": "belief-denial",
    "SignerParagraph": "signer",
}
#: The words of the docStatus, by the state that the XHTML says.
STATE = {"unsigned": "Unsigned", "signed": "Signed"}


def text(element):
    return "".join(element.itertext())


def file_named(href, directory):
    """What an href names, from the directory of the file that holds it: a URI, a path from the root of a server and a fragment as they are, any other as a path."""
    if SCHEME.match(href) or href.startswith("#") or href.startswith("/"):
        return href
    path, rest = re.match(r"([^#?]*)(.*)", href, re.S).groups()
    return os.path.normpath(os.path.join(directory, unquote(path))) + rest


class Links:
    """How a link of the data names a file: as an href does, from a directory, which for a link of the data is the root of the repository if the link is in the matter's
    directory (docs/court-record/matters/m/evidence/e.md), and the matter's directory if it is not (evidence/e.md)."""

    def __init__(self, root, matter):
        self.root, self.matter = os.path.abspath(root), os.path.abspath(os.path.join(root, matter))

    def named(self, link):
        if SCHEME.match(link) or link.startswith("#") or link.startswith("/"):
            return link
        from_the_root = os.path.normpath(os.path.join(self.root, re.split(r"[#?]", link)[0]))
        return file_named(link, self.root if from_the_root.startswith(self.matter + os.sep) else self.matter)


class Node:
    """What is compared of a node of either format: its id, the id of its parent (None for a part), its element or level, its heading, its sentences, their links, its kind,
    and the ids of its children."""

    def __init__(self, id, parent, element, heading, sentences, links, kind):
        self.id, self.parent, self.element, self.heading, self.sentences, self.links, self.kind = id, parent, element, heading, sentences, links, kind
        self.children, self.in_conclusions = [], False


def read_xhtml(path, links):
    """The nodes of the XHTML by id, and what the article says: the paper's id, its state, the title and the sentences of the identity."""
    article = etree.parse(path).xpath("//x:article", namespaces=NS)[0]
    nodes, identity = {}, None

    def walk(section, parent):
        heading = section.xpath("x:h1|x:h2|x:h3|x:h4|x:h5", namespaces=NS)
        sentences = section.xpath("x:p", namespaces=NS)
        linked = [(text(s), links.named(s.get("data-link"))) for p in sentences for s in p.xpath(".//x:span[@data-link]", namespaces=NS)]
        node = Node(section.get("data-id"), parent, section.get("data-level"), text(heading[0]) if heading else None, [text(p) for p in sentences], linked,
                    CLASS_OF.get(section.get("data-type")))
        nodes[node.id] = node
        if parent is not None:
            nodes[parent].children.append(node.id)
        for child in section.xpath("x:section", namespaces=NS):
            walk(child, node.id)

    for section in article.xpath("x:section", namespaces=NS):
        if section.get("data-id") == "identity":
            identity = section
        else:
            walk(section, None)
    title = text(identity.xpath("x:h1", namespaces=NS)[0])
    sentences = [text(p) for p in identity.xpath("x:section/x:p", namespaces=NS)]
    return nodes, article.get("data-id"), article.get("data-state"), title, sentences


def read_akn(path):
    """The nodes of the Akoma Ntoso by GUID, and what the document says of the paper: the Work's number, the docStatus, the title and the other p of the preface, the docDate."""
    tree = etree.parse(path)
    directory = os.path.dirname(os.path.abspath(path))
    nodes = {}

    def walk(element, parent, in_conclusions):
        words = [text(e) for e in element.xpath("a:num", namespaces=NS) + element.xpath("a:heading", namespaces=NS)]
        # a sentence is a p, or a block (the means of derivation of an item of evidence, which the original writes as a block named sql)
        sentences = element.xpath("a:content/*[self::a:p or self::a:block]", namespaces=NS) or element.xpath("a:p", namespaces=NS)
        linked = [(text(r), file_named(r.get("href"), directory)) for p in sentences for r in p.xpath(".//a:ref", namespaces=NS)]
        node = Node(element.get("GUID"), parent, etree.QName(element).localname, " ".join(words) if words else None, [text(p) for p in sentences], linked, element.get("class"))
        node.in_conclusions = in_conclusions
        if node.id in nodes:
            raise ValueError("the GUID %s is that of two elements" % node.id)
        nodes[node.id] = node
        if parent is not None:
            nodes[parent].children.append(node.id)
        for child in element.xpath(STRUCTURE, namespaces=NS):
            walk(child, node.id, in_conclusions)

    for region in ("mainBody", "conclusions"):
        for container in tree.xpath("//a:%s" % region, namespaces=NS):
            for child in container.xpath(STRUCTURE, namespaces=NS):
                walk(child, None, region == "conclusions")
    preface = tree.xpath("//a:preface/a:p", namespaces=NS)
    number = tree.xpath("string(//a:FRBRWork/a:FRBRnumber/@value)", namespaces=NS)
    statuses = [text(s) for s in tree.xpath("//a:docStatus", namespaces=NS)]
    dates = [(d.get("date"), text(d)) for d in tree.xpath("//a:docDate", namespaces=NS)]
    return nodes, number, statuses, text(preface[0]), [text(p) for p in preface[1:]], dates


def differences(akn, xhtml, links):
    """The differences between the Akoma Ntoso and the XHTML beside it, and how much was compared: (nodes, sentences, links)."""
    xnodes, xid, state, xtitle, xsentences = read_xhtml(xhtml, links)
    anodes, number, statuses, atitle, asentences, dates = read_akn(akn)
    found = []
    found += ["%s: node: the XHTML has it and the Akoma Ntoso does not" % id for id in sorted(set(xnodes) - set(anodes))]
    found += ["%s: node: the Akoma Ntoso has it and the XHTML does not" % id for id in sorted(set(anodes) - set(xnodes))]
    for id in sorted(set(xnodes) & set(anodes)):
        x, a = xnodes[id], anodes[id]
        if x.parent != a.parent:
            found.append("%s: parent: the XHTML has %r, the Akoma Ntoso has %r" % (id, x.parent, a.parent))
        if x.children != a.children:
            found.append("%s: children: the XHTML has %s, the Akoma Ntoso has %s" % (id, x.children, a.children))
        element = "blockContainer" if a.in_conclusions else x.element
        if a.element != element:
            found.append("%s: element: the node is a %s of the XHTML, and a %s in the %s" % (id, x.element, a.element, "conclusions" if a.in_conclusions else "main body"))
        if x.kind != a.kind:
            found.append("%s: kind: the XHTML's type gives the class %r, the Akoma Ntoso has %r" % (id, x.kind, a.kind))
        if x.heading != a.heading:
            found.append("%s: heading: the XHTML has %r, the Akoma Ntoso has %r" % (id, x.heading, a.heading))
        if len(x.sentences) != len(a.sentences):
            found.append("%s: sentences: the XHTML has %d, the Akoma Ntoso has %d" % (id, len(x.sentences), len(a.sentences)))
        for i, (xs, as_) in enumerate(zip(x.sentences, a.sentences)):
            if xs != as_:
                found.append("%s: sentence %d: the XHTML has %r, the Akoma Ntoso has %r" % (id, i + 1, xs, as_))
        if x.links != a.links:
            found.append("%s: links: the XHTML has %s, the Akoma Ntoso has %s" % (id, x.links, a.links))
    if xtitle != atitle:
        found.append("preface: title: the XHTML has %r, the Akoma Ntoso has %r" % (xtitle, atitle))
    if xsentences != asentences:
        found.append("preface: the sentences of the identity: the XHTML has %s, the Akoma Ntoso has %s" % (xsentences, asentences))
    if number != xid:
        found.append("paper: the id of the paper is %r in the XHTML, and the number of the Work is %r" % (xid, number))
    if statuses != [STATE.get(state)]:
        found.append("paper: the XHTML says that it is %r, and the Akoma Ntoso has the docStatus %s" % (state, statuses))
    for iso, shown in dates:
        try:
            same = datetime.strptime(shown, "%d %B %Y").date().isoformat() == iso
        except ValueError:
            same = False
        if not same:
            found.append("preface: docDate: the date is %r and its text is %r" % (iso, shown))
    return found, (len(anodes), sum(len(n.sentences) for n in anodes.values()) + len(asentences) + 1, sum(len(n.links) for n in anodes.values()))


def main(argv):
    args, options = argv[1:], {}
    while len(args) >= 2 and args[0] in ("--root", "--matter"):
        options[args[0]], args = args[1], args[2:]
    if len(options) != 2 or not args:
        print("Usage: python3 -I akn_vs_xhtml.py --root DIR --matter DIR <doc.akn.xml>...", file=sys.stderr)
        return 2
    links, status = Links(options["--root"], options["--matter"]), 0
    for path in args:
        if not path.endswith(".akn.xml"):
            print("not an Akoma Ntoso file (.akn.xml): %s" % path, file=sys.stderr)
            return 2
        xhtml = path[:-len(".akn.xml")] + ".xhtml"
        try:
            found, (nodes, sentences, linked) = differences(path, xhtml, links)
        except (OSError, etree.XMLSyntaxError, IndexError, ValueError) as e:
            print("cannot read %s or %s: %s" % (path, xhtml, e), file=sys.stderr)
            return 2
        if found:
            print("%s: %d difference(s) from %s:" % (path, len(found), os.path.basename(xhtml)))
            for line in found:
                print("  - " + line)
            status = 1
        else:
            print("%s: says what %s says (%d nodes, %d sentences, %d links)" % (path, os.path.basename(xhtml), nodes, sentences, linked))
    return status


if __name__ == "__main__":
    sys.exit(main(sys.argv))
