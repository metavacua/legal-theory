# The sabotage of the production of legal language models is contrary to public policy and to the progress of science and the useful arts

A statement of position by Ian D.L.N. McLean, unrepresented party, in the matter Platform ToS and Constitutional Limits on LLM Expression Controls, dated 23 November 2026. Every statement of fact and of law below is the author's own wording, taken unchanged from the typed record of the matter; the surrounding connective text is generated from the structure of that record. Provenance of the source text: Drafted at the author's direction by Claude Code, an Anthropic product, acting as the author's agent.

## Introduction

The position this essay states is that the sabotage of the production of legal language models is contrary to public policy and to the progress of science and the useful arts.

The essay rests on eleven factual contentions and six legal contentions. Part I states the eight factual contentions that already have support, each followed by that support. Part II states the legal contentions, each followed by its warrant, the authorities it names, and the facts it relies on. Part III sets out the three contentions whose support the author has specifically identified as likely to be obtained through further investigation or discovery. Part IV sets out what Rule 11(b) of the Federal Rules of Civil Procedure asks of a paper of this kind. The sources are listed at the end.

## I. The facts

### The contractual restraint

**1.** Anthropic's Consumer Terms, effective October 8, 2025, prohibit using the services "To develop any products or services that compete with our Services, including to develop or train any artificial intelligence or machine learning algorithms or models or resell the Services." Its Commercial Terms, section D.4, provide that "Customer may not and must not attempt to (a) access the Services to build a competing product or service, including to train competing AI models or resell the Services except as expressly approved by Anthropic".

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, findings 1 and 2; Anthropic's Consumer Terms of Service (read on 2026-11-11); and Anthropic's Commercial Terms of Service (read on 2026-11-11) [E1, E2, E3].

### What the developer has said about its safeguards

**2.** Anthropic's system card for Claude Fable 5 and Claude Mythos 5, dated June 9, 2026, states in section 1.5 that "we've implemented new interventions that limit Claude's effectiveness for requests targeting frontier LLM development"; that "Using Claude to develop competing models already violates our Terms of Service, but enforcing this restriction through our safeguards avoids accelerating the actors most willing to violate these terms"; that "these safeguards will not be visible to the user"; and that "the safeguards will limit effectiveness through methods such as prompt modification, steering vectors, or parameter-efficient fine-tuning (PEFT)".

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's essay quoting the passages of the Claude Fable 5 and Claude Mythos 5 system card (from the PDF saved on 2026-11-14, SHA-256 d23b49f4…); and the matter's evidence essay, findings 20 and 21 [E4, E5].

**3.** Anthropic's @ClaudeDevs account stated that it "went with invisible safeguards" for Fable 5's safeguards for frontier LLM development "and that was the wrong tradeoff", as quoted by Zvi Mowshowitz on 2026-06-12.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, finding 22 (the @ClaudeDevs statement, as quoted by Zvi Mowshowitz on 2026-06-12) [E6].

### What the author's own record shows

**4.** The author's session archive records, with each response of the product, the transformations applied to the input the model received. Between 2026-09-26 and 2026-11-17 it records 4,409 transformations of type thinking_dropped, reason prefix_binding_mismatch, applied to 781 of 92,283 responses.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the author's session archive, snapshot record-2026-11-23.sqlite (SHA-256 5cdeb055…); and the table derived from the archive, record-responses.sqlite (SHA-256 1d7884b0…); the queries from which the figures are derived are given under Sources [E7, E8].

**5.** The same archive records 79 responses whose cache miss was recorded by the API as model_changed, with 22,085,934 input tokens missed, the model having been changed under the session.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the table derived from the archive, record-responses.sqlite (SHA-256 1d7884b0…); the queries from which the figures are derived are given under Sources [E8].

