#!/usr/bin/env bash
# Rebuilds and re-runs everything from the repository's own files and the pinned sqlite-jdbc jar:
#   outline check -> compile (with negative compile tests) -> mapping report -> lift of the certification into SQLite ->
#   essays and the certification generated from the typed objects -> differential test -> checks of the regenerated Akoma Ntoso.
# Needs: Java 21 (javac), Python 3 with lxml, xmllint; network access to repo1.maven.org on first run (the jar is cached in lib/).
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
MATTER=docs/court-record/matters/platform-tos-constitutional-limits
AKN="$ROOT/$MATTER/rule-11-certification.akn.xml"
OUT="$HERE/build"; GEN="$HERE/generated"
SQLITE_VERSION=3.54.1.0
mkdir -p "$HERE/lib" "$OUT" "$GEN"
JAR="$HERE/lib/sqlite-jdbc-$SQLITE_VERSION.jar"
if [ ! -s "$JAR" ]; then curl -sS -m 120 -o "$JAR" "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/$SQLITE_VERSION/sqlite-jdbc-$SQLITE_VERSION.jar"; fi
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
JOPTS="-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8"

echo "== 1. the outline of Rule 11 is verbatim in the rule text"
python3 -I "$HERE/tools/check_outline.py" "$HERE/sources/frcp11.txt" "$HERE/src/resources/rule11-outline.tsv"

echo "== 2. compile the model (warnings are errors to look at)"
rm -rf "$OUT"/* && javac --release 21 -Xlint:all -d "$OUT" "$HERE"/src/rule11/*.java && cp "$HERE/src/resources/rule11-outline.tsv" "$OUT/"

echo "== 3. compile-time negative tests (each MUST fail to compile)"
for f in "$HERE"/src/negative/N*.java; do
  if javac --release 21 -cp "$OUT" -d "$OUT/neg" "$f" >/dev/null 2>&1; then echo "UNEXPECTED: $(basename "$f") compiled"; exit 1; else echo "refused as intended: $(basename "$f")"; fi
done

echo "== 4. the enumerated mapping of Rule 11 to Java kinds"
java $JOPTS -cp "$OUT" rule11.MappingReport > "$HERE/mapping.md"; tail -1 "$HERE/mapping.md"

echo "== 5. lift the certification into the relational instantiation"
rm -f "$HERE/data.sqlite"; (cd "$ROOT" && python3 -I "$HERE/tools/lift.py" "$MATTER/rule-11-certification.akn.xml" "$HERE/sql/schema.sql" "$HERE/data.sqlite" "$ROOT")

echo "== 6. generate the essays and the certification from the typed objects, with output-versus-object checks"
rm -rf "$GEN"/*; java $JOPTS -cp "$OUT:$JAR" rule11.Main "$HERE/data.sqlite" "$GEN" "$AKN" | tail -3

echo "== 7. differential test: seeded defects, database versus Java"
java $JOPTS -cp "$OUT:$JAR" rule11.Differential "$HERE/data.sqlite"

echo "== 8. independent checks of the regenerated Akoma Ntoso (OASIS AKN 3.0 schema)"
XSD="$HERE/lib/akn/akomantoso30.xsd"
if [ ! -s "$XSD" ]; then mkdir -p "$HERE/lib/akn"; B=https://docs.oasis-open.org/legaldocml/akn-core/v1.0/os/part2-specs/schemas; curl -sS -m 60 -o "$XSD" "$B/akomantoso30.xsd"; curl -sS -m 60 -o "$HERE/lib/akn/xml.xsd" "$B/xml.xsd"; fi
echo -n "libxml2: "; xmllint --noout --schema "$XSD" "$GEN/certification.akn.xml" 2>&1 | tail -1
echo -n "JDK Xerces: "; java "$HERE/tools/ValidateXsd.java" "$XSD" "$GEN/certification.akn.xml" 2>&1 | grep -v 'Picked up' | head -1
echo -n "Schematron: "; python3 -I "$HERE/tools/schematron_check.py" "$HERE/tools/rule11-min.sch" "$GEN/certification.akn.xml" | head -1
echo -n "references: "; python3 -I "$HERE/tools/resolve_refs.py" "$GEN/certification.akn.xml" "$ROOT/$MATTER" | head -1
python3 -I "$HERE/tools/roundtrip.py" "$AKN" "$GEN/certification.akn.xml" | tail -1
for x in "$GEN"/*.xhtml; do xmllint --noout "$x"; done && echo "all generated XHTML5 files are well-formed XML"
echo "DONE"
