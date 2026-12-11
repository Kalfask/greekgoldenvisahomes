# Open questions

Snapshot of 11 December 2026. The live list is the **Open questions** section of the Project Hub doc; update it there first, then refresh this file when an answer changes code, tests or a ruleset.

Nothing below blocks P0 or the start of P2: every legal unknown has a written assumption (Υ1–Υ6) that tests can change later. Assumptions are listed in `docs/design/png/09-eligibility-spec.png`.

| Question | Who answers | Due | Assumption meanwhile |
|---|---|---|---|
| Do the price thresholds include VAT? | Lawyer | 2027-01-10 | Υ1: without VAT |
| Which square metres count for the 120 m² minimum? | Lawyer | 2027-01-10 | Υ3: main spaces only |
| What exactly is "one property"? | Lawyer | 2027-01-10 | Υ4: declared by agency, checked by moderator |
| Which documents prove the €250K conversion or listed-building route? | Lawyer | 2027-01-10 | Υ6: change-of-use permit, listed-building decision |
| Do agencies actually miss this? (3–5 interviews) | Friend | 2026-12-20 | Yes; go/no-go before P2 if not |
| MVP scope and listings that do not qualify: reject or show? | Friend | 2026-12-20 | Reject with reasons |
| Who pays for AWS, and in whose name is the account? | Friend | 2026-12-20 | Friend's account, Kostas as IAM user |
| Register `goldenvisagreecehomes.com` (+ `greekgoldenvisahomes.com`) | Friend | 2026-12-20 | Free on 7 Dec 2026 |
| Move `event_publication` into Flyway and turn off schema initialization? | Kostas | 2027-02-01 | Keep Modulith's schema initialization until P3 |
| Terraform for AWS, or console first? | Kostas | 2027-03-01 | Console first, Terraform if time allows |
| Next.js (SSR for SEO) or a React SPA? | Kostas | 2027-05-01 | Next.js, because public listing pages need SEO |

When a question is answered: move it to an ADR (architecture) or to `docs/analysis/` (legal, product), change the tests or the reference ruleset, and remove the row.
