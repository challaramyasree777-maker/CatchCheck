# Measurement and Device Validation Plan

> **Status:** Planned test protocol. No accuracy, latency, battery or device-performance result is claimed yet.

## Goal

Determine whether the mat-based image pipeline can provide a useful screening measurement under controlled landing-centre conditions, and identify cases where it must abstain.

## Study design

### Reference setup

- Use a physical measuring board or calibrated tape appropriate to the species' verified measurement convention.
- Photograph the same specimen under documented conditions.
- Record the reference measurement, phone estimate, uncertainty interval, lighting, camera distance, mat ID, phone model and operator.
- Use 30–50 observations for the initial engineering benchmark. This is a prototype target, not a statistically powered fisheries study.
- Cover the selected species and a range of sizes, especially near each verified MLS threshold.
- Obtain appropriate permission and handle specimens humanely. Printed cut-outs can test geometry plumbing, but not real-fish segmentation or measurement accuracy.

### Test conditions

| Condition | What to vary |
|---|---|
| Lighting | Diffuse, dim, directional glare |
| Orientation | Mat aligned, rotated, moderate tilt |
| Surface | Dry, reflective / wet where safe |
| Specimen | Straight, curved, bent, partly hidden |
| Arrangement | Isolated, touching, overlapping |
| Size | Below, near and above verified MLS |
| Repeatability | Multiple captures and operators |

## Metrics

| Metric | Definition / reporting |
|---|---|
| Mean absolute error | Mean absolute difference from reference, in cm |
| Median absolute error | Median absolute difference, in cm |
| 95th percentile error | 95th percentile of absolute error |
| Bias | Mean signed difference; reveals systematic over- or under-estimation |
| Repeatability | Variation across repeated captures of the same specimen |
| Screening sensitivity | Fraction of reference-below-threshold cases flagged below-size or borderline, with policy stated |
| False-compliant rate | Fraction of reference-below-threshold cases incorrectly marked compliant |
| Abstention rate | Fraction sent for manual remeasurement |
| Processing latency | Capture completion to result display |
| Resource use | Peak memory, energy / battery and thermal state during a defined test |

Report results by species and capture condition. Do not hide difficult cases inside an overall average.

## Test gates

**Gate A — calibration:** mat marker detection and scale conversion work on known printed reference objects. Confirm printer scaling and camera geometry.

**Gate B — single specimen:** measure isolated, straight specimens against the reference board. Establish error distribution and repeatability.

**Gate C — multi-specimen:** test separation of touching fish and determine when overlap must cause abstention.

**Gate D — threshold screening:** test specimens close to MLS and tune uncertainty / abstention behaviour against the false-compliant risk.

**Gate E — device:** repeat the agreed suite on the actual finalist handset when provided. Record OS version, camera settings, thermal state and whether processing ran on CPU or an available delegate.

A gate is not passed because a demo looks plausible. Store raw measurements, test conditions, version identifiers and failure examples so results can be reproduced.

## Benchmark report template

| Field | Value |
|---|---|
| Date / operator | Pending |
| Phone / OS | Pending |
| App commit / build | Pending |
| Mat version / print verification | Pending |
| Species / convention | Pending verification |
| Number of observations | Pending |
| MAE / median / P95 | Not measured |
| False-compliant rate | Not measured |
| Abstention rate | Not measured |
| Capture-to-result latency | Not measured |
| Peak memory / thermal notes | Not measured |
| Limitations observed | Pending |

## Reporting rules

- Never report a result without sample count and test conditions.
- Never generalise a small prototype sample to all species, ports or landing centres.
- Keep cut-out tests separate from real-fish accuracy results.
- Preserve failures and exclusions in the report.
- Change the algorithm with a recorded version and rerun the relevant tests.
