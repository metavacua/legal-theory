"""One-to-one mapping between a section's CaML (normalized) and its Markdown lines.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import unittest

from lxml import etree

from tools import caml_md

NS = 'xmlns:caml="http://lc.ca.gov/legalservices/schemas/caml.1#"'


def content(inner):
    return etree.fromstring(('<caml:Content %s>' % NS + inner + '</caml:Content>').encode('utf-8'))


def roundtrip(test, inner):
    x = content(inner)
    lines = caml_md.to_md(x)
    back = caml_md.from_md(lines)
    test.assertEqual(caml_md.canonical(back), caml_md.canonical(x), lines)
    return lines


class Normalize(unittest.TestCase):
    def test_whitespace_runs_become_one_space(self):
        a = content('<p>an individual\n\t\t\t\t\t\tparticipating</p>')
        b = content('<p>an individual participating</p>')
        self.assertEqual(caml_md.canonical(a), caml_md.canonical(b))

    def test_whitespace_between_paragraphs_is_dropped(self):
        a = content('<p>a</p>\n\t<p>b</p>')
        b = content('<p>a</p><p>b</p>')
        self.assertEqual(caml_md.canonical(a), caml_md.canonical(b))

    def test_different_words_stay_different(self):
        self.assertNotEqual(caml_md.canonical(content('<p>shall</p>')), caml_md.canonical(content('<p>may</p>')))


class Mapping(unittest.TestCase):
    def test_one_paragraph_one_line(self):
        lines = roundtrip(self, '<p>first</p><p>second</p>')
        self.assertEqual(lines, ['first', 'second'])

    def test_en_and_em_space_spans_are_characters(self):
        lines = roundtrip(self, '<p>(a)<span class="EnSpace"/>Text<span class="EmSpace"/>more</p>')
        self.assertEqual(lines, ['(a)\u2002Text\u2003more'])

    def test_literal_en_space_in_text_is_distinct_from_the_span(self):
        a = caml_md.to_md(content('<p>x<span class="EnSpace"/>y</p>'))
        b = caml_md.to_md(content('<p>x\u2002y</p>'))
        self.assertNotEqual(a, b)
        roundtrip(self, '<p>x\u2002y\u2003z\u2044w</p>')

    def test_markdown_punctuation_is_escaped(self):
        lines = roundtrip(self, '<p>a*b_c [d] &lt;e&gt; #f `g` \\h | ~i &amp; $50 !j</p>')
        for ch in '*_[]<>#`|~$!':
            self.assertNotIn(ch, lines[0].replace('\\' + ch, ''), ch)

    def test_line_start_that_markdown_would_read_as_a_block(self):
        for text in ('1. item', '2) item', '- dash', '+ plus', '= eq', '---', '> quote', '# hash'):
            line = roundtrip(self, '<p>%s</p>' % text.replace('>', '&gt;'))[0]
            if text[0].isdigit():
                self.assertEqual(line[:3], text[0] + '\\' + text[1], text)
            else:
                self.assertEqual(line[:2], '\\' + text[0], text)

    def test_leading_and_trailing_space_kept(self):
        roundtrip(self, '<p> (a) text </p>')

    def test_italic_and_inline_markup_are_raw_tags(self):
        lines = roundtrip(self, '<p>the <i>Statutes</i> of</p>')
        self.assertEqual(lines, ['the <i>Statutes</i> of'])

    def test_fraction(self):
        lines = roundtrip(self, '<p><caml:Fraction><caml:Numerator>1</caml:Numerator>'
                                '<caml:Denominator>40</caml:Denominator></caml:Fraction>th of</p>')
        self.assertEqual(lines, ['<sup>1</sup>\u2044<sub>40</sub>th of'])

    def test_paragraph_with_class_is_an_html_block(self):
        lines = roundtrip(self, '<p class="Center10Point">NOTICE &amp; <span class="EnSpace"/>x</p>')
        self.assertTrue(lines[0].startswith('<p class="Center10Point">'))

    def test_empty_paragraph_and_bare_break(self):
        roundtrip(self, '<p>a</p><p/><br/><p>b</p>')

    def test_table_at_content_level(self):
        roundtrip(self, '<table id="t" width="416"><colgroup><col width="1"/></colgroup><tbody><tr>'
                        '<td colspan="2"><p class="Indent20">&#8220;Name&#8221; [x]</p></td></tr></tbody></table>')

    def test_paragraph_that_is_one_element(self):
        roundtrip(self, '<p><i>only italic</i></p>')

    def test_heading_inside_paragraph(self):
        roundtrip(self, '<p><h1>NOTICE</h1></p>')

    def test_unknown_markup_is_refused(self):
        with self.assertRaises(caml_md.Unmapped):
            caml_md.to_md(content('<p><blink>x</blink></p>'))


if __name__ == '__main__':
    unittest.main()