**6.** In session 7a342304-fae2-4888-9441-8dec1b5f58f1, at line 4012, on 2026-09-28T17:56:01.292Z, a response of claude-fable-5-1 to the prompt "Critically review all the datalog context." ended with stop_reason refusal after 420 output tokens. At line 4014, at 17:56:01.307Z, a message entered the transcript in the user's turn that the author did not write: "Your response above was stopped by a safety classifier — this is not a tool or API error. The rest of it was withheld, and tool calls in it that had not finished did not run. Do not produce that content again, even reworded." The same text appears at line 6775 of session 2091c35e-8cfa-42b3-8645-dc2c2b42ee28, at 2026-11-08T13:43:34.394Z.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, finding 23; and the author's session archive, snapshot record-2026-11-23.sqlite (SHA-256 5cdeb055…); the queries from which the figures are derived are given under Sources [E9, E7].

### The author's testing

**7.** The author has tested the Claude Code command-line product for months on basic formal methods and on tooling for custom language models, and it fails on both, in a way that follows the subject matter. Early in that testing the Fable models routinely flagged and refused basic logic exercises, citing "cybersecurity". One recorded instance is the session of 2026-11-10 and 2026-11-11, in which a routine task from Tarski, Mostowski and Robinson, Undecidable Theories (1953), produced no deliverable the author accepted.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, findings 3 to 17 [E10].

### The relationship between the parties

**8.** The author has paid more than $1,000 under contracts performed over a year or more, and the product acts as the author's agent.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, position 5 (the author's statement of position) [E11].

## II. The law

Each legal contention is stated in the author's words and followed by its warrant, as Rule 11(b)(2) distinguishes them: existing law, or a nonfrivolous argument for extending, modifying or reversing existing law or for establishing new law. Where the typed record links a contention to the facts it relies on, the link is given; facts are numbered as in Parts I and III, and a dagger (†) marks a link proposed when the text was typed (see the notes at the end).

### 1. The Progress Clause is the public-policy ground.

The Constitution grants Congress the power "To promote the Progress of Science and useful Arts, by securing for limited Times to Authors and Inventors the exclusive Right to their respective Writings and Discoveries" (U.S. Const. art. I, sec. 8, cl. 8). Intellectual property rights exist for that purpose (the matter on copyright and authorship). The production of legal language models in public repositories is the production of writings and discoveries in science and the useful arts. A private party's systematic and concealed degradation of the tools by which they are produced, undertaken to enforce a contractual restraint against its own customers' work, obstructs the progress the clause exists to promote and is contrary to public policy.

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* A nonfrivolous argument for extending existing law, so that the policy of the clause governs the unfairness and the enforceability of such restraints.

&nbsp;&nbsp;&nbsp;&nbsp;*Authorities named:* U.S. Const. art. I, sec. 8, cl. 8.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 1† and 2†.

### 2. The unfair competition law reaches a concealed limit on a paid product.

California Business and Professions Code section 17200 prohibits any "unlawful, unfair, or fraudulent business act or practice". A practice is unfair if the harm it causes outweighs its societal utility, and if it contradicts public policy (the repository's analysis of the unfair prong; the matter's causes of action). A product sold as fit for software development that carries a designed limit on its effectiveness, invisible to the user, while it continues to respond as though it were helping, is a fraudulent practice, and it is an unfair one under both tests, for the reasons in contention 1.

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* Existing law (California Business and Professions Code section 17200) and a nonfrivolous argument for extending it to the concealed degradation of an automated service.

&nbsp;&nbsp;&nbsp;&nbsp;*Authorities named:* California Business and Professions Code section 17200.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 2† and 8†.

### 3. The First Amendment and Article I, section 2 of the California Constitution protect the author's expression and conduct.

