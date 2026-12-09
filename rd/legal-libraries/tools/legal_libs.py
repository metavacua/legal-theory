#!/usr/bin/env python3
"""Legal libraries as dependencies of the repository's documents. README.md says what this is for.

  fetch      download the pinned files of libraries.tsv into lib/; a file whose checksum is not the pinned one is refused
  selftest   the matcher refuses what is not a quotation: each quotation with a word changed, or with a word left out
  check      every quotation of quotations.tsv is in its authority and in the document that quotes it; the copied statutes are unaltered
  upstream   the statutes copied into sources/ are still what the Legislature publishes
  vendor     write sources/ and lock.tsv again from the Legislature's archives (after reading what `upstream` reports)

Run it with python3 -I, from any directory. It needs curl, and pdftotext for authorities that are PDF files.
Exit status: 0 if all is well, 1 if a check failed, 2 if a library could not be fetched or verified, or the tables are wrong.
"""
import datetime, difflib, hashlib, html, io, json, os, re, shutil, subprocess, sys, zipfile

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.dirname(os.path.dirname(HERE))  # the repository: the documents of quotations.tsv are named from here
LIB = os.path.join(HERE, "lib")                # what is downloaded; not committed
LOCK_HEAD = ["authority", "file", "sha256", "history", "archive", "retrieved"]


def die(message, status=2):
    print(message, file=sys.stderr)
    sys.exit(status)


def table(name, head, may_be_absent=False):
    path = os.path.join(HERE, name)
    if not os.path.exists(path):
        if may_be_absent:
            return []
        die(f"{name}: not found in {HERE}")
    with open(path, encoding="utf-8", newline="") as fh:
        rows = [line.rstrip("\n").split("\t") for line in fh if line.strip() and not line.startswith("#")]
    if not rows or rows[0] != head:
        die(f"{name}: the first line that is not a comment must name the columns {head}")
    for row in rows[1:]:
        if len(row) != len(rows[0]):
            die(f"{name}: the line that starts with {row[0]!r} has {len(row)} fields, not {len(rows[0])}")
    return [dict(zip(rows[0], row)) for row in rows[1:]]


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def curl(arguments, capture=False):
    # The transfers are curl's, under its own name: the Legislature's server refuses the HTTP client of Python's standard library.
    done = subprocess.run(["curl", "-fsS", "-L", "--max-time", "900"] + arguments, capture_output=capture)
    if done.returncode != 0:
        die("cannot download: curl " + " ".join(a for a in arguments if a.startswith("http")) + f" (curl's exit status {done.returncode})")
    return done.stdout


# ---------------------------------------------------------------------------------------------------------------- words

def straight(text):
    """The shape of a quotation mark and the kind of a space are not part of the words."""
    for curly, plain in (("\u201c", '"'), ("\u201d", '"'), ("\u2018", "'"), ("\u2019", "'"), ("\u00a0", " ")):
        text = text.replace(curly, plain)
    return text


def flat(text):
    """Nor is the place where a line ends."""
    return re.sub(r"\s+", " ", straight(text)).strip()


LINE_END = r"[ \t\f]*\n\s*(?:\d{1,2}\s+)?"  # the end of a line of a printed page, and the number that may open the next line


def within(quotation, text, printed_page=False):
    """Is the quotation in the text, word for word?

    A text taken from a printed page (a PDF) keeps the lines of the page. There a quotation may run over the end of a line, and the next line may open with
    the number of a line of pleading paper, or be the number of a page. A word may be divided after a hyphen or a dash. Those breaks are allowed and no
    others: a number that stands inside a line is part of the words."""
    wanted = flat(quotation)
    if wanted in flat(text):
        return True
    if not printed_page:
        return False
    divided = f"(?:{LINE_END}|[ \\t]*)"
    words = [re.escape(word).replace("\u2014", "\u2014" + divided).replace("\\-", "\\-" + divided) for word in wanted.split()]
    return re.search(f"(?:[ \\t]+|{LINE_END})".join(words), straight(text)) is not None


def page_text(markup):
    """A page of a website as plain text. Its structure is not known here, so every tag is a break between words."""
    markup = re.sub(r"(?is)<(script|style|noscript)\b.*?</\1>", " ", markup)
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"(?s)<[^>]+>", " ", markup)).replace("\u00a0", " ")).strip()


