# Can Claude Code use the law library? Trial report

A trial of the California codes and Constitution as implemented in metavacua/legal-theory#39 (commit `d96bf46`), made on 2027-01-01 by Claude Code. It reports; it changes nothing in the library. The citations in `docs/` served only as a workload of realistic look-ups, and nothing here judges them.

The verdict and the findings, each on its file and line, are in the [review on metavacua/legal-theory#39](https://github.com/metavacua/legal-theory/pull/39#pullrequestreview-6583719436). This folder holds what can be run again, the faults of the first trial, and a method for a complete one.

- `tools/corroborate.py` looks up each citation with the standard library.
- `tests/test_usability.py` has 14 tests. Ten are in the class `Missing`: each passes while the library lacks a behaviour and fails once it is there.
- `results/` holds each look-up in the full build (all 29 codes and the Constitution), and a summary for the Labor Code alone. Most addresses in `citations.tsv` are therefore not in this repository.

## Workload

| | Labor Code, as committed | Full build |
| --- | --- | --- |
| Look-ups (255 different sections) | 826 | 826 |
| Section found | 27 | 818 |
| Code not in the library | 799 | 0 |
| Section not in the release | 0 | 7 |
| Section found, subdivision without an address | 0 | 1 |

826 is what the tool recognises, not a count of all citations; it is known to miss some forms.

## Smaller findings not in the review

- **GitHub's contents API lists only 1,000 entries of a folder**, with no sign of more. `src/law/us-ca/LAB` has 2,673 files. Use `lock.tsv`.
- **No table gives a section's page.** `lock.tsv` names the XML file only.
- **The effective date is not a column of `lock.tsv`**, but its history line states it wherever the archive has one.
- **The XML breaks sentences across lines** in 707 Labor Code files. Search `law/`, not `src/law/`.
- **GitHub removes `class="history"`**, so a history line looks like a paragraph of law. This answers D10 in metavacua/legal-theory#40.
- **`tools.render_md` prints nothing** during the full build, which took 4 min 47 s.
- **The tests need `requirements-dev.txt` and pandoc 3.1.3**, which no README says.

## What was inadequate in the first trial

| Class | Fault | Effect |
| --- | --- | --- |
| Scope | It judged the research as well as the library | Effort and report space went to a question nobody asked |
| Completeness | No list of tasks was made first. Of 72 pairs of user and task, 9 were tested and 12 touched | "No defect" could not be told from "not tried" |
| Completeness | Maintaining the library was hardly tried | The one blocker, a test that fails after the merge, was missed |
| Soundness | Five "wanted behaviour" tests could turn green without the behaviour, for example with an empty column | They proved less than the report said. They are now corrected |
| Soundness | `expectedFailure` accepts any exception | A broken test looked like a known defect. Now replaced |
| Soundness | The tool read fractions specially, and the tests compared text without spaces | "1 1/2" turning into "112" was worked around and not reported |
| Soundness | The tests use the same reading code as the tool | A citation the tool misses cannot fail a test. Still so |
| Comprehensiveness | Claims were drawn from the Labor Code alone | "One regular expression splits every page" failed for 64 sections of other codes. The pattern is corrected |
| Consistency | Terms such as "section" and "list" were not defined | Recounts differ slightly: 2,271 or 2,272 long lines; 190, 211 or 217 numbered lists |
| Mechanization | Most numbers came from commands that were not kept | They cannot be repeated from this repository. Still so |
| Mechanization | The limits of Claude Code and GitHub are constants in the tests | If a tool changes, the tests will not notice. Still so |

The second trial, behind the review, removed the scope fault and filled much of the matrix. It still used one model and mostly one run per task, and its agents were told where the library was.

## A complete and mechanical trial

Each step ends when every row of its input has a result, never because a sample looked clean.

| Step | Do | Keep | The check that can fail |
| --- | --- | --- | --- |
| 1. Freeze | Record the commit, archive hash, tool versions and git state | `env.tsv` | Hash again at the end; a difference voids the run |
| 2. List the tasks | Cross each task (look up, quote, date, follow a link, parse, build, test, update, review) with each tool and with the Labor Code and the full build | `matrix.tsv` | Every promise in the PR and its issues is in a cell; an empty cell needs a reason |
| 3. Fix the answers | Write expected answers from the archive with a second parser that uses nothing of `tools/` | `expected.tsv` | Its hash is recorded before step 7 |
| 4. Plant faults | In a copy, change a word in two codes, misdirect a link, remove an anchor, stop a build half-way | `mutants.tsv` | Each fault is caught, or is listed as a gap |
| 5. Check everything countable | Every section, label, link and version: equal text, one anchor, and a target that fits the link's words | One row per object | Totals equal the archive's tables |
| 6. Sample the rest | Link meaning and nesting, by code and by kind, with a fixed seed | `sample.tsv` | Report the upper bound: 0 wrong in 60 still allows about 5% |
| 7. Cold sessions | At least three fresh sessions per task and model, without hints | Transcripts and call counts | A script grades them against step 3; runs that disagree are "unstable" |
| 8. Maintain | From a clean clone: set up, merge, add a code, update, interrupt, wrong input, each under a time limit | Exit codes and differences | The tree returns to byte equality; a time-out is a failure |
| 9. Classify | Merge findings with one cause. Take the first that fits: shall not, cannot, should not, will not, detour | `findings.tsv` with command, output, file and line | A second session reproduces each from its command alone, or it is dropped |
| 10. Report | One comment per cause, on its line | The review | Every matrix cell has a finding or a pass |

Four things cannot be made mechanical: whether the task list is complete, what an ambiguous reference means, whether a conditional repeal has happened, and how large a detour is "significant". The last is the owner's decision.

## To repeat

pandoc 3.1.3 must be installed for the whole suite.

```bash
python3 -m pip install -r requirements-dev.txt
```

```bash
python3 -E -s -m unittest tests.test_usability
```

```bash
python3 -I tools/corroborate.py . docs build/corroboration
```

For the full build, download the archive named in `src/law/us-ca/SOURCE.txt`, run `tools.vendor` with `ALL` and then `tools.render_md` into a folder outside the repository, and give that folder as the first argument of `tools/corroborate.py`.
