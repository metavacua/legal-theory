#!/usr/bin/env bash
# Checks the generated XHTML with the W3C Nu HTML Checker (vnu): a validator of conformance to HTML5 that is neither ours nor libxml2.
#
# Usage: tools/vnu_check.sh [DOCUMENT.xhtml...]       (default: the control documents in target/fixture-documents, written by FixtureDocumentsTest)
#
# It downloads the checker once, into lib/ (which is not committed), from the npm package vnu-jar, whose tarball holds the runnable jar. The download is
# pinned to a version and to the SHA-512 of the tarball, and is refused if the checksum is not the pinned one. Needs: bash, curl, tar, sha512sum, java.
# Exit status: 0 if vnu finds no error, 1 if it finds an error, 2 if the checker cannot be fetched or verified.
#
# vnu reports errors, which fail this script, and warnings, which are advice and are only counted. The documents of this project draw the warning
# "Section lacks heading" for each paragraph that has no heading (the identity, the signer, the signed and unsigned paragraphs, ...), because a paragraph
# is a section; and "Consider using the h1 element as a top-level heading only", for the title inside the identity section.
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
VERSION=26.11.28
URL="https://registry.npmjs.org/vnu-jar/-/vnu-jar-${VERSION}.tgz"
SHA512=638e56f42d7f1d799f3c8c41121d9f63e1f9b093149b0ac5e6a17107603315358ef0d8f598ecb89414fccdc0765a9794bc9a254285c67b1b208bffe7f9b7a73c
JAR="$ROOT/lib/vnu-${VERSION}.jar"

if [ ! -s "$JAR" ]; then
  mkdir -p "$ROOT/lib"
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  curl -fsS -m 300 -L -o "$TMP/vnu-jar.tgz" "$URL" || { echo "cannot download $URL" >&2; exit 2; }
  echo "$SHA512  $TMP/vnu-jar.tgz" | sha512sum -c - >/dev/null 2>&1 || { echo "the checksum of $URL is not the pinned one: refusing it" >&2; exit 2; }
  tar -xzf "$TMP/vnu-jar.tgz" -C "$TMP" package/build/dist/vnu.jar
  mv "$TMP/package/build/dist/vnu.jar" "$JAR"
fi

if [ "$#" -gt 0 ]; then FILES=("$@"); else FILES=("$ROOT"/target/fixture-documents/*.xhtml); fi
if [ ! -e "${FILES[0]}" ]; then echo "no documents to check: run the JUnit test FixtureDocumentsTest first, or name the documents" >&2; exit 2; fi

# vnu writes its findings to standard error; JAVA_TOOL_OPTIONS makes the JVM announce itself there too
OUT=$(java -jar "$JAR" "${FILES[@]}" 2>&1 | grep -v '^Picked up' || true)
ERRORS=$(printf '%s\n' "$OUT" | grep -c ': error' || true)
WARNINGS=$(printf '%s\n' "$OUT" | grep -c ': info warning\|: warning' || true)
printf '%s\n' "$OUT" | grep ': error' || true
echo "vnu ${VERSION}: ${#FILES[@]} document(s), ${ERRORS} error(s), ${WARNINGS} warning(s) (advice)"
[ "$ERRORS" -eq 0 ]