def caml_text(markup):
    """The Legislature's markup (CAML) as plain text, one line for each paragraph.

    An empty span, with or without a prefix, is a space that the Legislature sets, after `(a)` for example. A tag inside a line, such as the one around the name of a code, is not a
    break: `<caml:DocName>Business and Professions Code</caml:DocName>, to read:` has no space before its comma."""
    markup = re.sub(r"(?is)<(?:[a-z]+:)?span\b[^>]*/>", " ", markup)
    markup = re.sub(r"(?is)</(?:p|div|table|tr|td|th|li|h[1-6]|caml:[A-Za-z]*(?:Num|ActionLine|Content|Heading|Title|Preamble))\s*>|<br\s*/?>", "\n", markup)
    lines = html.unescape(re.sub(r"(?s)<[^>]+>", "", markup)).replace("\u00a0", " ").split("\n")
    lines = [re.sub(r"\s+", " ", line).strip() for line in lines]
    return "\n".join(line for line in lines if line)


def strings_of(value):
    if isinstance(value, str):
        yield value
    elif isinstance(value, dict):
        for item in value.values():
            yield from strings_of(item)
    elif isinstance(value, list):
        for item in value:
            yield from strings_of(item)


# ------------------------------------------------------------------------------------------------- files pinned by checksum

def pinned_path(library):
    return os.path.join(LIB, library["id"] + (os.path.splitext(library["url"])[1].lower() or ".bin"))


def fetch_pinned(library):
    path = pinned_path(library)
    if os.path.exists(path) and sha256(path) == library["sha256"]:
        return "present"
    os.makedirs(LIB, exist_ok=True)
    curl(["-o", path + ".part", library["url"]])
    got = sha256(path + ".part")
    if got != library["sha256"]:
        os.remove(path + ".part")
        die(f"{library['id']}: the checksum of {library['url']} is {got}, which is not the pinned one: refusing it")
    os.replace(path + ".part", path)
    return "downloaded"


def pinned_text(library):
    """The words of a pinned file, and whether they come from a printed page."""
    path = pinned_path(library)
    if not os.path.exists(path) or sha256(path) != library["sha256"]:
        die(f"{library['id']}: not in lib/, or not the pinned file. Run: make deps")
    kind = os.path.splitext(path)[1]
    if kind == ".pdf":
        done = subprocess.run(["pdftotext", "-layout", path, "-"], capture_output=True)
        if done.returncode != 0:
            die(f"{library['id']}: pdftotext could not read {path}")
        return done.stdout.decode("utf-8", "replace"), True
    raw = open(path, encoding="utf-8", errors="replace").read()
    if kind == ".json":
        return "\n".join(strings_of(json.loads(raw))), False
    if kind in (".htm", ".html", ".xml"):
        return page_text(raw), False
    return raw, False


# ------------------------------------------------------------------------------- the California Legislature's archives

def published(url):
    """The size and the date of what the address holds now, from a request for one byte."""
    head = curl(["-r", "0-0", "-D", "-", "-o", os.devnull, url], capture=True).decode("latin-1")
    size = re.findall(r"(?im)^content-range:\s*bytes\s+0-0/(\d+)", head)
    date = re.findall(r"(?im)^last-modified:\s*(.+?)\s*$", head)
    if not size:
        die(f"{url}: the server did not answer a request for a part of the file")
    return {"bytes": int(size[-1]), "last-modified": date[-1] if date else ""}


class PartOfRemoteFile(io.RawIOBase):
    """A file on a server, read a part at a time, so that a member of a large archive can be read without the archive."""

    def __init__(self, url, size, block=1 << 20):
        self.url, self.size, self.block, self.position, self.blocks = url, size, block, 0, {}

    def seekable(self):
        return True

    def readable(self):
        return True

    def tell(self):
        return self.position

    def seek(self, offset, whence=0):
        self.position = offset if whence == 0 else (self.position + offset if whence == 1 else self.size + offset)
        return self.position

    def _download(self, first, last):
        start, end = first * self.block, min((last + 1) * self.block, self.size) - 1
        data = curl(["-r", f"{start}-{end}", self.url], capture=True)
        if len(data) != end - start + 1:
            die(f"{self.url}: asked for bytes {start}-{end}, received {len(data)}")
        for index in range(first, last + 1):
            self.blocks[index] = data[(index - first) * self.block:(index - first + 1) * self.block]

    def read(self, count=-1):
        if count is None or count < 0:
            count = self.size - self.position
        count = max(0, min(count, self.size - self.position))
        if count == 0:
            return b""
        first, last = self.position // self.block, (self.position + count - 1) // self.block
        missing = [index for index in range(first, last + 1) if index not in self.blocks]
        if missing:
            self._download(missing[0], missing[-1])
        data = b"".join(self.blocks[index] for index in range(first, last + 1))
        offset = self.position - first * self.block
        self.position += count
        return data[offset:offset + count]

    def readinto(self, buffer):
        data = self.read(len(buffer))
        buffer[:len(data)] = data
        return len(data)


