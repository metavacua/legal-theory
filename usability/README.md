# Using the law library: what an agent found

A trial of the California law library of metavacua/legal-theory#39 (commit `d96bf46`). On 2027-01-01 a Claude Code session used it to check the California code citations in `docs/`. The findings are about the library's formats and tools. The legal results are a by-product, and nothing here is legal advice.

- `tools/corroborate.py` looks up each citation. It uses the standard library only.
- `tests/test_usability.py` asks each question below as a test. A missing behaviour is an `expectedFailure`; adding the behaviour makes that test report an unexpected success.
- `results/` holds every citation and quotation with its result.

## Result

| | Labor Code, as committed | All 30 codes, built with the PR's tools |
| --- | --- | --- |
| Citations of California codes found in `docs/` | 826 | 826 |
| Section found | 27 (3%) | 818 (99%) |
| Code not in the library | 799 | 0 |
| Section not in the release | 0 | 7 |
| Section found, subdivision without an address | 0 | 1 |

The formats work. Coverage is what stops the library from serving this research: 47 of the 123 files in `docs/` cite a California code, and they cite mostly the Penal, Corporations and Civil Codes.

Not checked, because the library cannot hold it: cases, federal and other states' law, and the California Code of Regulations. "Found" means the section is there, not that the research reads it correctly.

## What worked

- **Rebuilding.** The archive still had the SHA-256 in `SOURCE.txt`. `tools.vendor` copied all 30 codes in 9 seconds, and its Labor Code and tables equal the committed ones byte for byte. `tools.render_md` wrote 5,847 pages in 4 min 47 s on 4 cores. `tools.check_tree` found 0 problems in 163,461 sections in 22 s.
- **Tests.** All 88 pass once `requirements-dev.txt` is installed.
- **Reading by program.** `lock.tsv` is enough to go from a citation to its file. One regular expression splits every page into its sections, and the words equal the source's.
- **Addresses.** Every bracketed subdivision the research cites has an anchor. GitHub keeps the anchors (as `user-content-sec-515-d-1`).

## Defects and quirks

Most costly first. "Test" names the test in `tests/test_usability.py`.

### Can mislead

1. **Claude Code's Grep hides long paragraphs.** It prints `[Omitted long matching line]` for a line over 500 bytes, and a paragraph is one line. In the Labor Code 2,271 lines in 1,110 of 2,673 sections are affected; in all codes 105,715 lines in 59,198 sections. Labor Code 2775(b)(2) disappeared this way from the middle of the ABC test. The XML is worse, since a section is often a single line.
   - Work-around: take the line number from Grep, then open that line with Read.
   - Test: `test_every_line_of_the_law_is_shown_by_grep`.
2. **Sections past their own end date look current.** The archive marks them active, and the pages do not mark them. Labor Code 1063.5 says it is repealed as of 2014-12-31. Not all can be settled by rule: Labor Code 1477 repeals itself and 1474 to 1476 as of 2024-01-01 only if a referendum was not withdrawn. Labor Code 2810.8 is operative "only until January 1, 2027", with an exception. "In the release" is therefore not "in force".
   - Work-around: read the section for "only until", "inoperative" and "repealed".
3. **A label is followed by U+2002, not a space.** A search for `(a) Eight hours of labor` finds nothing, though the page shows exactly that. There are 10,771 such places in the Labor Code. Curly apostrophes have the same effect.
   - Work-around: search for words after the label, without apostrophes.
   - Test: `test_a_label_and_its_words_are_found_with_a_plain_space`.
4. **The XML breaks sentences across lines.** 707 Labor Code files do, so a phrase can be missed there and found in the Markdown: `without convening wage boards` misses `515.xml`.
   - Work-around: search `law/`, not `src/law/`.
5. **GitHub's API lists only 1,000 files of a folder, and does not say so.** For `src/law/us-ca/LAB` it stops at `2688.xml` of 2,673 files; the Government Code has 22,048.
   - Work-around: read `lock.tsv`, or ask for a file by its name. The git trees API was complete here.
   - Test: `test_every_folder_is_listed_whole_by_github`.
6. **On GitHub a history line looks like law.** The sanitizer removes `class="history"`, so "Added by Stats. 1999, ..." is a plain paragraph after the text. This answers the open question on D10 in metavacua/legal-theory#40.

### Information that is missing

