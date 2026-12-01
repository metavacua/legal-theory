#!/usr/bin/env bash
# Rebuilds and re-runs everything from the repository's own files:
#   1  the outline of Rule 11 is verbatim in the rule text
#   2  build (compiler warnings are errors) and every test: unit, layering, compile-time, mapping, and the oracles on the control documents
#   3  the repository's certification is lifted into the relational model (SQLite)
#   4  the paper is read from the database and written as Markdown, XHTML and Akoma Ntoso, with two selections of it
#   5  independent checks of what was written (these do not use the Java code that wrote it)
# What is written is in generated/; the output of the checks is generated/checks.txt.
#
# Needs (README.md says what each is for): a JDK 21 and Maven (MVN=/path/to/mvn if it is not on the PATH), Python 3 with lxml, xmllint (libxml2), bash, curl and
# sha256sum; network access to Maven Central on the first run (the build, and the jars of jing, which tools/jing_check.sh pins and checksums), and to
# docs.oasis-open.org once for the Akoma Ntoso schema (kept in lib/, which is not committed).
# Optional: tools/vnu_check.sh downloads the W3C Nu HTML Checker, a larger pinned jar; it is run if RULE11_OPTIONAL=1.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
MATTER=docs/court-record/matters/platform-tos-constitutional-limits
MVN=${MVN:-mvn}
cd "$HERE"
# Paths are relative to this directory, so that the output of the checks does not depend on where the repository is.
DB=data.sqlite
GEN=generated
MATTER_DIR="../../$MATTER"
ORIGINAL="$MATTER_DIR/rule-11-certification.akn.xml"

step() { printf '\n== %s\n' "$*"; }

step "1. the outline of Rule 11 is verbatim in the rule text"
python3 -I tools/check_outline.py

# The OASIS schema for Akoma Ntoso is an input of the tests as well as of step 5d, so it is fetched before the build (lib/ is not committed).
XSD=lib/akn/akomantoso30.xsd
if [ ! -s "$XSD" ]; then
  mkdir -p lib/akn
  BASE=https://docs.oasis-open.org/legaldocml/akn-core/v1.0/os/part2-specs/schemas
  curl -sS -m 60 -o "$XSD" "$BASE/akomantoso30.xsd"
  curl -sS -m 60 -o lib/akn/xml.xsd "$BASE/xml.xsd"
fi

step "2. build, then every test"
"$MVN" -B -q verify
cp target/generated/mapping.md mapping.md
echo "mapping.md written from the annotations of the compiled classes ($(grep -c '^| ' mapping.md) table rows)"

step "3. lift the repository's certification into the relational model"
rm -f "$DB"
(cd "$ROOT" && python3 -I "$HERE/tools/lift.py" "$MATTER/rule-11-certification.akn.xml" "$HERE/sql/schema.sql" "$HERE/$DB" "$ROOT")

step "4. read the paper from the database and write it, and two selections of it"
"$MVN" -B -q dependency:build-classpath -Dmdep.outputFile=target/runtime-classpath.txt -DincludeScope=runtime
rm -rf "$GEN"
mkdir -p "$GEN"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "target/classes:$(cat target/runtime-classpath.txt)" io.github.metavacua.rule11.app.Main \
  "$DB" "$GEN" "$ORIGINAL" "$ROOT" "$MATTER" mclean P1 certification \
  "on-the-record=record=Certification under Federal Rule of Civil Procedure 11(b), as it concerns the record of use" \
  "on-the-restraint-and-disclosure=restraint,disclosure=Certification under Federal Rule of Civil Procedure 11(b), as it concerns the restraint and its disclosure"
mkdir -p "$GEN/fixtures"
cp target/fixture-documents/* target/fixture-documents-akn/* "$GEN/fixtures/"

{
  step "5a. the structure that Rule 11 specifies, and the state of the paper, in every XHTML document (RELAX NG by lxml, xmllint and jing, Schematron on two XSLT engines, a structure check)"
  python3 -I tools/structure_check.py --all "$GEN"/*.xhtml "$GEN"/fixtures/*.xhtml
  echo "-- the Schematron rules of the XHTML (tools/rule11-xhtml.sch) on the JDK's own XSLT engine; lxml's, which is libxslt, has just run the same ISO skeleton on them"
  java tools/Schematron.java tools/rule11-xhtml.sch "$GEN"/*.xhtml "$GEN"/fixtures/*.xhtml 2>&1 | grep -v 'Picked up'
  echo "-- the RELAX NG grammar by jing, an implementation that shares no code with libxml2 (which lxml and xmllint are two builds of)"
  tools/jing_check.sh "$GEN"/*.xhtml "$GEN"/fixtures/*.xhtml

  step "5b. the documents against the database they were made from"
  python3 -I tools/db_check.py "$GEN/certification.xhtml" "$DB" P1
  python3 -I tools/db_check.py "$GEN/certification-on-the-record.xhtml" "$DB" P1 --subset --topics record
  python3 -I tools/db_check.py "$GEN/certification-on-the-restraint-and-disclosure.xhtml" "$DB" P1 --subset --topics restraint,disclosure

  step "5c. the checks themselves: defects made in the controls (declared mutations, and a sample of the generic mutants) must be rejected by the oracles that should see them"
  python3 -I tools/mutate.py --seed 7 | tail -4

  step "5d. Akoma Ntoso: the OASIS schema (libxml2 and the JDK), the rules the schema cannot state (Schematron, on two XSLT engines), the words (against the XHTML), references, content preserved"
  AKN=("$GEN"/*.akn.xml "$GEN"/fixtures/*.akn.xml)
  echo "-- the OASIS schema, by libxml2 (xmllint), on the paper, its selections and the six controls"
  xmllint --noout --schema "$XSD" "${AKN[@]}" 2>&1
  echo "-- the OASIS schema, by the JDK's own validator"
  java tools/ValidateXsd.java "$XSD" "${AKN[@]}" 2>&1 | grep -v 'Picked up'
  echo "-- the Schematron rules of the Akoma Ntoso (spec/rule11-akn.sch) on lxml's engine (libxslt)"
  python3 -I tools/schematron_check.py spec/rule11-akn.sch "${AKN[@]}"
  echo "-- the same rules on the JDK's own XSLT engine (XSLTC)"
  java tools/Schematron.java spec/rule11-akn.sch "${AKN[@]}" 2>&1 | grep -v 'Picked up'
  echo "-- the Akoma Ntoso against the XHTML of the same paper (whose words the oracles of the rule have checked), node by node and sentence by sentence"
  python3 -I tools/akn_vs_xhtml.py --root "$ROOT" --matter "$MATTER" "${AKN[@]}"
  echo "-- the references of the paper and its selections, from the directory of each file (the controls link to placeholders: their matter does not exist)"
  python3 -I tools/resolve_refs.py "$GEN"/*.akn.xml
  echo "-- what the original certification says and the regenerated one says: the same, but for the differences that spec/roundtrip-expected.tsv lists"
  python3 -I tools/roundtrip.py --expected spec/roundtrip-expected.tsv "$ORIGINAL" "$GEN/certification.akn.xml"

  if [ "${RULE11_OPTIONAL:-0}" = 1 ]; then
    step "5e. optional: the W3C Nu HTML Checker"
    tools/vnu_check.sh "$GEN"/*.xhtml || true
  fi
  echo; echo DONE
} 2>&1 | tee "$GEN/checks.txt"