class Archive:
    """One of the Legislature's archives. `whole` archives are downloaded; the others are read a part at a time, and what is read is kept."""

    def __init__(self, library):
        self.library, self.url, self.name = library, library["url"], os.path.basename(library["url"])
        self.whole = library["kind"] == "ca-archive"
        self.now = published(self.url)
        self.keep = os.path.join(LIB, library["id"])
        self.zip = None
        note = os.path.join(self.keep, "PUBLISHED.json")
        if not (os.path.exists(note) and json.load(open(note, encoding="utf-8")) == self.now):
            shutil.rmtree(self.keep, ignore_errors=True)  # what was kept is of an earlier publication
        os.makedirs(self.keep, exist_ok=True)
        if self.whole:
            path = os.path.join(self.keep, self.name)
            if not os.path.exists(path):
                print(f"downloading {self.url} ({self.now['bytes']:,} bytes)")
                curl(["-o", path + ".part", self.url])
                if os.path.getsize(path + ".part") != self.now["bytes"]:
                    die(f"{self.url}: received {os.path.getsize(path + '.part'):,} bytes, not the {self.now['bytes']:,} announced")
                os.replace(path + ".part", path)
            self.zip = zipfile.ZipFile(path)
            self.identity = f"{self.name} of {self.now['last-modified']}, sha256:{sha256(path)}"
        else:
            self.identity = f"{self.name} of {self.now['last-modified']}, {self.now['bytes']} bytes, read in part"
        json.dump(self.now, open(note, "w", encoding="utf-8"))

    def member(self, name):
        if self.whole:
            return self.zip.read(name)
        kept = os.path.join(self.keep, name)
        if not os.path.exists(kept):
            if self.zip is None:
                self.zip = zipfile.ZipFile(io.BufferedReader(PartOfRemoteFile(self.url, self.now["bytes"]), buffer_size=1 << 16))
            open(kept, "wb").write(self.zip.read(name))
        return open(kept, "rb").read()

    def rows(self, table_name):
        for raw in io.TextIOWrapper(io.BytesIO(self.member(table_name)), encoding="utf-8", errors="replace", newline="\n"):
            yield [field.strip("`") for field in raw.rstrip("\n").split("\t")]

    def text_of(self, locator, history_wanted=None):
        """The words and the history of what the locator names: `CIV:1636`, a section of a code, or `20250SB57491CHP:1`, a section of a version of a bill."""
        first, second = locator.split(":", 1)
        if re.fullmatch(r"[A-Z]+", first):  # table LAW_SECTION_TBL: code, section, ..., [13] history, [14] the file of the text
            found = [row for row in self.rows("LAW_SECTION_TBL.dat") if len(row) > 14 and row[1] == first and row[2].rstrip(".") == second]
            if len(found) > 1 and history_wanted:
                found = [row for row in found if flat(row[13]) == history_wanted] or found
            if len(found) != 1:
                die(f"{locator}: the codes table of {self.name} has {len(found)} rows for it, not one" + "".join("\n    " + flat(row[13]) for row in found), 1)
            return caml_text(self.member(found[0][14]).decode("utf-8", "replace")), flat(found[0][13])
        found = [row for row in self.rows("BILL_VERSION_TBL.dat") if row and row[0] == first]  # [3] date, [4] action, then the file of the text
        if len(found) != 1:
            die(f"{locator}: the bill table of {self.name} has {len(found)} rows for it, not one", 1)
        text_file = next(field for field in found[0] if field.endswith(".lob"))
        sections = re.findall(r"(?s)<caml:BillSection\b.*?</caml:BillSection>", self.member(text_file).decode("utf-8", "replace"))
        if not 1 <= int(second) <= len(sections):
            die(f"{locator}: that version of the bill has {len(sections)} sections", 1)
        return caml_text(sections[int(second) - 1]), f"{found[0][4]} {found[0][3][:10]}"


# ---------------------------------------------------------------------------------------------------------- the tables