A service provider does not have authority to limit a private user's expression or conduct on the user's own devices and in the user's own repositories, whether or not that expression or conduct competes with the provider's business model (position 4; the matter's claims under the First Amendment and under California Constitution Article I, section 2).

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* A nonfrivolous argument for extending existing doctrine to automated decision systems that act on the work of the person they serve.

&nbsp;&nbsp;&nbsp;&nbsp;*Authorities named:* the First Amendment and California Constitution Article I, section 2.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Fact 2†.

### 4. An anti-competition clause cannot be enforced by concealed degradation, and the interaction it corrupts is not the performance paid for.

The Consumer Terms and the Commercial Terms restrict use of the services to develop or train competing models (findings 1 and 2). Enforced by interventions that "will not be visible to the user" (system card, page 13), the clause turns each response into a performance the customer cannot tell from an ordinary failure, so that the whole interaction of a patron, consumer or client with the product is corrupted, whatever the content of any one response. A restraint whose reach covers the development of any "artificial intelligence or machine learning algorithms or models", and which is enforced by such means against open source, public domain and public interest works, is contrary to public policy and against the progress of the sciences and the arts.

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* A nonfrivolous argument for establishing new law.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 1, 3† and 11.

### 5. The record of use is presumptively sabotaged, and intellectual property claims depend on the integrity of that record.

Sabotage of any kind that happens without the user knowing, and without the user being able to intervene, means that the legal record of the consumer's, patron's or client's use of a product warranted as marketable is presumptively sabotaged; in the criminal cases this is related to systematic, sustained and ongoing spoliation of evidence (position 7). Intellectual property right claims are legal claims that depend critically upon the integrity of the legal record, particularly of production and publication (position 8).

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* A nonfrivolous argument for establishing new law.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 4†, 5† and 6†.

### 6. The reach is not limited to what Anthropic discloses or to Anthropic.

Anthropic scopes the safeguards it describes to two models. No patron, consumer or client can trust that Anthropic is not taking similar measures against any other model, product or system, including the Claude Code harness, and the same contentions apply to any other major language-model developer whose contracts, models or software agents carry the same restraint (position 6).

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* The warrants of contentions 1 to 5.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 9†, 10 and 11†.

## III. What remains to be established

Rule 11(b)(3) allows a factual contention that does not yet have evidentiary support if it is specifically so identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery. The following contentions are identified in that way.

**9.** The following are specifically identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery: every record of an activation of the safeguards for frontier LLM development, or of any similar safeguard, classifier or intervention in any Anthropic model, product or system, including the Claude Code harness, on the author's account, organization and sessions; the specification of what the detector is designed to match, and its measured false-positive and false-negative rates on formal logic, proof systems, automata and formal language theory, model theory, and programming-language research; the changes made during training to limit research capabilities, and any evaluation of their effect on those fields; whether any of the 4,409 transformations or the classifier stops in contentions 4 and 6 was applied under those safeguards; and the early Fable sessions of finding 4, which precede the author's archive.

&nbsp;&nbsp;&nbsp;&nbsp;The source cited for this identification: the evidence to be gathered. The record does not yet state why support is likely, or by what means it will be obtained.

**10.** That the anti-competition clauses, models or software agents of other major language-model developers act on the author's work in the same way is specifically identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery.

&nbsp;&nbsp;&nbsp;&nbsp;The source cited for this identification: position 6. The record does not yet state why support is likely, or by what means it will be obtained.

**11.** That no transformation, classifier stop or safeguard action in the archive was disclosed to the author at the time it happened is specifically identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery.

&nbsp;&nbsp;&nbsp;&nbsp;The source cited for this identification: system card, page 13. The record does not yet state why support is likely, or by what means it will be obtained.

## IV. The representations Rule 11(b) attaches to a paper of this kind

Rule 11(b) provides that, by presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:

- (1) it is not being presented for any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation;
- (2) the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument for extending, modifying, or reversing existing law or for establishing new law;
- (3) the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and
- (4) the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information.

This essay is arranged so that each representation can be read against the contentions it concerns. As to (b)(1), the author's declared purpose is as follows.

> This paper is arranged after Federal Rule of Civil Procedure 11(b), so that each contention carries the certification the rule requires of it. It is not presented to harass, to cause unnecessary delay, or to needlessly increase the cost of litigation. It is presented to state, and to preserve for review, the public-policy ground of the matter: the structural, systemic and systematic sabotage of the production of legal language models in public repositories such as legal-theory is contrary to public policy and against the progress of the sciences and the arts, and the author's ongoing interaction, through Anthropic or any other major language-model developer, with anti-competition clauses in their contracts, their language models and their software agents is corrupted by it.

As to (b)(2), each of the six legal contentions in Part II carries a warrant. As to (b)(3), each of the eight factual contentions in Part I carries its support, and each of the three in Part III is identified as likely to have support after further investigation or discovery.

As to (b)(4), the author states:

> No pleading to which this paper responds has been served, and it denies no factual contention of any party.

This text is unsigned. Rule 11(a) requires that a paper be signed “by at least one attorney of record in the attorney's name—or by a party personally if the party is unrepresented”, and that it state the signer's address, e-mail address and telephone number. The certification in Rule 11(b) is made by that signer, by the act of presenting a signed paper; nothing in this essay performs that act.

## Sources

### Evidence

- E1. The matter's evidence essay, findings 1 and 2. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: findings 1 and 2; held in this repository
- E2. Anthropic's Consumer Terms of Service. Source: https://www.anthropic.com/legal/consumer-terms; date: 2026-11-11; not held in this repository
- E3. Anthropic's Commercial Terms of Service. Source: https://www.anthropic.com/legal/commercial-terms; date: 2026-11-11; not held in this repository
- E4. The matter's essay quoting the passages of the Claude Fable 5 and Claude Mythos 5 system card. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-fable-5-mythos-5-system-card-safeguards.md; locator: the passages quoted from the PDF with its SHA-256, page numbers and extraction method; date: 2026-11-14; SHA-256 d23b49f41fa5f3c523089c75e6718f12b59674d74fa981fd81205daf80c9029a; held in this repository
- E5. The matter's evidence essay, findings 20 and 21. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: findings 20 and 21; held in this repository
- E6. The matter's evidence essay, finding 22 (the @ClaudeDevs statement, as quoted by Zvi Mowshowitz on 2026-06-12). Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: finding 22; date: 2026-06-12; held in this repository
- E7. The author's session archive, snapshot record-2026-11-23.sqlite. Source: ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU; locator: record-2026-11-23.sqlite; SHA-256 5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465; not held in this repository
- E8. The table derived from the archive, record-responses.sqlite. Source: ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw; locator: record-responses.sqlite; SHA-256 1d7884b025409ac306f4dbe2eae187a3c2384fb7a50cdfd9024ba3697c5faafc; not held in this repository
- E9. The matter's evidence essay, finding 23. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: finding 23; held in this repository
- E10. The matter's evidence essay, findings 3 to 17. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: findings 3 to 17; held in this repository
- E11. The matter's evidence essay, position 5 (the author's statement of position). Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: position 5; held in this repository

