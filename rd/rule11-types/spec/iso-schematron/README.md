# ISO Schematron, the XSLT 1.0 implementation

These four stylesheets are the reference implementation of ISO/IEC 19757-3 (Schematron) as a pipeline of XSLT 1.0 stylesheets, by Rick Jelliffe and the Academia Sinica Computing
Center. They are **data that the checks read, not code of this project**: they are copied unchanged, and nothing here is derived from them.

| File | Stage of the pipeline |
|---|---|
| `iso_dsdl_include.xsl` | 1. includes the parts of a schema into one |
| `iso_abstract_expand.xsl` | 2. expands abstract patterns into real ones |
| `iso_svrl_for_xslt1.xsl` | 3. compiles the schema into a stylesheet that writes SVRL (it imports the skeleton below) |
| `iso_schematron_skeleton_for_xslt1.xsl` | the skeleton that stage 3 is built on |

The fourth stage runs the stylesheet that stage 3 wrote on the document being checked; what it writes is SVRL (the Schematron Validation Report Language), in which
each `failed-assert` is a rule that the document breaks. `readme.txt` is the readme that came with the stylesheets, as it was.

## Where they come from

From the lxml installation on the machine that made this directory: `lxml/isoschematron/resources/xsl/iso-schematron-xslt1/` (lxml 6.1.3), where lxml keeps them to run
Schematron. They are copied byte for byte; `SHA256SUMS` has the checksum of each (`sha256sum -c SHA256SUMS`, and `IsoSchematronStylesheetsTest` checks it as part of the build). The
licence of each is in a comment at the head of the file (MIT for `iso_abstract_expand.xsl`, the zlib licence for the others); `LICENSE.txt` copies those comments, verbatim.
The licence asks that an altered copy be plainly marked as altered; these are not altered.

## What runs them

* `tools/Schematron.java` runs the pipeline on the JDK's own XSLT 1.0 processor (XSLTC, `javax.xml.transform`), with nothing else.
* `tools/schematron_check.py` runs the same stylesheets with lxml, whose XSLT processor is libxslt.

The two are independent XSLT engines running one skeleton. What is independent is the engine, not the Schematron compiler: a defect in these stylesheets would be in both. They
agree on every document and mutant that the tests compare (`SchematronEnginesTest`), and they did not at first: the JDK's processor takes the farthest node for
`ancestor::x[p][1]`, where XPath 1.0 and libxslt take the nearest, and `tools/rule11-xhtml.sch` now writes `(ancestor::x[p])[last()]`, which both read the same way.
