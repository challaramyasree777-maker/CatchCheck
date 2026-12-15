# Kerala MLS Rules — Verification and Data Workflow

> **Status:** Research and schema plan. No authoritative species threshold is populated in this repository. Do not use this document as a legal reference or operational rule table.

## What the source review currently establishes

The sources point to more than one legal instrument. They must not be collapsed into a single assumed “58-species notification.”

- MPEDA's [State Marine Fishing Regulation summary](https://mpeda.gov.in/fishers/?page_id=1921) lists **G.O. (P) No. 40/2015/F&PD dated 24 July 2015** and **G.O. (P) No. 11/2017/F&PD dated 17 May 2017** as the orders notifying MLS for **58 species caught off Kerala**.
- The CMFRI Digital Repository holds a [Kerala Government Gazette notification dated 17 May 2022](https://eprints.cmfri.org.in/15933/), Vol. XI No. 1594, S.R.O. No. 484/2022. This is a distinct instrument; its precise scope, legal effect and relationship to the 2015 / 2017 orders must be checked against the full official text and any later instruments. The repository record alone does not establish the currently operative schedule in December 2026.
- A [PIB release dated 11 February 2026](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2226347&lang=1&reg=1) states that Kerala is among the states that have notified MLS for fish, including pomfrets. It does not provide the complete Kerala species schedule.

These sources establish a credible research trail, but do **not** supply a complete, current, legally reviewed table for this application. Obtain the original 2015 and 2017 Government Orders, the 2022 Gazette, and every later amendment or replacement from an authoritative government source before implementing a production ruleset.

## Authoritative sources to retrieve

- [Kerala Fisheries Department — Acts and Rules](https://www.fisheries.kerala.gov.in/acts_rules)
- [Kerala Government e-Gazette portal](https://compose.kerala.gov.in/)
- [CMFRI repository — 2022 Gazette record](https://eprints.cmfri.org.in/15933/)
- [MPEDA — State MRF Act summary](https://mpeda.gov.in/fishers/?page_id=1921) (secondary index to order numbers, not a substitute for the Gazette)
- [PIB — Catch limits for fishing, 11 February 2026](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2226347&lang=1&reg=1)

## Transcription protocol

For every candidate species:

1. Retrieve the original official order or Gazette and confirm that it is operative.
2. Check for amendments, supersession, extensions, withdrawals or replacement notifications through the current date.
3. Locate the exact species row and transcribe the name exactly as printed.
4. Record the minimum size and unit without rounding.
5. Record the length definition or measurement convention exactly as stated. Total length, fork length, standard length and other definitions are not interchangeable.
6. Record geographic scope, effective date, exclusions and special conditions.
7. Have a second reviewer compare every field with the source document.
8. Keep the source page reference, reviewer, review date and source-file hash.
9. Do not enable the rule in a release until the legal schedule and interpretation have been reviewed.

If the notification does not specify a measurement convention clearly enough for image measurement, mark that species unsupported until an authoritative interpretation is obtained.

## Proposed rule record

The following is a schema illustration, not a valid populated legal rule:

~~~json
{
  "schemaVersion": "1.0",
  "rulesetId": "kerala-mls-demo-only",
  "rulesetVersion": "0.0.0-demo",
  "status": "TEST_ONLY",
  "jurisdiction": "Kerala, India",
  "source": {
    "title": "Official Kerala Government Order — exact instrument pending",
    "publicationDate": null,
    "orderNumber": null,
    "sourceUrl": null,
    "sourceFileSha256": null
  },
  "rules": [
    {
      "speciesId": "SPECIES_ID_TO_VERIFY",
      "commonName": "PLACEHOLDER — NOT A LEGAL ENTRY",
      "scientificName": null,
      "minimumLegalSize": null,
      "unit": "cm",
      "measurementConvention": "UNVERIFIED",
      "effectiveFrom": null,
      "effectiveTo": null,
      "gazettePage": null,
      "reviewStatus": "NOT_VERIFIED"
    }
  ],
  "signature": null
}
~~~

Production packages must reject null thresholds, placeholder species, unverified measurement conventions and expired or superseded instruments.

## Screening logic and uncertainty

Let T be the verified MLS threshold and [Llow, Lhigh] be the validated uncertainty interval for a fish observation.

- **Below-size screening flag:** the entire supported interval is below the threshold.
- **Compliant screening result:** the entire supported interval is at or above the threshold.
- **Borderline / remeasure:** the interval crosses the threshold or image quality is insufficient.

For a simple interval model, the provisional comparison is:
- Below-size when Lhigh < T.
- Compliant when Llow >= T.
- Borderline otherwise.

This is a proposed engineering rule, not wording from a Government Order. The uncertainty interval must be calibrated from physical measurements before operational use.

## Batch summaries

The first version should report the number of fish observed, number flagged below size, number marked compliant and number requiring remeasurement. A percentage or range is meaningful only when the denominator and exclusions are explicit.

Do **not** encode a batch-violation percentage, seizure rule or enforcement determination based on an assumed “more than 50%” threshold. That legal wording has not been verified from an operative source in this project. Show a descriptive screening summary until the exact current rule is independently confirmed.

## Change management

Each released rules package should include a monotonic version, unique ID, source instrument identifiers, effective dates, cryptographic hash, publisher signature, validity period, jurisdiction, human-readable change log and superseded status.

Every evidence record stores the exact ruleset ID, version and hash used. A new package must not silently rewrite old results.
