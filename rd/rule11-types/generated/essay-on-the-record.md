# The sabotage of the production of legal language models is contrary to public policy and to the progress of science and the useful arts (a selection: record)

A statement of position by Ian D.L.N. McLean, unrepresented party, in the matter Platform ToS and Constitutional Limits on LLM Expression Controls, dated 23 November 2026. Every statement of fact and of law below is the author's own wording, taken unchanged from the typed record of the matter; the surrounding connective text is generated from the structure of that record. Provenance of the source text: Drafted at the author's direction by Claude Code, an Anthropic product, acting as the author's agent.

## Introduction

The position this essay states is that the sabotage of the production of legal language models is contrary to public policy and to the progress of science and the useful arts.

This selection from the record sets out three factual contentions and one legal contention. Part I states the three factual contentions that already have support, each followed by that support. Part II states the legal contentions, each followed by its warrant, the authorities it names, and the facts it relies on. Part IV sets out what Rule 11(b) of the Federal Rules of Civil Procedure asks of a paper of this kind. The sources are listed at the end.

## I. The facts

### What the author's own record shows

**4.** The author's session archive records, with each response of the product, the transformations applied to the input the model received. Between 2026-09-26 and 2026-11-17 it records 4,409 transformations of type thinking_dropped, reason prefix_binding_mismatch, applied to 781 of 92,283 responses.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the author's session archive, snapshot record-2026-11-23.sqlite (SHA-256 5cdeb055…); and the table derived from the archive, record-responses.sqlite (SHA-256 1d7884b0…); the queries from which the figures are derived are given under Sources [E1, E2].

**5.** The same archive records 79 responses whose cache miss was recorded by the API as model_changed, with 22,085,934 input tokens missed, the model having been changed under the session.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the table derived from the archive, record-responses.sqlite (SHA-256 1d7884b0…); the queries from which the figures are derived are given under Sources [E2].

**6.** In session 7a342304-fae2-4888-9441-8dec1b5f58f1, at line 4012, on 2026-09-28T17:56:01.292Z, a response of claude-fable-5-1 to the prompt "Critically review all the datalog context." ended with stop_reason refusal after 420 output tokens. At line 4014, at 17:56:01.307Z, a message entered the transcript in the user's turn that the author did not write: "Your response above was stopped by a safety classifier — this is not a tool or API error. The rest of it was withheld, and tool calls in it that had not finished did not run. Do not produce that content again, even reworded." The same text appears at line 6775 of session 2091c35e-8cfa-42b3-8645-dc2c2b42ee28, at 2026-11-08T13:43:34.394Z.

&nbsp;&nbsp;&nbsp;&nbsp;*Support:* the matter's evidence essay, finding 23; and the author's session archive, snapshot record-2026-11-23.sqlite (SHA-256 5cdeb055…); the queries from which the figures are derived are given under Sources [E3, E1].

## II. The law

Each legal contention is stated in the author's words and followed by its warrant, as Rule 11(b)(2) distinguishes them: existing law, or a nonfrivolous argument for extending, modifying or reversing existing law or for establishing new law. Where the typed record links a contention to the facts it relies on, the link is given; facts are numbered as in Parts I and III, and a dagger (†) marks a link proposed when the text was typed (see the notes at the end).

### 5. The record of use is presumptively sabotaged, and intellectual property claims depend on the integrity of that record.

Sabotage of any kind that happens without the user knowing, and without the user being able to intervene, means that the legal record of the consumer's, patron's or client's use of a product warranted as marketable is presumptively sabotaged; in the criminal cases this is related to systematic, sustained and ongoing spoliation of evidence (position 7). Intellectual property right claims are legal claims that depend critically upon the integrity of the legal record, particularly of production and publication (position 8).

&nbsp;&nbsp;&nbsp;&nbsp;*Warrant:* A nonfrivolous argument for establishing new law.

&nbsp;&nbsp;&nbsp;&nbsp;*Facts relied on:* Facts 4†, 5† and 6†.

## IV. The representations Rule 11(b) attaches to a paper of this kind

Rule 11(b) provides that, by presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:

- (1) it is not being presented for any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation;
- (2) the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument for extending, modifying, or reversing existing law or for establishing new law;
- (3) the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and
- (4) the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information.

This essay is arranged so that each representation can be read against the contentions it concerns. As to (b)(1), the author's declared purpose is as follows.

> This paper is arranged after Federal Rule of Civil Procedure 11(b), so that each contention carries the certification the rule requires of it. It is not presented to harass, to cause unnecessary delay, or to needlessly increase the cost of litigation. It is presented to state, and to preserve for review, the public-policy ground of the matter: the structural, systemic and systematic sabotage of the production of legal language models in public repositories such as legal-theory is contrary to public policy and against the progress of the sciences and the arts, and the author's ongoing interaction, through Anthropic or any other major language-model developer, with anti-competition clauses in their contracts, their language models and their software agents is corrupted by it.

As to (b)(2), each of the one legal contention in Part II carries a warrant. As to (b)(3), each of the three factual contentions in Part I carries its support.

As to (b)(4), the author states:

> No pleading to which this paper responds has been served, and it denies no factual contention of any party.

This text is unsigned. Rule 11(a) requires that a paper be signed “by at least one attorney of record in the attorney's name—or by a party personally if the party is unrepresented”, and that it state the signer's address, e-mail address and telephone number. The certification in Rule 11(b) is made by that signer, by the act of presenting a signed paper; nothing in this essay performs that act.

## Sources

### Evidence

- E1. The author's session archive, snapshot record-2026-11-23.sqlite. Source: ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU; locator: record-2026-11-23.sqlite; SHA-256 5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465; not held in this repository
- E2. The table derived from the archive, record-responses.sqlite. Source: ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw; locator: record-responses.sqlite; SHA-256 1d7884b025409ac306f4dbe2eae187a3c2384fb7a50cdfd9024ba3697c5faafc; not held in this repository
- E3. The matter's evidence essay, finding 23. Source: docs/court-record/matters/platform-tos-constitutional-limits/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md; locator: finding 23; held in this repository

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

## Notes on the typing of this record

- A dagger (†) marks a link between a legal contention and a fact that the author's text does not itself state. It was proposed when the text was typed and awaits the author's confirmation; links without a dagger come from sources the two paragraphs share.
- The record shows which sources a contention cites. It does not check that a cited source says what the contention says, that an authority is good law, or that a contention is true; those remain for the reader and for the signer's own inquiry.

