# Agora — Ανάλυση User Journeys

**Έκδοση:** 1.1 · **Ημερομηνία:** 11/12/2026 (1.0: 29/11/2026)
**Βάση:** architecture v2 (`docs/design/design.drawio`, σελίδες 00–16)

> **Τι άλλαξε στην 1.1:** υποδομή σύμφωνα με την v2: AWS CloudFront + S3 (όχι Cloudflare/R2), RabbitMQ + worker και `@Scheduled` + ShedLock (όχι JobRunr). Τα journeys με billing (Stripe), XML import, saved searches και partner lawyers είναι **εκτός MVP** (βλ. `analysis-backlog.md` §0, mvp-scope)· μένουν εδώ ως στόχος για μετά.

Το έγγραφο παίρνει κάθε journey από τα διαγράμματα και το αναλύει μέχρι το επίπεδο που χρειάζεσαι για να γράψεις κώδικα: **οθόνες, endpoints, τι γράφεται στη βάση, ποια events/jobs πυροδοτούνται, τι μπορεί να πάει στραβά και τι μετράμε**.

---

## Περιεχόμενα

0. [Πώς διαβάζεται κάθε journey](#0-πώς-διαβάζεται-κάθε-journey)
1. [Investor journey (A1–A5)](#1-investor-journey-a1a5)
2. [Agency journey (B1–B5)](#2-agency-journey-b1b5)
3. [Moderator / Admin journey](#3-moderator--admin-journey)
4. [Partner lawyer journey](#4-partner-lawyer-journey)
5. [System journeys (χωρίς άνθρωπο)](#5-system-journeys-χωρίς-άνθρωπο)
6. [Οριζόντια θέματα](#6-οριζόντια-θέματα)
7. [Τι σημαίνει αυτό για την υλοποίηση](#7-τι-σημαίνει-αυτό-για-την-υλοποίηση)

---

## 0. Πώς διαβάζεται κάθε journey

Κάθε journey έχει την ίδια δομή:

| Ενότητα | Τι απαντάει |
|---|---|
| **Στόχος** | Τι θέλει να πετύχει ο χρήστης (όχι τι θέλουμε εμείς) |
| **Προϋποθέσεις** | Τι πρέπει να ισχύει πριν ξεκινήσει |
| **Βήματα** | Οθόνη → API → βάση → events, βήμα-βήμα |
| **Flow** | Διάγραμμα με happy path και διακλαδώσεις |
| **Edge cases & αποτυχίες** | Τι γίνεται όταν κάτι πάει στραβά, και πώς το χειριζόμαστε |
| **Κανόνες** | Business rules που επιβάλλει ο κώδικας |
| **Security & privacy** | Τι προστατεύουμε σε αυτό το journey |
| **Μετρικές** | Πώς ξέρουμε ότι το journey δουλεύει |
| **Ανοιχτά ερωτήματα** | Αποφάσεις που λείπουν (για τον Product Owner) |

**Σύμβαση για τα endpoints:**
- `/api/public/**` → χωρίς login, `app.scope = public` (μόνο published δεδομένα)
- `/api/agency/**` → JWT μεσίτη, `app.scope = agency` + `app.agency_id`
- `/api/admin/**` → JWT moderator/admin με MFA, `app.scope = platform`

---

## 1. Investor journey (A1–A5)

**Ποιος:** Πολίτης εκτός ΕΕ, συνήθως 35–60 ετών, αγοράζει από απόσταση, διαβάζει αγγλικά (ή τη μητρική του), συχνά συμβουλεύεται ήδη δικηγόρο ή σύμβουλο μετανάστευσης.

**Στόχος:** «Θέλω να βρω ακίνητο που **σίγουρα** μου δίνει Golden Visa, σε περιοχή που μου ταιριάζει, με λογική απόδοση, και να μιλήσω με κάποιον αξιόπιστο.»

**Το σημαντικότερο insight:** ο επενδυτής δεν ψάχνει «σπίτι», ψάχνει **σιγουριά**. Κάθε οθόνη πρέπει να χτίζει εμπιστοσύνη: διαφάνεια στο γιατί είναι eligible, επαληθευμένα γραφεία, καθαρό disclaimer, γρήγορη απάντηση.

### 1.1 Συνολικό flow

```mermaid
flowchart LR
    G[Google / σύσταση] --> L[Landing page<br/>/en/golden-visa/thessaloniki]
    L --> S[Αναζήτηση + χάρτης]
    D[Απευθείας στο site] --> S
    S --> P[Σελίδα ακινήτου<br/>+ eligibility breakdown]
    P -->|ενδιαφέρον| F[Φόρμα επικοινωνίας]
    P -->|όχι ακόμα| SS[Saved search<br/>email alerts]
    SS -->|νέο ακίνητο| P
    F --> C[Επιβεβαίωση<br/>+ email]
    C --> AG[Το γραφείο επικοινωνεί]
    C -->|consent| LW[Επικοινωνία δικηγόρου]
    P -->|πίσω| S
```

### 1.2 A1 — Browse (ανακάλυψη)

| | |
|---|---|
| **Είσοδος** | 70%+ αναμένεται από Google: «golden visa property thessaloniki», «greece residency by investment apartment» |
| **Οθόνες** | Αρχική, landing ανά πόλη/ζώνη (`/en/golden-visa/{city}`), οδηγοί (`/en/guides/{slug}`) |
| **Rendering** | **ISR** (revalidate on publish + κάθε 1h), μέσω CloudFront |
| **API** | `GET /api/public/landing/{city}` (σύνοψη: πλήθος eligible, εύρος τιμών, ζώνη, όριο) |
| **Βάση** | Μόνο ανάγνωση |
| **Events** | Κανένα (analytics χωρίς cookies: Plausible) |

**Τι πρέπει να δείχνει η landing page:**
1. Σε ποια ζώνη ανήκει η πόλη και ποιο είναι το όριο (π.χ. Θεσσαλονίκη → €800K)
2. Πόσα eligible ακίνητα υπάρχουν τώρα
3. Ημερομηνία των κανόνων που εφαρμόζονται
4. CTA προς την αναζήτηση με προεπιλεγμένα φίλτρα

**Edge cases**
- **Η πόλη δεν έχει eligible ακίνητα:** εμφάνιση «Κανένα αυτή τη στιγμή» + saved search, όχι 404. Μια άδεια σελίδα που εξηγεί είναι καλύτερη από μια σελίδα που λείπει από το Google.
- **Αλλάζουν οι κανόνες:** όλες οι landing pages κάνουν revalidate όταν ενεργοποιείται νέο ruleset (system journey 5.2).

### 1.3 A2 — Search

| | |
|---|---|
| **Οθόνη** | `/en/properties?…` λίστα + χάρτης (MapLibre) |
| **Rendering** | SSR χωρίς cache όταν υπάρχουν φίλτρα· ISR για τις «καθαρές» σελίδες (π.χ. `/en/properties/thessaloniki`) |
| **API** | `GET /api/public/listings?bbox=&zone=&eligible=true&minPrice=&maxPrice=&minArea=&type=&sort=&page=` |
| | `GET /api/public/listings/clusters?bbox=&zoom=` (για τον χάρτη) |
| **Βάση** | `listing` (published) ⨝ `eligibility_evaluation` (current) · PostGIS `ST_Intersects(location, bbox)` · full-text στο `listing_translation` |
| **Events** | Κανένα |

**Φίλτρα (με σειρά σημασίας για τον επενδυτή):**
1. **Golden Visa eligible only** (default: ON στις landing pages, OFF στη γενική αναζήτηση)
2. Περιοχή / χάρτης
3. Εύρος τιμής
4. Εμβαδόν (με σήμανση «≥ 120 τ.μ. απαιτείται για Golden Visa»)
5. Τύπος ακινήτου
6. Εκτιμώμενη απόδοση μακροχρόνιας μίσθωσης

**Κανόνες**
- Η κάρτα αγγελίας δείχνει **πάντα** badge (ELIGIBLE / CONDITIONAL / κανένα). Ποτέ «ίσως».
- Τιμή πάντα σε EUR. Δεύτερο νόμισμα μόνο ως ένδειξη («≈ $920,000»).
- Ταξινόμηση: `featured DESC, published_at DESC` by default. Τα featured έχουν σήμανση «Sponsored».

**Edge cases & αποτυχίες**
| Περίπτωση | Χειρισμός |
|---|---|
| 0 αποτελέσματα | Πρόταση να χαλαρώσει ένα φίλτρο («Χωρίς όριο τιμής: 14 αποτελέσματα») + saved search |
| Πολύ μεγάλο bbox (όλη η Ελλάδα) | Clusters αντί για pins· λίστα με pagination |
| Scraping (πολλά requests) | AWS WAF rate-based rules + Bucket4j· API rate limit ανά IP |
| Αργή απάντηση (> 300ms p95) | Indexes (βλ. Phase B §9.2)· αν δεν αρκούν, read replica |

**Μετρικές:** % αναζητήσεων με 0 αποτελέσματα · p95 latency · CTR από λίστα σε σελίδα ακινήτου · χρήση φίλτρου «eligible only».

### 1.4 A3 — Σελίδα ακινήτου + eligibility breakdown

| | |
|---|---|
| **Οθόνη** | `/en/property/{slug}` |
| **Rendering** | **ISR** με on-demand revalidate στη δημοσίευση/αλλαγή |
| **API** | `GET /api/public/listings/{slug}` (αγγελία + μεταφράσεις + media + τρέχουσα αξιολόγηση + γραφείο) |
| **Βάση** | Ανάγνωση· προβολή καταγράφεται **async** (counter σε Redis-less τρόπο: batch insert από το frontend beacon → `listing_view_daily`) |
| **SEO** | `schema.org/RealEstateListing` + `Offer`, `hreflang`, canonical |

**Δομή σελίδας (με σειρά):**
1. Φωτογραφίες + κάτοψη + video
2. Τίτλος, τιμή, βασικά (τ.μ., υπνοδωμάτια, όροφος, έτος, ενεργειακή κλάση)
3. **Eligibility breakdown** (το κεντρικό στοιχείο του προϊόντος):
   ```
   ✓ Golden Visa eligible (Standard route)
     Zone A — Thessaloniki         minimum €800,000
     Price €850,000                ✓
     Area 135 m²                   ✓ (min. 120 m²)
     Single property               ✓
     Short-term rental             ✗ not permitted under this route
     Rules as of 01/11/2026 · Reviewed 12/11/2026
     This is not legal advice.
   ```
4. Περιγραφή (με ένδειξη αν είναι μηχανική μετάφραση)
5. Εκτίμηση μακροχρόνιας απόδοσης (με υπόθεση: «ενοίκιο €X/μήνα, μεικτή απόδοση Y%»)
6. Χάρτης με **προσεγγιστική** θέση (`location_precision_m`)
7. Γραφείο: όνομα, επαλήθευση ✓, χρόνος απόκρισης
8. Φόρμα επικοινωνίας (sticky στα desktop, κουμπί στο κάτω μέρος στα κινητά)

**Κανόνες**
- **Η ακριβής διεύθυνση δεν εμφανίζεται ποτέ δημόσια.** Η θέση στρογγυλοποιείται στο API (όχι στο frontend: ό,τι στέλνει το API, το βλέπει όποιος ανοίξει τα DevTools).
- Το disclaimer «not legal advice» δεν αφαιρείται από κανένα setting.
- Αν η αξιολόγηση είναι παλαιότερη από το ενεργό ruleset, το badge δεν εμφανίζεται (μέχρι το re-evaluation).

**Edge cases**
| Περίπτωση | Χειρισμός |
|---|---|
| Αγγελία πουλήθηκε | 200 με banner «Sold» για 90 μέρες (κρατάει το SEO), μετά 410 Gone |
| Αγγελία σε pause (συνδρομή έληξε) | 404 (δεν δείχνουμε ότι υπήρξε) |
| Παλιό slug (άλλαξε ο τίτλος) | 301 στο νέο slug (κρατάμε ιστορικό slugs) |
| Μετάφραση λείπει στη γλώσσα του | Fallback στα αγγλικά + σήμανση |
| Αξιολόγηση CONDITIONAL | Πορτοκαλί badge + «Eligible upon documentation: change-of-use certificate» |

**Μετρικές:** conversion σελίδα → lead · χρόνος στη σελίδα · % που ανοίγουν το breakdown.

### 1.5 A4 — Enquiry (lead)

Το πιο κρίσιμο βήμα: εδώ γίνονται τα λεφτά. **Κανένα lead δεν επιτρέπεται να χαθεί.**

| | |
|---|---|
| **Οθόνη** | Φόρμα στη σελίδα ακινήτου |
| **Πεδία** | Όνομα*, email*, τηλέφωνο (με country code), χώρα*, μήνυμα, προτιμώμενη γλώσσα, ☐ επικοινωνία από δικηγόρο (unchecked), ☐ αποδοχή όρων* |
| **API** | `POST /api/public/leads` + Turnstile token |
| **Βάση (1 transaction)** | `INSERT lead` · `INSERT lead_consent` (κείμενο + έκδοση) · `INSERT outbox_event(lead.created)` |
| **Events** | `lead.created` → notifications (γραφείο, επενδυτής) + partners (αν consent) |

```mermaid
sequenceDiagram
    actor I as Investor
    participant W as Next.js
    participant API as API
    participant DB as Postgres
    participant WK as Worker

    I->>W: Συμπληρώνει φόρμα
    W->>API: POST /api/public/leads (+ Turnstile, Idempotency-Key)
    API->>API: Turnstile · rate limit (IP+email) · honeypot · validation
    alt Ύποπτο / spam
        API-->>W: 200 (silent drop, καταγραφή)
    else Ήδη υποβλήθηκε (ίδιο Idempotency-Key)
        API-->>W: 200 (ίδια απάντηση, χωρίς διπλό lead)
    else OK
        API->>DB: BEGIN · lead · consent · outbox · COMMIT
        API-->>W: 201 «Το γραφείο θα επικοινωνήσει μέσα σε 24 ώρες»
        WK->>DB: claim outbox
        WK->>WK: email γραφείου · email επιβεβαίωσης · (referral)
    end
```

**Κανόνες**
- **Idempotency-Key** από το frontend (UUID ανά φόρτωση φόρμας): το διπλό κλικ ή το retry του δικτύου δεν φτιάχνει δύο leads.
- Ο ίδιος επενδυτής (email) στο ίδιο ακίνητο μέσα σε 7 μέρες → **ενημέρωση** του υπάρχοντος lead, όχι νέο.
- Το lead ανήκει στο γραφείο της αγγελίας (`agency_id` αντιγράφεται στο lead, ώστε να ισχύει το RLS ακόμα κι αν αλλάξει η αγγελία).
- Το email επιβεβαίωσης στέλνεται **στη γλώσσα της φόρμας**.

**Edge cases & αποτυχίες**
| Περίπτωση | Χειρισμός |
|---|---|
| Email provider down | Το lead είναι ήδη στη βάση· το outbox ξαναδοκιμάζει με backoff (1′, 5′, 30′, 2h…) |
| Worker down | Τα outbox events περιμένουν· alert αν pending > 500 ή παλαιότερο > 10′ |
| Η αγγελία έγινε paused ενώ ο επενδυτής έγραφε | Το lead γίνεται δεκτό (ο επενδυτής δεν φταίει), το γραφείο ειδοποιείται κανονικά |
| Μη έγκυρο τηλέφωνο | Validation στο frontend (libphonenumber) και στο backend· το τηλέφωνο είναι προαιρετικό |
| Bot πέρασε το Turnstile | Rate limit 5 leads / IP / ώρα, 3 / email / μέρα· ύποπτα leads σε καραντίνα για moderator |

**Security & privacy**
- Τα στοιχεία του επενδυτή **δεν** εμφανίζονται ποτέ σε άλλο γραφείο (RLS).
- Δεν μπαίνουν σε URLs, logs ή analytics (masking στο logging).
- Retention: 24 μήνες, μετά anonymization (system journey 5.4).

**Μετρικές:** leads/μέρα · % spam · χρόνος από lead έως αποστολή email (στόχος < 1′) · outbox lag.

### 1.6 A5 — Follow-up

| | |
|---|---|
| **Τι βλέπει ο επενδυτής** | Email επιβεβαίωσης με: ακίνητο, όνομα γραφείου, «θα επικοινωνήσουν μέσα σε 24 ώρες», link διαγραφής στοιχείων |
| **Τι γίνεται πίσω** | Το γραφείο ειδοποιείται (email + inbox)· με consent, ένας δικηγόρος λαμβάνει referral |
| **SLA** | 24h χωρίς ενέργεια του γραφείου → υπενθύμιση· 72h → μετράει στο «response time» του γραφείου (δημόσιο στατιστικό) |

**Γιατί δημόσιο response time:** είναι ο πιο απλός μηχανισμός ποιότητας. Τα γραφεία που απαντάνε γρήγορα κερδίζουν, κι αυτό βελτιώνει την εμπειρία του επενδυτή χωρίς να χρειαστεί να τα «αστυνομεύσουμε».

**Ανοιχτά ερωτήματα (PO)**
- Θέλουμε λογαριασμό επενδυτή στο Phase B (αγαπημένα, ιστορικό) ή μόνο saved searches με email;
- Επιτρέπεται το γραφείο να δει ότι ο ίδιος επενδυτής έστειλε και σε άλλο γραφείο; (Πρόταση: **όχι**.)

### 1.7 Saved search (παράπλευρο journey)

| Βήμα | Λεπτομέρεια |
|---|---|
| Αποθήκευση | Από τη σελίδα αναζήτησης: email + τα τρέχοντα φίλτρα → `POST /api/public/saved-searches` |
| Επιβεβαίωση | Double opt-in email (link με token, λήγει σε 48h) |
| Ειδοποίηση | Event `listing.published` → matching → **ημερήσιο digest** στις 09:00 ώρα επενδυτή (όχι email ανά αγγελία) |
| Διαγραφή | Unsubscribe link σε κάθε email (1 κλικ, χωρίς login) |

**Κανόνας:** το matching χρησιμοποιεί **τον ίδιο κώδικα** με την αναζήτηση (ένα `ListingSpecification`), αλλιώς τα alerts θα διαφωνούν με τα αποτελέσματα.

---

## 2. Agency journey (B1–B5)

**Ποιος:** Μεσιτικό γραφείο 1–20 ατόμων. Έχει ήδη συνδρομή σε Spitogatos/XE, πιθανότατα κάποιο CRM. Δουλεύει κυρίως στα ελληνικά, έχει λίγο χρόνο και μηδενική υπομονή για πολύπλοκα εργαλεία.

**Στόχος:** «Θέλω **ποιοτικά leads από ξένους επενδυτές** χωρίς να ξαναγράφω τις αγγελίες μου από την αρχή.»

**Το σημαντικότερο insight:** ο μεσίτης θα μπει μόνο αν **η πρώτη αγγελία ανέβει σε λιγότερο από 15 λεπτά**, ή αν το XML import δουλέψει από την πρώτη. Η τριβή στο onboarding είναι ο μεγαλύτερος κίνδυνος αποτυχίας του marketplace.

### 2.1 Συνολικό flow

```mermaid
flowchart TD
    SU[Sign up] --> MFA[Email verify + MFA]
    MFA --> DOC[Upload εγγράφων<br/>άδεια μεσίτη · ΓΕΜΗ]
    DOC --> LK[Αυτόματο lookup ΓΕΜΗ/ΑΑΔΕ]
    LK --> MV{Moderator<br/>επαληθεύει}
    MV -->|ελλιπή| DOC
    MV -->|OK| PLAN[Επιλογή πακέτου<br/>Stripe Checkout]
    PLAN --> ACT[Γραφείο active]
    ACT --> M[Χειροκίνητη αγγελία]
    ACT --> X[Σύνδεση XML feed]
    M --> EV[Eligibility evaluation]
    X --> EV
    EV --> Q[Moderation queue]
    Q -->|approve| PUB[Published]
    Q -->|changes| M
    PUB --> LD[Leads inbox]
    LD --> ST[Στατιστικά]
```

### 2.2 B1 — Onboarding & επαλήθευση

| Βήμα | Οθόνη | API | Βάση / events |
|---|---|---|---|
| 1. Sign up | `/agency/signup` | `POST /api/auth/register-agency` | `user_account`, `agency(status=registered)`, `member(owner)`, outbox `verify_email` |
| 2. Email verify | link από email | `POST /api/auth/verify-email` | `user_account.email_verified_at` |
| 3. MFA | `/agency/security` | `POST /api/auth/mfa/setup`, `/confirm` | `mfa_secret_enc` (κρυπτογραφημένο) + recovery codes (hash) |
| 4. Στοιχεία & έγγραφα | `/agency/verification` | `POST /api/agency/verification` (multipart → S3 private bucket) | `agency(status=pending_verification)`, event → worker `lookup_business` |
| 5. Lookup | — | Worker → ΓΕΜΗ / ΑΑΔΕ | `verification_check(result jsonb)` για τον moderator |
| 6. Επαλήθευση | (moderator, §3.2) | `POST /api/admin/agencies/{id}/verify` | `agency(status=verified)`, audit, outbox `agency_verified` |
| 7. Πακέτο | `/agency/billing` | `POST /api/agency/billing/checkout` → Stripe | webhook → `subscription`, `agency(status=active)` |

**Κανόνες**
- Ένας ΑΦΜ = ένα γραφείο (unique). Δεύτερη εγγραφή με τον ίδιο ΑΦΜ → «Υπάρχει ήδη, ζητήστε πρόσκληση από τον διαχειριστή».
- **Χωρίς επαλήθευση δεν δημοσιεύεται τίποτα.** Μπορεί όμως να ετοιμάσει drafts, ώστε η αναμονή να μη χάνεται.
- MFA υποχρεωτικό για owner/admin, προαιρετικό (αλλά προτεινόμενο) για agents.
- Τα έγγραφα επαλήθευσης πάνε σε **private** bucket, όχι στο δημόσιο S3 bucket των φωτογραφιών (πίσω από CloudFront).

**Edge cases**
| Περίπτωση | Χειρισμός |
|---|---|
| Το ΓΕΜΗ δεν απαντάει | Ο moderator βλέπει «lookup failed» και επαληθεύει χειροκίνητα από τα έγγραφα |
| Επωνυμία στο ΓΕΜΗ ≠ δηλωμένη | Σημαία για τον moderator, όχι αυτόματη απόρριψη |
| Πληρωμή απέτυχε (SCA, κάρτα) | Επιστροφή στο checkout· το γραφείο μένει `verified` (όχι `active`) |
| Ο owner χάνει το κινητό (MFA) | Recovery codes· αλλιώς επαναφορά από platform admin με ταυτοποίηση (audit) |

**Μετρικές:** χρόνος από sign up σε verified (στόχος < 1 εργάσιμη) · drop-off ανά βήμα · % με πρώτη αγγελία μέσα σε 7 μέρες.

### 2.3 B2 — Δημιουργία αγγελίας (χειροκίνητα)

| Βήμα | Οθόνη | API | Βάση / events |
|---|---|---|---|
| 1. Νέα αγγελία | `/agency/listings/new` (wizard 4 βημάτων) | `POST /api/agency/listings` | `listing(status=draft)` · έλεγχος entitlement (όριο πακέτου) |
| 2. Διεύθυνση | ίδιο wizard | geocoding (sync, timeout 3s) | `location` + `location_precision_m` |
| 3. Φωτογραφίες | drag & drop | `POST …/media/upload-url` → PUT στο S3 (presigned URL) → `POST …/media/{id}/complete` | `media(status=pending→processing→ready)`, event → worker `process_image` |
| 4. Περιγραφή | EL υποχρεωτικά, EN προαιρετικά | `PUT /api/agency/listings/{id}` | `listing_translation(source=human)` |
| 5. Προεπισκόπηση eligibility | live, πριν την υποβολή | `POST /api/agency/listings/{id}/eligibility-preview` | Τίποτα (dry run) |
| 6. Υποβολή | κουμπί «Υποβολή για έγκριση» | `POST /api/agency/listings/{id}:submit` (202 / 422) | evaluation · `status=in_review` · event `ListingSubmitted` → worker → `moderation_case` (B3, B4) |

**Γιατί preview eligibility πριν την υποβολή:** ο μεσίτης βλέπει αμέσως «Not eligible: area 115 m² < 120 m²» και διορθώνει (ή συνειδητά το ανεβάζει χωρίς badge). Αλλιώς θα το μάθαινε μετά από μία μέρα στη moderation.

**Κανόνες**
- Υποχρεωτικά για υποβολή: τιμή, εμβαδόν, τύπος, θέση, ≥ 5 φωτογραφίες σε `ready`, ελληνική περιγραφή ≥ 300 χαρακτήρες.
- Απαγορευμένες φράσεις (π.χ. «guaranteed residency», «golden visa from €200K»): μπλοκάρουν την υποβολή με εξήγηση.
- Η αγγελία κρατάει `version` (optimistic locking): δύο agents δεν σβήνουν ο ένας τις αλλαγές του άλλου.

**Edge cases**
| Περίπτωση | Χειρισμός |
|---|---|
| Το geocoding δεν βρίσκει τη διεύθυνση | Pin στον χάρτη χειροκίνητα |
| Η θέση πέφτει στο όριο δύο ζωνών | Η ζώνη βγαίνει από `ST_Contains` στο ακριβές σημείο· ο moderator βλέπει σημαία «near zone boundary (< 200m)» |
| Φωτογραφία αποτυγχάνει (κατεστραμμένη, λάθος τύπος) | `media.status=failed` + μήνυμα· οι υπόλοιπες συνεχίζουν |
| Όριο πακέτου | 402-style μήνυμα με link αναβάθμισης· το draft σώζεται |
| Η ίδια φωτογραφία σε αγγελία άλλου γραφείου (pHash) | Σημαία για τον moderator (πιθανή διπλή αγγελία ή κλοπή φωτογραφιών) |

### 2.4 B2′ — Εισαγωγή από XML / CSV

| Βήμα | Οθόνη | API / job | Αποτέλεσμα |
|---|---|---|---|
| 1. Σύνδεση feed | `/agency/imports/new` | `POST /api/agency/imports` (URL, format) | `import_feed` |
| 2. Δοκιμαστικό fetch | ίδια οθόνη | event → worker `probe_feed` | Πρώτες 10 εγγραφές + προτεινόμενο mapping |
| 3. Mapping | UI με αντιστοίχιση πεδίων (π.χ. `<sqm>` → `area_sqm`) | `PUT /api/agency/imports/{id}/mapping` | `mapping jsonb` |
| 4. Dry run | «Τι θα γίνει» | job `import_feed(dryRun=true)` | Αναφορά: X νέα, Y αλλαγές, Z λάθη |
| 5. Ενεργοποίηση | | `POST …/activate` | `@Scheduled` κάθε 4 ώρες (ShedLock) στον worker |
| 6. Αναφορές | `/agency/imports/{id}/runs` | — | Ιστορικό runs με λάθη ανά εγγραφή |

**Κανόνες** (από Phase B §12.3): idempotent upsert σε `(agency_id, external_ref)` · ποτέ hard delete (μόνο pause) · τίποτα δεν δημοσιεύεται χωρίς moderation · SSRF/XXE protection · όρια μεγέθους.

**Το μεγάλο ρίσκο:** κάθε CRM βγάζει διαφορετικό XML. Ξεκινήστε με **2–3 προκαθορισμένα mappings** για τα CRM που χρησιμοποιούν τα pilot γραφεία, όχι με γενικό εργαλείο mapping.

### 2.5 B3 / B4 / B5 — Evaluate → Moderate → Publish (από τη μεριά του μεσίτη)

| Τι βλέπει | Πότε |
|---|---|
| «Σε έλεγχο · συνήθως < 24 ώρες» | Μετά την υποβολή |
| Email + ειδοποίηση «Δημοσιεύτηκε» με link | Έγκριση |
| Email «Χρειάζονται αλλαγές» με σχόλια του moderator **ανά πεδίο** | Changes requested |
| «Απορρίφθηκε» με λόγο | Reject (σπάνιο: απάτη, διπλή αγγελία) |
| «Ξανά σε έλεγχο» | Κρίσιμη αλλαγή (τιμή, τ.μ., θέση, route) ή αλλαγή κανόνων |

**Κανόνας για κρίσιμες αλλαγές:** όσο η νέα έκδοση είναι σε έλεγχο, **η παλιά published έκδοση μένει online** (χωρίς badge αν αλλάζει η επιλεξιμότητα). Ο μεσίτης δεν «χάνει» την αγγελία του επειδή διόρθωσε την τιμή. Τεχνικά: `listing_revision` πίνακας με την pending αλλαγή.

### 2.6 Διαχείριση leads (μετά τη δημοσίευση)

| | |
|---|---|
| **Οθόνη** | `/agency/leads` (inbox) · `/agency/leads/{id}` |
| **API** | `GET /api/agency/leads?status=&listing=` · `PATCH /api/agency/leads/{id}` (status, σημειώσεις, ανάθεση) |
| **Statuses** | new → contacted → viewing → offer → won / lost (Phase B §11.3) |
| **Κανόνες** | Ο agent βλέπει μόνο leads αγγελιών που του έχουν ανατεθεί (ρύθμιση ανά γραφείο)· κάθε αλλαγή status καταγράφεται |

**Γιατί ζητάμε status won/lost:** χωρίς αυτό δεν ξέρουμε αν τα leads είναι καλά. Δώστε κίνητρο: τα γραφεία που ενημερώνουν status βλέπουν στατιστικά conversion στο dashboard.

### 2.7 Billing lifecycle

```mermaid
stateDiagram-v2
    [*] --> Active
    Active --> PastDue: invoice.payment_failed
    PastDue --> Active: πληρωμή OK
    PastDue --> Restricted: 14 μέρες
    Restricted --> Active: πληρωμή
    Restricted --> Cancelled: 60 μέρες
    Active --> Cancelled: ακύρωση από τον owner (στο τέλος της περιόδου)
```

| Κατάσταση | Τι μπορεί να κάνει το γραφείο |
|---|---|
| Active | Όλα |
| PastDue | Όλα + banner «Ενημερώστε την κάρτα» |
| Restricted | Αγγελίες σε pause (εκτός site)· **leads εξακολουθούν να φαίνονται** (δεν «κρατάμε όμηρους» τους πελάτες του) |
| Cancelled | Export δεδομένων 60 μέρες, μετά διαγραφή/anonymization |

**Αλλαγή πακέτου:** μέσω Stripe Customer Portal· downgrade με λιγότερες αγγελίες από τις ενεργές → ο owner διαλέγει ποιες μένουν ενεργές.

---

## 3. Moderator / Admin journey

**Ποιος:** Η ομάδα της πλατφόρμας (στην αρχή ο Product Owner + 1 άτομο).

**Στόχος:** «Να εγκρίνω γρήγορα τις σωστές αγγελίες, να πιάνω τις λάθος, και να μην εκθέσω την πλατφόρμα νομικά.»

### 3.1 Moderation αγγελιών

| | |
|---|---|
| **Οθόνη** | `/admin/moderation` (ουρά) · `/admin/moderation/{caseId}` |
| **Ταξινόμηση ουράς** | Πρώτα `eligibility_changed` (αφορούν δημοσιευμένες), μετά παλαιότερα πρώτα |
| **API** | `GET /api/admin/moderation?reason=&age=` · `POST /api/admin/moderation/{id}/decision` |
| **Αποφάσεις** | approve · request_changes (σχόλια ανά πεδίο) · reject (λόγος από λίστα) |

**Τι βλέπει σε κάθε case (checklist):**
1. Eligibility verdict + αναλυτικά checks + σημαίες (κοντά σε όριο ζώνης, κοντά στα 120 τ.μ. ή στο όριο τιμής)
2. Diff με την προηγούμενη έκδοση (αν είναι αλλαγή)
3. Φωτογραφίες + pHash matches με άλλες αγγελίες
4. Περιγραφή + μετάφραση (με δυνατότητα διόρθωσης της μετάφρασης)
5. Απαγορευμένες/ύποπτες φράσεις
6. Ιστορικό του γραφείου (απορρίψεις, αναφορές)

**Κανόνες**
- **Four-eyes για τα «οριακά»:** τιμή εντός 2% από το όριο ή εμβαδόν 120–125 τ.μ. → χρειάζεται δεύτερο ζευγάρι μάτια ή νομικό έλεγχο. Εκεί κρύβονται τα «στρογγυλέματα».
- Κάθε απόφαση γράφεται στο audit log με τον moderator.
- SLA: < 24 ώρες σε εργάσιμες. Alert αν η ουρά έχει case > 48 ωρών.

**Μετρικές:** μέσος χρόνος moderation · % approve / changes / reject · cases ανά moderator.

### 3.2 Επαλήθευση γραφείων

| Βήμα | Λεπτομέρεια |
|---|---|
| Ουρά | `/admin/agencies?status=pending_verification` |
| Έλεγχος | Αποτέλεσμα lookup ΓΕΜΗ/ΑΑΔΕ + έγγραφα + αριθμός μητρώου μεσίτη |
| Απόφαση | verify · request_documents · reject |
| Μετά | Email στο γραφείο· audit |

### 3.3 Διαχείριση κανόνων Golden Visa (το πιο ευαίσθητο admin journey)

```mermaid
flowchart LR
    N[Αλλαγή νόμου<br/>ΦΕΚ / εγκύκλιος] --> D[Draft ruleset<br/>ζώνες · όρια · routes]
    D --> DR[Dry run<br/>σε όλες τις published]
    DR --> R[Αναφορά αντίκτυπου<br/>X αγγελίες αλλάζουν]
    R --> L{Νομικός έλεγχος<br/>+ golden files}
    L -->|διορθώσεις| D
    L -->|OK| AP[Approve<br/>platform admin]
    AP --> SCH[Scheduled activation<br/>effective_from]
    SCH --> RE[Re-evaluation job<br/>system journey 5.2]
```

**Κανόνες**
- Μόνο **platform admin** εγκρίνει· ο moderator μπορεί μόνο να προτείνει draft.
- **Το dry run είναι υποχρεωτικό** (το κουμπί approve είναι ανενεργό χωρίς αναφορά dry run για την τρέχουσα έκδοση του draft).
- Κάθε ruleset έχει `legal_reference` (π.χ. αριθμός ΦΕΚ) και τα 200 golden files πρέπει να περνάνε.
- Rollback: επανενεργοποίηση του προηγούμενου ruleset → ίδιο re-evaluation.

### 3.4 Αναφορές από χρήστες

Κάθε σελίδα ακινήτου έχει «Report this listing» → `POST /api/public/reports` → `moderation_case(reason=reported)`. Τρεις ανεξάρτητες αναφορές μέσα σε 7 μέρες → αυτόματο pause μέχρι τον έλεγχο.

---

## 4. Partner lawyer journey

**Ποιος:** Δικηγόρος μετανάστευσης/ακινήτων, συνεργάτης της πλατφόρμας.

**Στόχος:** «Να παίρνω σοβαρούς πελάτες, με τα στοιχεία που χρειάζομαι, χωρίς spam.»

**Στο Phase B είναι εσκεμμένα απλό:** δεν υπάρχει portal δικηγόρων. Η επικοινωνία γίνεται με email.

| Βήμα | Λεπτομέρεια |
|---|---|
| 1. Ένταξη | Ο admin προσθέτει τον δικηγόρο (`partner_lawyer`): γλώσσες, περιοχές, ενεργός |
| 2. Referral | Lead με consent → επιλογή δικηγόρου (γλώσσα επενδυτή, round-robin) → email με **μόνο τα απαραίτητα**: όνομα, email, χώρα, γλώσσα, ακίνητο (link), μήνυμα |
| 3. Επιβεβαίωση | Link «Ανέλαβα / Δεν μπορώ» στο email → `PATCH /api/partner/referrals/{token}` (signed token, χωρίς login) |
| 4. Δεν απάντησε σε 48h | Ανάθεση στον επόμενο δικηγόρο· ο επενδυτής δεν περιμένει |

**Κανόνες & privacy**
- Χωρίς consent, **καμία** πληροφορία δεν φεύγει προς δικηγόρο.
- Το κείμενο του consent αποθηκεύεται με έκδοση (`lead_consent`).
- Η αμοιβή referral και η νομιμότητά της είναι **ανοιχτό ερώτημα για νομικό έλεγχο** (κώδικας δεοντολογίας δικηγόρων).

**Μετρικές:** % leads με consent · χρόνος ανάληψης · % ανακατανομών.

---

## 5. System journeys (χωρίς άνθρωπο)

Αυτά τρέχουν στο παρασκήνιο, αλλά αν αποτύχουν, χαλάνε τα ανθρώπινα journeys.

| # | Journey | Trigger | Τι κάνει | Αν αποτύχει |
|---|---|---|---|---|
| 5.1 | Event publication (Spring Modulith) | στο commit | Τα events γράφονται στο `event_publication` και τα `@Externalized` φεύγουν στο RabbitMQ· ο worker τα καταναλώνει | Επανάληψη στο restart· DLQ· alert αν incomplete > 500 ή > 10′ |
| 5.2 | Ruleset activation | `effective_from` | Retire παλιό → activate νέο → re-evaluate όλα σε batches των 500 → αλλαγές σε moderation → email στα γραφεία → revalidate landing pages | Το job είναι restartable (κρατάει checkpoint)· μέχρι να τελειώσει, τα badges με παλιό ruleset κρύβονται |
| 5.3 | XML imports | κάθε 4h ανά feed | Βλ. §2.4 | Αναφορά λαθών στον agency admin· 3 συνεχόμενα failed → pause feed + email |
| 5.4 | Retention | ημερήσια | Anonymize leads > 24 μηνών, διαγραφή ανεπιβεβαίωτων saved searches > 48h | Alert· idempotent |
| 5.5 | FX rates | ημερήσια | ECB → `fx_rate` | Χρήση της τελευταίας γνωστής τιμής + ένδειξη ημερομηνίας |
| 5.6 | Sitemaps | ωριαία | Sitemap index ανά γλώσσα | Ο παλιός sitemap μένει· alert |
| 5.7 | Lead SLA | ωριαία | Υπενθύμιση στα 24h, καταγραφή στα 72h | — |
| 5.8 | Saved search digest | 09:00 ανά timezone | Digest email | Επόμενη μέρα συγχωνεύει |
| 5.9 | Stripe reconciliation | ημερήσια | Σύγκριση συνδρομών με Stripe (πιάνει χαμένα webhooks) | Alert |

---

## 6. Οριζόντια θέματα

### 6.1 Ποιος βλέπει τι (data visibility)

| Δεδομένο | Επενδυτής | Agent | Agency owner | Άλλο γραφείο | Moderator | Δικηγόρος |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| Published αγγελία | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Ακριβής διεύθυνση | – | ✓ | ✓ | – | ✓ | – |
| Draft / in review | – | ✓ | ✓ | – | ✓ | – |
| Lead (στοιχεία επενδυτή) | δικό του | αν ανατεθεί | ✓ | **–** | audit μόνο | με consent |
| Στατιστικά αγγελίας | – | ✓ | ✓ | – | ✓ | – |
| Έγγραφα επαλήθευσης | – | – | ✓ | – | ✓ | – |
| Συνδρομή / τιμολόγια | – | – | ✓ | – | admin | – |

### 6.2 Ειδοποιήσεις (ποιος παίρνει τι email)

| Event | Επενδυτής | Γραφείο | Δικηγόρος | Platform |
|---|:-:|:-:|:-:|:-:|
| `lead.created` | επιβεβαίωση | νέο lead | (consent) referral | – |
| `listing.published` | digest (saved search) | «Δημοσιεύτηκε» | – | – |
| `listing.changes_requested` | – | σχόλια | – | – |
| `eligibility.changed` | – | λίστα επηρεασμένων | – | αναφορά |
| `agency.verified` | – | «Επιλέξτε πακέτο» | – | – |
| `invoice.payment_failed` | – | «Ενημερώστε την κάρτα» | – | – |
| `lead.sla_24h` | – | υπενθύμιση | – | – |
| `import.failed` | – | αναφορά λαθών | – | (3 συνεχόμενα) |

Όλα τα emails: στη γλώσσα του παραλήπτη, με unsubscribe όπου δεν είναι transactional.

### 6.3 Funnel μετρικών (το dashboard του Product Owner)

```mermaid
flowchart LR
    V[Επισκέψεις] --> S[Αναζητήσεις]
    S --> P[Προβολές ακινήτου]
    P --> L[Leads]
    L --> C[Contacted < 24h]
    C --> W[Won]
```

| Πλευρά | KPI | Στόχος αρχικά |
|---|---|---|
| Επενδυτής | Σελίδα ακινήτου → lead | 1–3% |
| Επενδυτής | Αναζητήσεις με 0 αποτελέσματα | < 15% |
| Γραφείο | Sign up → πρώτη δημοσιευμένη αγγελία | < 7 μέρες |
| Γραφείο | Leads με απάντηση < 24h | > 80% |
| Πλατφόρμα | Χρόνος moderation | < 24h |
| Πλατφόρμα | Leads που χάθηκαν | **0** |

---

## 7. Τι σημαίνει αυτό για την υλοποίηση

Η ανάλυση έβγαλε μερικά πράγματα που **δεν** υπήρχαν στο αρχικό Phase B doc. Προσθέστε τα στο backlog:

| # | Νέο στοιχείο | Από | Γιατί |
|---|---|---|---|
| 1 | `listing_revision` (pending αλλαγές ενώ η αγγελία μένει online) | §2.5 | Ο μεσίτης δεν χάνει την αγγελία επειδή διόρθωσε την τιμή |
| 2 | Eligibility **preview** πριν την υποβολή | §2.3 | Λιγότερα changes requested, γρηγορότερο onboarding |
| 3 | Idempotency-Key στα public POST | §1.5 | Κανένα διπλό lead |
| 4 | `lead_consent` με έκδοση κειμένου | §1.5, §4 | GDPR απόδειξη |
| 5 | Private S3 bucket για έγγραφα | §2.2 | Τα έγγραφα επαλήθευσης δεν είναι δημόσια |
| 6 | Four-eyes moderation για οριακές τιμές | §3.1 | Εκεί κρύβονται τα «στρογγυλέματα» |
| 7 | Report listing + auto-pause | §3.4 | Αυτο-αστυνόμευση από τους χρήστες |
| 8 | Δημόσιο response time γραφείου | §1.6 | Μηχανισμός ποιότητας χωρίς αστυνόμευση |
| 9 | Stripe reconciliation job | §5.9 | Πιάνει χαμένα webhooks |
| 10 | Slug history + 301 / 410 για sold | §1.4 | Κρατάει το SEO |
| 11 | Ένα `ListingSpecification` για αναζήτηση **και** saved searches | §1.7 | Τα alerts δεν διαφωνούν με την αναζήτηση |
| 12 | Προκαθορισμένα mappings για 2–3 CRM | §2.4 | Το XML import δουλεύει από την πρώτη μέρα για τα pilot γραφεία |

### Προτεινόμενη σειρά υλοποίησης (με βάση τα journeys)

Η σειρά ακολουθεί το **κρίσιμο μονοπάτι**: τίποτα δεν έχει αξία αν δεν μπορεί να ανέβει και να δημοσιευτεί μία αγγελία.

1. **B2 → B3 → B4 → B5** (αγγελία → eligibility → moderation → publish) με seed γραφείο, χωρίς onboarding
2. **A2 → A3** (αναζήτηση + σελίδα ακινήτου) πάνω στις δημοσιευμένες αγγελίες
3. **A4 → A5** (leads + outbox + emails)
4. **B1** (onboarding + επαλήθευση) και **billing**
5. **§3.3** (rules admin + dry run) και **5.2** (re-evaluation)
6. **B2′** (XML import), saved searches, partner lawyers

Μετά το βήμα 3 έχετε ένα **demo end-to-end** που μπορείτε να δείξετε σε pilot γραφεία, πριν ακόμα υπάρχει self-service onboarding.

---

## Ανοιχτά ερωτήματα για τον Product Owner (συγκεντρωτικά)

1. Λογαριασμός επενδυτή στο Phase B ή μόνο saved searches;
2. Ο agent βλέπει όλα τα leads του γραφείου ή μόνο τα δικά του; (default ανά γραφείο)
3. Δημόσιο response time γραφείου: ναι/όχι;
4. Αμοιβή referral δικηγόρων: νομικά επιτρεπτό; ποσό;
5. Downgrade πακέτου: ποιος διαλέγει ποιες αγγελίες μένουν;
6. Πόσες αναφορές για auto-pause; (πρόταση: 3 σε 7 μέρες)
7. Ποια CRM χρησιμοποιούν τα pilot γραφεία; (για τα πρώτα mappings)

---

*Τέλος εγγράφου.*