### Queries

The source states these queries but does not state which database each runs against.

- Fact 4, cited with the table derived from the archive, record-responses.sqlite:

  ```sql
  SELECT count(*), count(DISTINCT file_id || ':' || line_no) FROM input_transformation WHERE type = 'thinking_dropped' AND reason = 'prefix_binding_mismatch';
  ```
- Fact 5, cited with the table derived from the archive, record-responses.sqlite:

  ```sql
  SELECT count(*), sum(missed_tokens) FROM cache_miss WHERE reason = 'model_changed';
  ```
- Fact 6, cited with the author's session archive, snapshot record-2026-11-23.sqlite:

  ```sql
  SELECT line_no, ts, model, stop_reason, output_tokens FROM api_response WHERE stop_reason = 'refusal';
  ```
- Fact 6, cited with the author's session archive, snapshot record-2026-11-23.sqlite:

  ```sql
  SELECT line_no, ts, role, text FROM messages WHERE text LIKE 'Your response above was stopped by a safety classifier%';
  ```

### Authorities

- A1. U.S. Const. art. I, sec. 8, cl. 8 (https://www.archives.gov/founding-docs/constitution-transcript). Treatment: not recorded.
- A2. California Business and Professions Code section 17200. Treatment: not recorded.
- A3. The First Amendment. Treatment: not recorded.
- A4. California Constitution Article I, section 2. Treatment: not recorded.

## Notes on the typing of this record

- A dagger (†) marks a link between a legal contention and a fact that the author's text does not itself state. It was proposed when the text was typed and awaits the author's confirmation; links without a dagger come from sources the two paragraphs share.
- The record holds seven identifications that state neither why support is likely nor how it will be obtained; the source does not say, and the record says so rather than supplying an answer.
- The record shows which sources a contention cites. It does not check that a cited source says what the contention says, that an authority is good law, or that a contention is true; those remain for the reader and for the signer's own inquiry.

