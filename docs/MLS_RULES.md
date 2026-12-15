# Kerala MLS Rules — Verification and Data Workflow

> **Status:** Research and schema plan. No authoritative species threshold is populated in this repository. Do not use this document as a legal reference or operational rule table.

## Authoritative starting point

The CMFRI Digital Repository lists the **Kerala Government Gazette, Fisheries and Ports (B) Department Notification (Minimum Legal Size), Vol. XI No. 1594, dated 17 May 2022**.

- [CMFRI repository entry and Gazette record](https://eprints.cmfri.org.in/15933/)
- [Government of Kerala Fisheries Department](https://fisheries.kerala.gov.in/)
- [Government of Kerala e-Gazette portal](https://compose.kerala.gov.in/)

The 2022 Gazette is a starting source. Before encoding any rule, check whether it has been amended, superseded, extended or interpreted by a later official notification. Obtain the original Gazette file and retain an archival copy with its publication details.

## Transcription protocol

For every candidate species:

1. Locate the exact row in the official notification.
2. Transcribe the name exactly as printed and map it to a stable internal species ID.
3. Record the minimum size and unit without rounding.
4. Record the length definition or measurement convention exactly as stated. Total length and fork length are not interchangeable.
5. Record geographic scope, effective date, exclusions and special conditions.
6. Search official sources for later amendments or superseding instruments.
7. Have a second reviewer compare every field with the Gazette.
8. Keep the source page reference, reviewer, review date and source-file hash.
9. Do not enable the rule in a release until the legal schedule and interpretation have been checked.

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
    "title": "Kerala Government Gazette — Minimum Legal Size notification",
    "publicationDate": "2022-05-17",
    "volume": "XI",
    "number": "1594",
    "sourceUrl": "https://eprints.cmfri.org.in/15933/",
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

Production packages must reject null thresholds, placeholder species and unverified measurement conventions.

## Screening logic and uncertainty

Let T be the verified MLS threshold and [Llow, Lhigh] be the validated uncertainty interval for a fish observation.

- **Below-size screening flag:** the entire supported interval is below the threshold.
- **Compliant screening result:** the entire supported interval is at or above the threshold.
- **Borderline / remeasure:** the interval crosses the threshold or image quality is insufficient.

For a simple interval model, the provisional comparison is:
- Below-size when Lhigh < T.
- Compliant when Llow >= T.
- Borderline otherwise.

This is a proposed engineering rule, not wording from the Gazette. The uncertainty interval must be calibrated from physical measurements before operational use.

## Batch summaries

The first version should report the number of fish observed, number flagged below size, number marked compliant and number requiring remeasurement. A percentage or range is meaningful only when the denominator and exclusions are explicit.

Do **not** encode a batch-violation percentage, seizure rule or enforcement determination based on an assumed “more than 50%” threshold. That legal wording was not verified in the research notes. Show a descriptive screening summary until the exact operative rule is independently confirmed.

## Change management

Each released rules package should include a monotonic version, unique ID, source notification identifiers, effective dates, cryptographic hash, publisher signature, validity period, jurisdiction, human-readable change log and superseded status.

Every evidence record stores the exact ruleset ID, version and hash used. A new package must not silently rewrite old results.
