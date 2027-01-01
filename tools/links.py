"""Which section, if any, a reference in the text points to.

A link asserts something the Legislature's markup does not say, so a reference is linked only if the words around it
settle which law it means. Anything else is left as it is and counted under a reason.

What is read: "Section 98", "Section 98(h)(1)", "paragraph (1) of subdivision (h) of Section 98".
Which law it belongs to, in this order:
  1. named after it: "Section 7500 of the Family Code", "Section 7500, Family Code", "Section 5 of this code",
     "Section 1 of Article XIII A of the California Constitution", also through what stands between: "Section 7000)
     of Division 3 of the Business and Professions Code", "Section 300 or 400 of the Penal Code"
  2. named right before it: "Penal Code Section 187"
     "Section 4 of Article XIII D" alone is linked only within the Constitution itself
  3. otherwise the code it stands in (Labor Code 10, and the like in other codes: "Section" means a section of this
     code unless some other statute is mentioned), but not if another law is named earlier in the sentence.
Refused: any other "of ..." after it; "former Section", and a section "as it read" or "as added" at some other time; a name that covers two references, as in "Section 3 and
Section 4 of the Penal Code", for the first of them; a section that is not in the repository or has several versions;
a bare reference to a subdivision its section does not have. Plural "Sections 3 and 4" is not read at all.
"""
import re

ROMAN = r'[IVXL]+(?: ?[A-D]\b)?'
NUM = r'\d+(?:\.\d+)*[a-z]{0,2}'
SUBS = r'(?:\([A-Za-z0-9]{1,5}\))*'
LEVEL = r'(?:subclause|clause|subparagraph|paragraph|subdivision)'
REFERENCE = re.compile(r'(?P<outer>(?:%s \([A-Za-z0-9]{1,5}\) of )*)Section (?P<number>%s)(?P<subs>%s)(?![\w(]|[.-]\d)'
                       % (LEVEL, NUM, SUBS))
STRUCTURE = r'(?:Subdivision|Subarticle|Article|Subchapter|Chapter|Subpart|Part|Division|Subtitle|Title)'
PLACE = r'%s (?:\d[\d.]*[A-Za-z]{0,2}\b|%s)' % (STRUCTURE, ROMAN)
GROUP = re.compile(r',? ?\((?:[^()]|\([^()]*\))*\)|\)')
SAME = re.compile(r',? (?:or|and|to|through|and/or) %s%s(?![\w.]*\w)|, %s%s(?![\w.]*\w)|,? inclusive\b|,? et seq\.|,? and following,?'
                  % (NUM, SUBS, NUM, SUBS))
UP = re.compile(r',? of %s|, %s' % (PLACE, PLACE))
SHARED = re.compile(r',? (?:and|or|to)(?: by| in| under| of)? %s|(?:,|,? (?:and|or|to))(?: by| in| under| of)?'
                    r'(?: (?:%s \([^()]*\)(?:,? (?:or|and|to|through) \([^()]*\)|, \([^()]*\))*,? of )*Sections? %s%s)'
                    % (PLACE, LEVEL + '[s]?', NUM, SUBS))
CONSTITUTION = re.compile(r' of Article (%s) of the (?:California Constitution|Constitution of (?:the State of )?California)'
                          % ROMAN)
# Only the constitutions number their articles in Roman numerals.
ROMAN_ARTICLE = re.compile(r',? of Article (%s)\b(?P<federal>,? (?:of|to|in) the (?:United States|U\.S\.|[Ff]ederal) Constitution)?' % ROMAN)
LAW_BEFORE = re.compile(r'(?:\bCode|U\.S\.C\.?|C\.F\.R\.?|\bCFR|\bRegulations|\bAct|\bConstitution|\bStatutes(?: of \d{4})?'
                        r'|\bReg\.|\bStat\.|\bRules?|\bCharter|\bOrder|\bCompact|\bAgreement|\bOrdinance|%s),? \(?$' % PLACE)
LAW_IN_SENTENCE = re.compile(r'\b(?:Act|Acts|Code of Federal Regulations|Code of Regulations|Regulations|Constitution|Statutes'
                             r'|United States|Public Law|Compact|Charter|Ordinance)\b|U\.S\.C|C\.F\.R|\b[Ff]ederal\b'
                             r'|\bCode\b(?! [Ss]ection)')
# Spaces the text is set with, read as plain ones: each is one character, so positions do not move.
SPACES = str.maketrans('\u2002\u2003\u2009\u00a0', '    ')
CUT_SHORT = re.compile(r'\. \d')


OTHER_TIME = re.compile(r'[^;]{0,90}?\bas (?:(?:that|this|the|those|such|these) (?:section|subdivision|paragraph|provision|article|chapter'
                        r'|part|division|law|act)s? (?:read|existed|provided|was|were)|(?:it|they) (?:read|existed|was|were)'
                        r'|(?:then )?in effect (?:on|prior|before|immediately|at)|(?:added|revised|enacted|operative|existing)\b)')
