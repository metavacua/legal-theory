# Legal libraries as dependencies

This directory treats the sources of law that the repository's documents quote as a build treats programming libraries. It declares them, fetches them, pins them, and fails when a document quotes words that its authority does not have.

It applies a statement the author made on 2026-12-09, which is prompt 16 of the [session record](../../docs/court-record/matters/platform-tos-constitutional-limits/evidence/claude-code-session-2026-12-07-attribution-signing-and-output-ownership.md):

> The legal libraries have a similar function as programming libraries in build or make scripts.

## The parts

| In a programming build | Here |
|---|---|
| A library, such as a jar | A collection of law or one authority: the Legislature's archive of the codes, an opinion, a section of the United States Code |
| The registry it comes from | Its publisher: the California Legislature, the California courts, the Harvard Law School Library, the U.S. Government Publishing Office |
| The list of dependencies (`../rule11-types/pom.xml`) | `libraries.tsv` |
| A version pinned by its checksum (`../rule11-types/tools/jing_check.sh`) | The SHA-256 of each file in `libraries.tsv`, and `lock.tsv` for what is copied from an archive |
| Downloads kept in `lib/`, which is not committed | The same: `make deps` |
| A source copied into the repository (`../rule11-types/sources/frcp11.txt`) | `sources/`: the sections of the California codes that are quoted, and one section of a bill |
| A call into a library | A quotation: one line of `quotations.tsv` |
| The build fails on a call the library does not have | `make check` fails on a quotation the authority does not have |
| A new version of a library | An amendment: `make upstream` shows it and `make vendor` accepts it |
| A test that shows the tests can fail | The self-test: every quotation is refused once a word of it is changed or left out |

## Use

Run these in this directory. They need `make`, `curl`, `python3` and `pdftotext`.

```bash
make check
```

Downloads the four pinned files into `lib/` if they are not there (591 KB in all). Shows that the matcher refuses wrong quotations. Then checks that every quotation in `quotations.tsv` is in its authority and in the document said to quote it. Run it before a document is filed or merged. Once `lib/` is filled it needs no network.

```bash
make upstream
```

Compares each copied section with what the Legislature publishes now. If one differs, it prints the difference and fails. It downloads the archive of the current session (132 MB on 2026-12-09) and reads parts of the archive of the 2025–2026 session.

```bash
make vendor
```

Copies the sections again from the Legislature's archives and rewrites `lock.tsv`. Run it after reading what `make upstream` reports, or after adding a section to `quotations.tsv`.

```bash
make clean
```

Removes `lib/`.

The tool exits with 0 when all is well, 1 when a check fails, and 2 when a library cannot be fetched or verified or a table is malformed. `make` prints that status as `Error 1` or `Error 2`.

The downloads come from four hosts: `www4.courts.ca.gov`, `static.case.law`, `www.govinfo.gov` and `downloads.leginfo.legislature.ca.gov`. The last one refuses the HTTP client of Python's standard library, so every transfer is made by `curl`.

## Why two kinds of pin

A file such as an opinion is pinned by its SHA-256 in `libraries.tsv`, as a jar is. A file whose checksum is not the pinned one is refused.

The Legislature's archives cannot be pinned that way, because the address of an archive does not always hold the same file. On 2026-12-09 the Legislature's index dated the archive of the current session to Sunday 2026-12-06, and it listed other files named for each day of the week. So each quoted section is copied into `sources/` as a small text file, and `lock.tsv` records the copy's SHA-256, the history line the Legislature gives the section, the archive it came from, and the day it was copied.

## What makes it fail

Each of these was tried on 2026-12-09, and each file was restored afterwards.

| Change | Result |
|---|---|
| A quotation that its authority does not have | `NOT IN THE AUTHORITY`, status 1 |
| A quotation that its document does not have | `NOT IN THE DOCUMENT`, status 1 |
| A file under `sources/` edited by hand | "is not the file that lock.tsv records", status 1 |
| A checksum in `libraries.tsv` that is not the file's | "refusing it", status 2 |
| A file in `lib/` altered after download | Downloaded again |
| A copied section that differs from what the Legislature publishes | `make upstream` prints `CHANGED` and the difference, status 1 |

## What a pass does not show

- **Only the words.** A pass shows that the quoted words are in the authority. It does not show that the authority is in force on a given day, that it binds a given court, or that it supports the sentence that cites it.
- **Only the quotations in the table.** Nothing finds quotations in a document. A quotation that has no line in `quotations.tsv` is not checked. The table now holds the session record's quotations of twelve authorities and one quotation from each of two of the author's documents.
- **Paraphrase is not checked.** A sentence that restates an authority in other words has no place in the table.
- **Versions of a section.** `lock.tsv` records the history line of each copied section, such as "Effective January 1, 2027." The tool does not decide which version of a section applies to a matter.
- **A gap in the Legislature's table.** On 2026-12-06 the codes table had no row for Business and Professions Code § 6068.1, which Senate Bill 574 adds. That section is therefore copied from the chaptered bill.
- **First download is trusted.** Each checksum was recorded on 2026-12-09 from the file as it was then downloaded. No publisher's signature was verified.
- **A publisher may replace a pinned file.** `make deps` then refuses it. Someone must read the new file before pinning it.
- **Printed pages.** For an authority that is a PDF, a quotation may run over the end of a line, past the number that opens a line of pleading paper, and past a page number. A footnote mark inside a quotation makes it fail.

## Adding to it

- **A quotation of an authority already listed:** add a line to `quotations.tsv`, then run `make check`.
- **A section of a California code:** name it as `ca-codes:CODE:SECTION`, with the Legislature's abbreviation of the code, such as `CIV` or `CCP`. Run `make vendor`, read the new file under `sources/`, then run `make check`.
- **Another file:** download it, read it, and add a line to `libraries.tsv` with its address and its SHA-256.

## Who wrote this

Claude Code, an Anthropic product, wrote this directory in the session named above. The author has not reviewed it. The files under `sources/` hold the Legislature's words, converted from its markup to plain text with one line for each paragraph.