7. **No table gives the page of a section.** `lock.tsv` has the XML file only. A program must read every page for its anchors, 282 MB for all codes. Test: `test_a_table_gives_the_page_of_a_section`.
8. **No small table gives the effective date.** It is in `LAW_SECTION_TBL.dat` (43 MB, which GitHub's API returns empty) and in the words of the history line. 72 Labor Code sections took effect on the day of this trial. Test: `test_a_table_gives_the_effective_date_of_a_section`.
9. **A section with two versions has no common address.** Nothing answers to `#sec-1156`, only `#sec-1156~202374` and `#sec-1156~202375`. All codes have 615 such numbers. The research cites none of them. Test: `test_a_section_number_with_two_versions_has_an_address`.
10. **A repealed or renumbered section looks like a wrong citation.** The archive has active rows only. Government Code 6267 (now 7927.105) and Penal Code 653.22 (repealed) get the same answer as a number that never existed.
11. **Items numbered `1.` have no address and are not reported.** Penal Code 314 is cited as 314(1). By a simple pattern, 190 sections have such lists, 2 of them in the Labor Code (220.2 and 2665). Test: `test_a_list_numbered_without_brackets_has_addresses_or_is_reported`.
12. **Plural references are neither linked nor counted.** About 300 in the Labor Code read "Sections 510 and 511". `tools/links.py` says they are skipped; `law/us-ca/README.md`, which lists unlinked references, does not. Test: `test_the_report_of_unlinked_references_counts_the_plural`.

### Friction

13. **Five Labor Code pages are over 256 KB**, and 236 in all codes. Read refuses them unless given a range. Test: `test_every_page_is_small_enough_to_read_whole`.
14. **The heading's leginfo link returned 403** to this session's requests. It is for people only.
15. **`render_md` is silent for almost 5 minutes**, and looks stuck.
16. **Without `requirements-dev.txt` the tests fail with import errors.** No page for readers names the file or the commands.
17. **Searching the whole repository also hits the `.dat` tables**, which repeat section numbers and history lines. Search `law/` instead.
18. **GitHub's code search found nothing** in the branch. It indexes the default branch only, so this should end with the merge.

## What the check says about the research

These need the author's reading.

- **Wrong subdivision:** `securitizing-cooperative-membership-voting-rights.md` line 194 cites Corporations Code 25100(m) for the $1,000 exemption for cooperative shares. That is 25100(r); (m) is about Food and Agricultural Code associations. The citation resolves, so only reading the text shows it.
- **Overstated:** `improving-ai-accountability-petition-arguments.md` line 261 says Corporations Code 1502(e) "requires" a new statement on any material change. The text says the corporation "may" file one; it "must" only to change its agent for service of process or the agent's address.
- **Quotations that differ from the release:**
  - Penal Code 261.6: three files have "pursuant to the exercise of free will"; the release has "an exercise".
  - Penal Code 647(a): `legalizing-sexual-service-contracts.md` line 14 has "in any public place or in any place"; the release has "in a public place or in a place".
  - "a sufficient cause or consideration" is Civil Code 1550, not 1605 (`really-tender-contract-california-validity.md` line 81).
- **Not in the release:** Government Code 12100.101 (`ca-patronage-law.md` line 72), Government Code 6267 and Penal Code 653.22. The research itself says the last two were renumbered or repealed.
- **A list called comprehensive is not.** `california-patron-law-section-analysis.md` lists the sections that use "patron". 102 sections in the release have "patron" or "patrons", and 13 of them are cited nowhere in `docs/`: BPC 23039.1, 23356.2, 23357, 23358, 23396, 24042, 25503.36 and 25631.5; CORP 12238; GOV 20423.3 and 65906.5; HSC 114093.5; LAB 1474.
- **Held up:** every section the two "patron law" compilations cite does use "patron", "patrons", "patronage" or "patronize", apart from Government Code 12100.101.
- **Quotations:** of 116 on lines that cite a code, 85 are in a cited section. Of the other 31, 7 are the cases above (5 misquoted or misplaced, 2 from sections not in the release). The rest are phrases such as "one member, one vote", terms from cases, and titles.

**A quirk of the research files:** they lost their superscripts, so "§ 1502.30" is § 1502 and note 30. Eight citations were recovered because the longer number is not in the release. Two ("Penal Code 243.4") stay ambiguous to a program.

## Suggested order of work

1. Add `page` and `effective` columns to `lock.tsv`, or a small index beside it (7, 8).
2. Add a page for programs and agents: which files to search, the spaces, the long lines, the commands (1, 3, 4, 5, 16, 17).
3. List the sections whose text gives an end date that has passed, for a person to read (2).
4. Add the other codes, starting with those cited most: Penal, Corporations, Civil (metavacua/legal-theory#26).
5. Write the word "History:" into the history line, so that it survives GitHub (6).

## To repeat

```bash
python3 -m pip install -r requirements-dev.txt
```

```bash
python3 -E -s -m unittest tests.test_usability
```

```bash
python3 -I tools/corroborate.py . docs build/corroboration
```

For all codes, download the archive named in `src/law/us-ca/SOURCE.txt`, then run `tools.vendor` with `ALL` and `tools.render_md` into a folder outside the repository, and give that folder as the first argument of `tools/corroborate.py`.
