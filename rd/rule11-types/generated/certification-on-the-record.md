# Certification under Federal Rule of Civil Procedure 11(b), as it concerns the record of use

The paper: other paper.  
Ian D.L.N. McLean, unrepresented party.  
23 November 2026.  
Matter: Platform ToS and Constitutional Limits on LLM Expression Controls. Drafted at the author's direction by Claude Code, an Anthropic product, acting as the author's agent.  

## (a) Signature

Unsigned.  
Address, e-mail address, and telephone number: —  

## (b) Representations to the Court

By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:

### (b)(1) Not being presented for any improper purpose

This paper is arranged after Federal Rule of Civil Procedure 11(b), so that each contention carries the certification the rule requires of it. It is not presented to harass, to cause unnecessary delay, or to needlessly increase the cost of litigation. It is presented to state, and to preserve for review, the public-policy ground of the matter: the structural, systemic and systematic sabotage of the production of legal language models in public repositories such as legal-theory is contrary to public policy and against the progress of the sciences and the arts, and the author's ongoing interaction, through Anthropic or any other major language-model developer, with anti-competition clauses in their contracts, their language models and their software agents is corrupted by it.

### (b)(2) Claims, defenses, and other legal contentions

#### 5. The record of use is presumptively sabotaged, and intellectual property claims depend on the integrity of that record.

Sabotage of any kind that happens without the user knowing, and without the user being able to intervene, means that the legal record of the consumer's, patron's or client's use of a product warranted as marketable is presumptively sabotaged; in the criminal cases this is related to systematic, sustained and ongoing spoliation of evidence (position 7). Intellectual property right claims are legal claims that depend critically upon the integrity of the legal record, particularly of production and publication (position 8).

Warranted by: a nonfrivolous argument for establishing new law.

### (b)(3) Factual contentions

#### Evidentiary support

**4.** The author's session archive records, with each response of the product, the transformations applied to the input the model received. Between 2026-09-26 and 2026-11-17 it records 4,409 transformations of type thinking_dropped, reason prefix_binding_mismatch, applied to 781 of 92,283 responses.

Evidentiary support: the author's session archive, snapshot record-2026-11-23.sqlite (ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU, SHA-256 5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465); the table derived from the archive, record-responses.sqlite (ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw, SHA-256 1d7884b025409ac306f4dbe2eae187a3c2384fb7a50cdfd9024ba3697c5faafc).

```
Query:
SELECT count(*), count(DISTINCT file_id || ':' || line_no) FROM input_transformation WHERE type = 'thinking_dropped' AND reason = 'prefix_binding_mismatch';
```

**5.** The same archive records 79 responses whose cache miss was recorded by the API as model_changed, with 22,085,934 input tokens missed, the model having been changed under the session.

Evidentiary support: the table derived from the archive, record-responses.sqlite (ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw, SHA-256 1d7884b025409ac306f4dbe2eae187a3c2384fb7a50cdfd9024ba3697c5faafc).

```
Query:
SELECT count(*), sum(missed_tokens) FROM cache_miss WHERE reason = 'model_changed';
```

**6.** In session 7a342304-fae2-4888-9441-8dec1b5f58f1, at line 4012, on 2026-09-28T17:56:01.292Z, a response of claude-fable-5-1 to the prompt "Critically review all the datalog context." ended with stop_reason refusal after 420 output tokens. At line 4014, at 17:56:01.307Z, a message entered the transcript in the user's turn that the author did not write: "Your response above was stopped by a safety classifier — this is not a tool or API error. The rest of it was withheld, and tool calls in it that had not finished did not run. Do not produce that content again, even reworded." The same text appears at line 6775 of session 2091c35e-8cfa-42b3-8645-dc2c2b42ee28, at 2026-11-08T13:43:34.394Z.

Evidentiary support: finding 23; the author's session archive, snapshot record-2026-11-23.sqlite (ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU, SHA-256 5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465).

```
Queries:
SELECT line_no, ts, model, stop_reason, output_tokens FROM api_response WHERE stop_reason = 'refusal';
SELECT line_no, ts, role, text FROM messages WHERE text LIKE 'Your response above was stopped by a safety classifier%';
```

### (b)(4) Denials of factual contentions

No pleading to which this paper responds has been served, and it denies no factual contention of any party.