def read_tables():
    libraries = {row["id"]: row for row in table("libraries.tsv", ["id", "kind", "sha256", "url", "what"])}
    for library in libraries.values():
        if library["kind"] not in ("file", "ca-archive", "ca-archive-in-part"):
            die(f"libraries.tsv: {library['id']} has the kind {library['kind']!r}; the kinds are file, ca-archive and ca-archive-in-part")
        if (library["kind"] == "file") != bool(re.fullmatch(r"[0-9a-f]{64}", library["sha256"])):
            die(f"libraries.tsv: {library['id']}: a file is pinned by its SHA-256, and an archive that its publisher replaces has - there")
    quotations = table("quotations.tsv", ["document", "authority", "quotation"])
    for row in quotations:
        library = libraries.get(row["authority"].split(":", 1)[0])
        if library is None:
            die(f"quotations.tsv: {row['authority']} names a library that libraries.tsv does not have")
        if (library["kind"] == "file") == (":" in row["authority"]):
            die(f"quotations.tsv: {row['authority']}: a file is named by its id alone, and an archive by its id, a colon, and what is taken from it")
    return libraries, quotations, {row["authority"]: row for row in table("lock.tsv", LOCK_HEAD, may_be_absent=True)}


def copied(libraries, quotations):
    """The authorities that are copied into sources/: those of the Legislature's archives, whose address does not always hold the same file."""
    names = []
    for row in quotations:
        if libraries[row["authority"].split(":", 1)[0]]["kind"] != "file" and row["authority"] not in names:
            names.append(row["authority"])
    return names


def source_file(authority):
    library, locator = authority.split(":", 1)
    return f"sources/{library}/{locator.replace(':', '-')}.txt"


def words_of(libraries, authority):
    """The words of an authority, and whether they come from a printed page."""
    library = libraries[authority.split(":", 1)[0]]
    if library["kind"] == "file":
        return pinned_text(library)
    return open(os.path.join(HERE, source_file(authority)), encoding="utf-8").read(), False


# --------------------------------------------------------------------------------------------------------- the commands

def fetch(libraries, quotations, lock):
    for library in libraries.values():
        if library["kind"] == "file":
            print(f"{fetch_pinned(library):<10} {library['id']:<14} {library['what']}")
    return 0


def check(libraries, quotations, lock):
    failures, texts = [], {}
    for authority in copied(libraries, quotations):
        entry = lock.get(authority)
        path = os.path.join(HERE, source_file(authority))
        if entry is None or not os.path.exists(path):
            failures.append(f"{authority}: not copied into sources/ and lock.tsv. Run: make vendor")
        elif sha256(path) != entry["sha256"]:
            failures.append(f"{authority}: {entry['file']} is not the file that lock.tsv records. A copied authority is changed by `make vendor`, never by hand")
        else:
            texts[authority] = words_of(libraries, authority)
    for entry in lock.values():
        if entry["authority"] not in copied(libraries, quotations):
            failures.append(f"{entry['authority']}: in lock.tsv, and no quotation uses it")
    counted = {}
    for row in quotations:
        authority, document = row["authority"], os.path.join(ROOT, row["document"])
        label = f"{row['document']}: {authority}: \"{row['quotation'][:60]}{'...' if len(row['quotation']) > 60 else ''}\""
        if authority not in texts and libraries[authority.split(":", 1)[0]]["kind"] == "file":
            texts[authority] = words_of(libraries, authority)
        if not os.path.exists(document):
            failures.append(label + "\n    the document does not exist")
        elif not within(row["quotation"], open(document, encoding="utf-8").read()):
            failures.append(label + "\n    NOT IN THE DOCUMENT that is said to quote it")
        if authority in texts and not within(row["quotation"], *texts[authority]):
            failures.append(label + "\n    NOT IN THE AUTHORITY")
        counted[authority] = counted.get(authority, 0) + 1
    for authority, number in counted.items():
        print(f"{number:>3} quotation(s) of {authority}")
    for failure in failures:
        print("FAIL " + failure)
    print(f"{len(quotations)} quotations, {len(counted)} authorities, {len({row['document'] for row in quotations})} documents: " + (f"{len(failures)} FAILURE(S)" if failures else "every quotation is in its authority and in its document"))
    return 1 if failures else 0


