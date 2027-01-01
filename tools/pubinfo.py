"""Read the California Legislature's pubinfo archive and its law tables.

The tables are tab-separated; text fields are quoted with backticks; an absent value is NULL.
Column positions are as read in pubinfo_2027.zip; the names are those of the Legislature's
table definitions as understood here, to be confirmed against its documentation.
"""
import io
import urllib.request
import zipfile

URL = 'https://downloads.leginfo.legislature.ca.gov/pubinfo_2027.zip'
TABLES = ('CODES_TBL.dat', 'LAW_SECTION_TBL.dat', 'LAW_TOC_TBL.dat', 'LAW_TOC_SECTIONS_TBL.dat')

# LAW_SECTION_TBL
(S_ID, S_CODE, S_SECTION, S_OP_STATUTES, S_OP_CHAPTER, S_OP_SECTION, S_EFFECTIVE, S_VERSION_ID,
 S_DIVISION, S_TITLE, S_PART, S_CHAPTER, S_ARTICLE, S_HISTORY, S_LOB, S_ACTIVE) = range(16)
# LAW_TOC_TBL
(T_CODE, T_DIVISION, T_TITLE, T_PART, T_CHAPTER, T_ARTICLE, T_HEADING, T_ACTIVE) = range(8)
T_SEQUENCE, T_LEVEL, T_POSITION, T_TREEPATH, T_HAS_SECTIONS, T_HISTORY = 10, 11, 12, 13, 14, 15
# LAW_TOC_SECTIONS_TBL
TS_ID, TS_CODE, TS_TREEPATH, TS_SECTION, TS_SEQUENCE, TS_DISPLAY = range(6)
TS_VERSION_ID = 11


def parse_table(data):
    """Rows of a table given as bytes: each field with its backticks removed; NULL stays 'NULL'."""
    rows = []
    for line in data.decode('utf-8').split('\n'):
        line = line.rstrip('\r')
        if line:
            rows.append([f[1:-1] if len(f) >= 2 and f[0] == f[-1] == '`' else f for f in line.split('\t')])
    return rows


def read_table(path):
    with open(path, 'rb') as f:
        return parse_table(f.read())


def section_number(field):
    """'515.5.' -> '515.5'; the Civil Code's '[671.]' -> '671'."""
    return field.strip('[]').rstrip('.')


class RemoteFile(io.RawIOBase):
    """A file on an HTTP server read by range requests, so a zip's members can be read without downloading it."""
    HEADERS = {'User-Agent': 'curl/8.5.0', 'Accept': '*/*'}  # the server refuses Python's default client

    def __init__(self, url):
        self.url, self.pos = url, 0
        head = urllib.request.urlopen(urllib.request.Request(url, method='HEAD', headers=self.HEADERS), timeout=60)
        self.size = int(head.headers['Content-Length'])

    def seekable(self):
        return True

    def readable(self):
        return True

    def tell(self):
        return self.pos

    def seek(self, offset, whence=0):
        self.pos = offset if whence == 0 else self.pos + offset if whence == 1 else self.size + offset
        return self.pos

    def readinto(self, b):
        if self.pos >= self.size:
            return 0
        end = min(self.size, self.pos + len(b)) - 1
        request = urllib.request.Request(self.url, headers=dict(self.HEADERS, Range='bytes=%d-%d' % (self.pos, end)))
        data = urllib.request.urlopen(request, timeout=120).read()
        b[:len(data)] = data
        self.pos += len(data)
        return len(data)


def open_archive(location):
    """A local path to the zip, or its URL (read by range requests)."""
    if location.startswith('https://'):
        return zipfile.ZipFile(io.BufferedReader(RemoteFile(location), buffer_size=1 << 20))
    return zipfile.ZipFile(location)
