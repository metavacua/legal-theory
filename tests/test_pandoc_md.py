"""One-to-one mapping between a section's CaML (normalized) and its Markdown lines.

The Markdown is written by pandoc with tools/caml.lua and read back with cmarkgfm (GitHub's cmark-gfm),
so the test of the mapping uses GitHub's own parser, not the writer's code.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import unittest

from lxml import etree

from tools import caml_md, md_inverse, pandoc_md

NS = 'xmlns:caml="http://lc.ca.gov/legalservices/schemas/caml.1#"'


def content(inner):
    return etree.fromstring(('<caml:Content %s>' % NS + inner + '</caml:Content>').encode('utf-8'))


def roundtrip(test, inner):
    x = content(inner)
    lines = pandoc_md.to_markdown({'X': x})['X']
    back = md_inverse.read_body(lines)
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

    def test_space_at_the_edges_of_a_paragraph_is_dropped(self):
        a = content('<p> (a) text </p>')
        b = content('<p>(a) text</p>')
        self.assertEqual(caml_md.canonical(a), caml_md.canonical(b))

    def test_different_words_stay_different(self):
        self.assertNotEqual(caml_md.canonical(content('<p>shall</p>')), caml_md.canonical(content('<p>may</p>')))


class Mapping(unittest.TestCase):
    def test_one_paragraph_one_line(self):
        lines = roundtrip(self, '<p>first</p><p>second</p>')
        self.assertEqual([l for l in lines if l], ['first', 'second'])

    def test_en_and_em_space_spans_are_characters(self):
        lines = roundtrip(self, '<p>(a)<span class="EnSpace"/>Text<span class="EmSpace"/>more</p>')
        self.assertEqual(lines, ['(a)\u2002Text\u2003more'])

    def test_literal_en_space_in_text_is_distinct_from_the_span(self):
        a = pandoc_md.to_markdown({'X': content('<p>x<span class="EnSpace"/>y</p>')})['X']
        b = pandoc_md.to_markdown({'X': content('<p>x\u2002y</p>')})['X']
        self.assertNotEqual(a, b)
        roundtrip(self, '<p>x\u2002y\u2003z\u2044w</p>')

    def test_markdown_punctuation_stays_text(self):
        roundtrip(self, '<p>a*b_c [d] &lt;e&gt; #f `g` \\h | ~i &amp; $50 !j *k* __l__</p>')

    def test_line_start_that_markdown_would_read_as_a_block(self):
        for text in ('1. item', '2) item', '- dash', '+ plus', '= eq', '---', '-----', '--', '===', '~~~', '> quote', '# hash', '    indented'):
            roundtrip(self, '<p>%s</p>' % text.replace('>', '&gt;'))

    def test_leading_and_trailing_space_equal_up_to_whitespace(self):
        roundtrip(self, '<p> (a) text </p>')

    def test_italic_bold_underline(self):
        roundtrip(self, '<p>the <i>Statutes</i> of <b>this</b> <u>state</u> and <i>Stat</i>utes</p>')

    def test_fraction(self):
        lines = roundtrip(self, '<p><caml:Fraction><caml:Numerator>1</caml:Numerator>'
                                '<caml:Denominator>40</caml:Denominator></caml:Fraction>th of</p>')
        self.assertEqual(lines, ['<sup>1</sup>\u2044<sub>40</sub>th of'])

    def test_line_break_inside_a_paragraph_stays_one_line(self):
        lines = roundtrip(self, '<p>a<br/>b</p>')
        self.assertEqual(len([l for l in lines if l]), 1)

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

    def test_unknown_attribute_is_refused(self):
        for inner in ('<p style="x">a</p>', '<p>a<span class="EnSpace" id="b"/>c</p>', '<p class="NewLayout">a</p>',
                      '<p>a<span class="NewSpace"/>c</p>'):
            with self.assertRaises(caml_md.Unmapped, msg=inner):
                caml_md.normalize(content(inner))

    def test_unknown_markup_is_refused(self):
        with self.assertRaises(caml_md.Unmapped):
            pandoc_md.to_markdown({'X': content('<p><blink>x</blink></p>')})


if __name__ == '__main__':
    unittest.main()