def selftest(libraries, quotations, lock):
    """The check must refuse what is not a quotation. A check that accepted everything would otherwise pass unnoticed."""
    cases = [  # the quotation, the text, whether the text is of a printed page, and whether the quotation is in it
        ("has not personally", "has not\n\n        2\n\n\fpersonally", True, True),   # the number of a page, between two pages
        ("the claims made", " 12   the claims\n 13   made", True, True),              # the numbers of two lines of pleading paper
        ("out-of-state counsel", "out-of-\n 14   state counsel", True, True),        # a word divided after a hyphen, at the end of a line
        ("citations\u2014whether", "citations\u2014 whether", True, True),            # a word divided after a dash
        ("section of the act", "section 12 of the act", True, False),               # a number inside a line is part of the words
        ("the claims made", "the claims\n 123 made", True, False),                  # three digits are not the number of a line or of a page
        ("the claims made", "the claims\n 12 made", False, False),                  # no number is passed over in a text that is not a printed page
        ("\u201cintent\u201d is shown", 'that "intent"  is\nshown by', False, True),  # the shape of a quotation mark and the end of a line are not words
        ("intent is shown", "intent is not shown", False, False),                   # a word left out
    ]
    failures = [f"within({q!r}, {t!r}, printed_page={p}) should be {e}" for q, t, p, e in cases if within(q, t, p) != e]
    texts, changed, left_out = {}, 0, 0
    for row in quotations:
        if row["authority"] not in texts:
            texts[row["authority"]] = words_of(libraries, row["authority"])
        words = row["quotation"].split()
        size = lambda index: len(re.sub(r"\W", "", words[index]))
        longest = max(range(len(words)), key=size)
        if within(" ".join(words[:longest] + [words[longest][::-1] + "x"] + words[longest + 1:]), *texts[row["authority"]]):
            failures.append(f"{row['authority']}: accepted with the word {words[longest]!r} changed: \"{row['quotation'][:60]}\"")
        changed += 1
        if len(words) >= 3:  # without its first or its last word a quotation is a shorter quotation, so a word inside it is left out
            inner = max(range(1, len(words) - 1), key=size)
            if within(" ".join(words[:inner] + words[inner + 1:]), *texts[row["authority"]]):
                failures.append(f"{row['authority']}: accepted with the word {words[inner]!r} left out: \"{row['quotation'][:60]}\"")
            left_out += 1
    for failure in failures:
        print("FAIL " + failure)
    print(f"{len(cases)} cases of the matcher; {changed} quotations with a word changed, {left_out} with a word left out: "
          + (f"{len(failures)} FAILURE(S)" if failures else "each wrong quotation is refused"))
    return 1 if failures else 0


def from_archives(libraries, authorities, lock):
    archives, result = {}, {}
    for authority in authorities:
        library, locator = authority.split(":", 1)
        if library not in archives:
            archives[library] = Archive(libraries[library])
        text, history = archives[library].text_of(locator, lock.get(authority, {}).get("history"))
        result[authority] = (text, history, archives[library].identity)
    return result


def upstream(libraries, quotations, lock):
    changed = 0
    for authority, (text, history, identity) in from_archives(libraries, list(lock), lock).items():
        entry = lock[authority]
        mine = open(os.path.join(HERE, entry["file"]), encoding="utf-8").read()
        if flat(mine) == flat(text) and entry["history"] == history:
            print(f"unchanged  {authority:<34} {history}")
            continue
        changed += 1
        print(f"CHANGED    {authority}\n    history copied:    {entry['history']}\n    history published: {history}\n    in {identity}")
        for line in difflib.unified_diff(mine.splitlines(), text.splitlines(), "copied", "published", lineterm="", n=0):
            print("    " + line)
    print(f"{len(lock)} copied authorities: " + (f"{changed} CHANGED. Read the change, then accept it with: make vendor" if changed else "each is what the Legislature publishes now"))
    return 1 if changed else 0


def vendor(libraries, quotations, lock):
    today = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    lines = ["\t".join(LOCK_HEAD)]
    for authority, (text, history, identity) in from_archives(libraries, copied(libraries, quotations), lock).items():
        path = os.path.join(HERE, source_file(authority))
        os.makedirs(os.path.dirname(path), exist_ok=True)
        before = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        entry = lock.get(authority)
        if before == text + "\n" and entry and entry["history"] == history:
            lines.append("\t".join(entry[column] for column in LOCK_HEAD))  # nothing changed: the line keeps the day on which it was copied
            print(f"kept       {authority}")
            continue
        open(path, "w", encoding="utf-8").write(text + "\n")
        lines.append("\t".join([authority, source_file(authority), sha256(path), history, identity, today]))
        print(f"{'copied' if before is None else 'REPLACED'}   {authority:<34} {history}")
    open(os.path.join(HERE, "lock.tsv"), "w", encoding="utf-8").write("\n".join(lines) + "\n")
    return 0


if __name__ == "__main__":
    commands = {"fetch": fetch, "selftest": selftest, "check": check, "upstream": upstream, "vendor": vendor}
    if len(sys.argv) != 2 or sys.argv[1] not in commands:
        die(__doc__)
    sys.exit(commands[sys.argv[1]](*read_tables()))
