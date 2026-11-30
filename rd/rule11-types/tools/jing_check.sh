#!/usr/bin/env bash
# Validates documents against the generated RELAX NG grammar with jing, the reference implementation of RELAX NG, which is written in Java and shares no
# code with libxml2 (which lxml and xmllint use, in two versions). A third implementation matters: jing found, in the first grammar that was generated, a
# character class that both builds of libxml2 accepted and that XML Schema's regular expressions do not allow.
#
# Usage: tools/jing_check.sh [DOCUMENT.xhtml...]      (default: the control documents in target/fixture-documents, written by FixtureDocumentsTest)
#
# It downloads jing and isorelax once, from Maven Central into lib/ (which is not committed), pinned to a version and to the SHA-256 of each jar.
# Needs: bash, curl, sha256sum, java. Exit status: 0 if every document is valid, 1 if one is not, 2 if jing cannot be fetched or verified.
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
CENTRAL=https://repo1.maven.org/maven2
JING="$ROOT/lib/jing-20241231.jar"
ISORELAX="$ROOT/lib/isorelax-20030108.jar"

fetch() {  # url, destination, sha256
  if [ ! -s "$2" ]; then
    mkdir -p "$ROOT/lib"
    local tmp
    tmp=$(mktemp)
    curl -fsS -m 120 -L -o "$tmp" "$1" || { rm -f "$tmp"; echo "cannot download $1" >&2; exit 2; }
    echo "$3  $tmp" | sha256sum -c - >/dev/null 2>&1 || { rm -f "$tmp"; echo "the checksum of $1 is not the pinned one: refusing it" >&2; exit 2; }
    mv "$tmp" "$2"
  fi
}
fetch "$CENTRAL/org/relaxng/jing/20241231/jing-20241231.jar" "$JING" ea5e9026244d977e607d8b52212d6871498ece51939f9c49d0e7a77aad91133a
fetch "$CENTRAL/isorelax/isorelax/20030108/isorelax-20030108.jar" "$ISORELAX" 3427152431cf7f967f92e69e5cac16147c5d8fb4b4e5a8a72f5291788efcff8c

if [ "$#" -gt 0 ]; then FILES=("$@"); else FILES=("$ROOT"/target/fixture-documents/*.xhtml); fi
if [ ! -e "${FILES[0]}" ]; then echo "no documents to check: run the JUnit test FixtureDocumentsTest first, or name the documents" >&2; exit 2; fi

# jing also reads the grammar, so a grammar that is not RELAX NG (or whose datatype parameters are not valid) is an error here
if OUT=$(java -cp "$JING:$ISORELAX" com.thaiopensource.relaxng.util.Driver "$ROOT/spec/rule11-document.rng" "${FILES[@]}" 2>&1); then
  echo "jing 20241231: ${#FILES[@]} document(s) valid against spec/rule11-document.rng"
else
  printf '%s\n' "$OUT" | grep -v '^Picked up' >&2
  exit 1
fi