# A section that describes a boundary by the land survey, where "Section 1" to "Section 36" are square miles.
SURVEY = re.compile(r'\b(?:Township|Meridian|quarter corner|section line|northwest corner|southwest corner|northeast corner'
                    r'|southeast corner)\b')


class Reader:
    def __init__(self, law, paths):
        """paths: {section id: (set of placed subdivision paths, {path: anchor}, every label placed)}"""
        self.law, self.paths = law, paths
        self.names = {name: code for code, name in law.codes.items() if code != 'CONS'}
        names = '|'.join(sorted(map(re.escape, self.names), key=len, reverse=True))
        self.after = re.compile(r',? (?:of |in )?(?:the )?(?:California )?(%s)\b' % names)
        self.before = re.compile(r'\b(%s),? \(?$' % names)

    def law_after(self, text, code):
        """(code or None, reason or None) from the words after the reference; (None, None) if they name no law."""
        shared = False
        at = 0
        while True:
            m = CONSTITUTION.match(text, at)
            if m:
                return (None, 'the law named covers two references') if shared else ('CONS ' + m.group(1).replace(' ', ''), None)
            m = ROMAN_ARTICLE.match(text, at)
            if m:
                if code == 'CONS' and not shared and not m.group('federal'):
                    return 'CONS ' + m.group(1).replace(' ', ''), None
                return None, 'another law or part is named'
            for pattern in (GROUP, SHARED, SAME, UP):
                m = pattern.match(text, at)
                if m and m.end() > at:
                    shared |= pattern is SHARED
                    at = m.end()
                    break
            else:
                break
        rest = text[at:]
        if re.match(r',? of this code\b', rest):
            return code, None
        m = self.after.match(rest)
        if m:
            found = self.names[m.group(1)]
            return (None, 'the law named covers two references') if shared and found != code else (found, None)
        if re.match(r',? of this (?:article|chapter|part|division|title|subdivision|section)\b', rest):
            return code, None
        if re.match(r',? of\b|,? (?:Chapter \d+,? )?(?:Statutes|Stats\.)|,? (?:in |under )?(?:the )?(?:[A-Z][\w.]* )*(?:Code|Act|U\.S\.C|C\.F\.R|Constitution|Regulations)\b',
                    rest):
            return None, 'another law or part is named'
        return None, None

    def resolve(self, line, m, section, survey=False):
        """survey: the section's text matches SURVEY. Returns (target Section, subdivision path or ()) or (None, reason)."""
        line = line.translate(SPACES)
        before, after = (re.sub(r' +', ' ', re.sub(r'<span>&#x200\d;</span>', ' ', t)) for t in (line[:m.start()], line[m.end():]))
        code = section.code
        if CUT_SHORT.match(after):
            return None, 'the number is broken'
        if re.search(r'\b[Ff]ormer $', before):
            return None, 'former section'
        sentence = re.split(r'\. (?=[A-Z(])', after)[0]
        if OTHER_TIME.match(sentence):
            return None, 'the law at another time is meant'
        number = m.group('number')
        found, reason = self.law_after(after, code)
        if reason:
            return None, reason
        named = found is not None
        if found and found.startswith('CONS '):
            article = re.sub(r'([IVXL]+)([A-D])$', r'\1_\2', found[5:])
            found, number = 'CONS', '%s-%s' % (article, number)
        elif found is None:
            b = self.before.search(before)
            if b:
                found, named = self.names[b.group(1)], True
            elif LAW_BEFORE.search(before):
                return None, 'another law or part is named'
            elif LAW_IN_SENTENCE.search(re.split(r'[.;:] ', before)[-1]):
                return None, 'another law is named in the sentence'
            elif survey and number.isdigit() and int(number) <= 36:
                return None, 'a square of the land survey is meant'
            elif number == '8':  # "Section 8" of the United States Housing Act, in many codes
                return None, 'another law may be meant'
            elif re.search(r'\(commencing with $', before) and any(
                    name != self.law.codes[code] for name in re.findall(self.after.pattern, sentence[:100])):
                return None, 'another law is named in the sentence'
            else:
                found = code
        if found == 'CONS' and '-' not in number:
            return None, 'no article is named'
        if found not in self.law.tops:
            return None, 'the code is not in the repository'
        targets = self.law.numbers.get((found, number), [])
        if len(targets) != 1:
            return None, 'the section has several versions' if targets else 'no such section'
        path = tuple(re.findall(r'\(([^()]+)\)', m.group('outer'))[::-1] + re.findall(r'\(([^()]+)\)', m.group('subs')))
        placed, _, complete = self.paths.get(targets[0].id, (set(), {}, True))
        if path and path not in placed:
            if complete and not named:
                return None, 'no such subdivision'
            path = ()
        return targets[0], path
