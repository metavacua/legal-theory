# legal-theory

This repository is a semi-formal collection of findings of fact supporting arguments in legal controversies of clear merit. The controversies concern persons, their bodies, their work, and their expressions: labor and employment law, cooperative investment and patron securities law, and free expression and First Amendment law — each situated within California jurisdiction and engaging federal and constitutional dimensions where applicable. Intellectual property law is not a separate domain here but runs through all of these, governing the fixed expressions — writings, images, programs, and other media — that labor, investment, and expression claims are made against. The bodily autonomy questions concern whether a person may be treated as property and who exercises authority over the body and its expressions; this intersects with each domain.

The author writes with standing in multiple concurrent capacities: as an individual party, as a member of affected classes, as a member of the public, as a constituent, and as a state and federal citizen. Specific duties, obligations, and responsibilities attach to identified entities in each controversy addressed. These are not academic exercises or idle speculation.

The collection is organized around a jurisdictional hierarchy — federal constitutional, California constitutional, federal and state statutes, and municipal — reflecting which institution has authority to decide each question. Court-record, legislative proposal, and executive petition documents are maintained separately.

See [docs/index.md](docs/index.md) for a full listing of matters, theory, and proposals.

<!-- law-library -->
The 29 California codes and the California Constitution, copied from the Legislature's archive `pubinfo_2027.zip` as downloaded on 2026-12-30, are in [src/law/us-ca/](src/law/us-ca/README.md). Some sections take effect after that date. To read them as pages that follow the Legislature's own table of contents, start at [law/us-ca/](law/us-ca/README.md). See also the [table of contents](src/law/us-ca/README.md#table-of-contents) and the [front matter](src/law/us-ca/README.md): the source archive, its date and SHA-256, effective dates, how to find and quote a section, and how the copy is arranged.

Both folders are made by programs and are not edited by hand: `tools.vendor` copies the sections, `tools.render_md` writes the pages and the front matter, and `tools.check_tree` checks the pages against the sections. Each is run as `python3 -E -s -m tools.<name>`, which prints its usage. They need what [requirements-dev.txt](requirements-dev.txt) lists, pandoc 3.1.3 included. To run the tests: `python3 -I -m unittest discover -s tests -t .`
<!-- /law-library -->

The collection is presented before a candid world — published as a matter of public record, available for citation and public argument. All works are copyright Ian D.L.N. McLean and licensed under Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0).

---

*This repository publishes general legal information and analysis. Nothing here constitutes legal advice; nothing here applies the law to any reader's individual circumstances. The author writes in pro se and public-interest capacities and is not an attorney.*
