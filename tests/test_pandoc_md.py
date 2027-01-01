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

    def test_italic(self):
        roundtrip(self, '<p>the <i>Statutes</i> of this state and <i>Stat</i>utes</p>')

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

    def test_bold_underline_subscript_and_superscript(self):
        roundtrip(self, '<p>a <b>b</b> <u>c</u> <b><u>d</u></b> H<sub>2</sub>O x<sup>2</sup></p>')

    def test_emphasis_without_text(self):
        roundtrip(self, '<p>a<b/>c</p>')
        roundtrip(self, '<p>a <b> </b> c</p>')

    def test_space_inside_emphasis_stays_inside(self):
        roundtrip(self, '<p>at the end.<b> The form</b> shall <i>be </i>signed</p>')

    def test_space_beside_a_line_break_is_kept(self):
        for inner in ('bail). <br/>x', 'a<br/> b', 'a <br/> b'):
            roundtrip(self, '<p>%s</p>' % inner)

    def test_fraction_with_line_breaks_inside(self):
        lines = roundtrip(self, '<p><caml:Fraction><caml:Numerator>\n\t3</caml:Numerator>'
                                '<caml:Denominator>4</caml:Denominator></caml:Fraction> mile</p>')
        self.assertEqual(lines, ['<sup>3</sup>\u2044<sub>4</sub> mile'])

    def test_entity_names_in_the_text_stay_text(self):
        for name in ('Prime', 'minus', 'M', 'amp', '#8722'):
            roundtrip(self, '<p>3&amp;%s; and 4 &amp; 5</p>' % name)
            roundtrip(self, '<p class="Center10Point">3&amp;%s; and 4</p>' % name)

    def test_thin_space_span_is_a_character_and_the_character_is_not(self):
        self.assertEqual(roundtrip(self, '<p>a<span class="ThinSpace"/>b</p>'), ['a\u2009b'])
        roundtrip(self, '<p>a\u2009b</p>')

    def test_field_to_fill_in(self):
        lines = roundtrip(self, '<p>By <caml:LabelledField><span class="SpacedLeaders"/>(Name)</caml:LabelledField> x</p>')
        self.assertIn('<span class="LabelledField">', lines[0])
        roundtrip(self, '<p class="Left10Point"><caml:LabelledField>(Name)</caml:LabelledField></p>')

    def test_pages_missing_from_the_archive_are_marked(self):
        for pages, inner in ((1, '<caml:TipIn numPages="1"><p/></caml:TipIn>'), (4, '<caml:TipIn numPages="4"/>'),
                             (2, '<caml:TipIn numPages="2">PRINTER PLEASE NOTE</caml:TipIn>')):
            for around in ('<p>a</p>%s<p>b</p>', '<p>a %s b</p>'):
                text = ' '.join(roundtrip(self, around % inner))
                self.assertIn('<ins>[%d page%s here in the printed statute, not in the Legislature\'s archive]</ins>'
                              % (pages, 's' if pages > 1 else ''), text)

    def test_text_outside_a_paragraph_is_put_in_one(self):
        x = content('<p/><span class="EnSpace"/>An obligation <i>arises</i> from:<p>One</p>')
        self.assertEqual(caml_md.canonical(x), caml_md.canonical(content(
            '<p/><p><span class="EnSpace"/>An obligation <i>arises</i> from:</p><p>One</p>')))
        roundtrip(self, '<p/><span class="EnSpace"/>An obligation <i>arises</i> from:<p>One</p>')
        roundtrip(self, '<b><p class="Left10Point">x</p></b><p>y</p>')

    def test_an_unused_namespace_makes_no_difference(self):
        roundtrip(self, '<table id="t"><tbody xmlns:d="http://www.deltaxml.com/ns/x"><tr><td>a</td></tr></tbody></table>')

    def test_table_with_head_and_style(self):
        roundtrip(self, '<table id="t" align="center" style="x:y"><thead><tr class="Center8Point" style="a:b"><th align="left">'
                        'H</th></tr></thead><tbody><tr><td rowspan="2" height="3" class="Normal">a<b>c</b></td></tr></tbody></table>')
        roundtrip(self, '<p>a<span style="font-weight:bold">b</span></p>')

    def test_unknown_attribute_is_refused(self):
        for inner in ('<p lang="x">a</p>', '<p>a<span class="EnSpace" id="b"/>c</p>', '<p class="NewLayout">a</p>',
                      '<p>a<span class="NewSpace"/>c</p>'):
            with self.assertRaises(caml_md.Unmapped, msg=inner):
                caml_md.normalize(content(inner))

    def test_unknown_markup_is_refused(self):
        with self.assertRaises(caml_md.Unmapped):
            pandoc_md.to_markdown({'X': content('<p><blink>x</blink></p>')})


if __name__ == '__main__':
    unittest.main()
