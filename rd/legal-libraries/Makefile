# Legal libraries as dependencies of the repository's documents. README.md says what each target is for.
TOOL = python3 -I tools/legal_libs.py

.PHONY: check deps upstream vendor clean

# Every quotation is in its authority and in the document that quotes it. This is the target to run before a document is filed or merged.
# It first shows that the check refuses a quotation with a word changed or left out.
check: deps
	$(TOOL) selftest
	$(TOOL) check

# Downloads the pinned files into lib/ (not committed). A file whose checksum is not the pinned one is refused.
deps:
	$(TOOL) fetch

# The statutes copied into sources/ are still what the Legislature publishes. Fails, and shows the change, if one was amended.
upstream:
	$(TOOL) upstream

# Copies the statutes again from the Legislature's archives, and writes lock.tsv. Run it after reading what `make upstream` reports, or after adding a statute to quotations.tsv.
vendor:
	$(TOOL) vendor

clean:
	rm -rf lib
