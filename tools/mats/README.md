# CatchCheck Reference Mat PDFs

## What these are

Printable reference mats for calibrating the CatchCheck camera pipeline.
Each mat carries four **ArUco DICT_4X4_50** fiducial markers (IDs 0–3)
at precisely known physical coordinates. The app uses these markers to
compute a perspective-transformation (homography) and convert pixel
distances into real-world millimetres.

## Files

| File | Paper | Background |
|---|---|---|
| `CatchCheck_Mat_A3_DarkNavy.pdf`  | A3 (420 × 297 mm) | Dark navy    |
| `CatchCheck_Mat_A3_LightGrey.pdf` | A3 (420 × 297 mm) | Light grey   |
| `CatchCheck_Mat_A4_DarkNavy.pdf`  | A4 (297 × 210 mm) | Dark navy    |
| `CatchCheck_Mat_A4_LightGrey.pdf` | A4 (297 × 210 mm) | Light grey   |

## Printing

> **Print at Actual Size / 100 %.  Do NOT select "Fit to Page" or "Scale to Fit".**

Any scaling will change the physical marker coordinates and **silently
invalidate all measurements**. After printing, verify the scale with the
steps below before using the mat.

### How to verify

1. **Calibration bar** — measure the 100 mm bar printed near the bottom
   of the mat with a ruler. If it does not measure exactly 100 mm, your
   printer has scaled the output. Reprint with scaling disabled.

2. **Marker width** — measure one marker square from outer edge to outer
   edge (includes the ArUco white border). The A3 markers are 60 × 60 mm;
   the A4 markers are 50 × 50 mm.

3. **Quiet zone** — a 10 mm printed white border surrounds every marker
   outside the marker square itself. Verify that the white quiet zone
   extends at least 10 mm beyond each edge of the marker on the printout.
   This is the margin the ArUco detector needs for reliable detection.

4. **Marker-centre spacing** — measure the distance between the centres
   of opposite markers:

   | Mat | Horizontal spacing | Vertical spacing |
   |-----|-------------------|------------------|
   | A3  | 320 mm            | 197 mm           |
   | A4  | 217 mm            | 130 mm           |

   The centre of each marker is printed as a tiny label and is located at
   the midpoint of the marker square.

## Marker coordinates

All coordinates are in **millimetres**, measured from the **top-left
corner** of the page. The marker origin is its **top-left corner**
(outer edge of the marker square, **not** including the quiet zone).
Each marker has a **10 mm white quiet zone** extending beyond the marker
on all four sides.

### A3 mat  (420 × 297 mm, marker 60 × 60 mm, quiet zone 10 mm)

| ID  | Top-left (x, y) | Centre (x, y) |
|-----|----------------|--------------|
| 0   | ( 20,  20)     | ( 50,  50)   |
| 1   | (340,  20)     | (370,  50)   |
| 2   | (340, 217)     | (370, 247)   |
| 3   | ( 20, 217)     | ( 50, 247)   |

**H-centre spacing:**  370 − 50 = **320 mm**
**V-centre spacing:**  247 − 50 = **197 mm**

### A4 mat  (297 × 210 mm, marker 50 × 50 mm, quiet zone 10 mm)

| ID  | Top-left (x, y) | Centre (x, y) |
|-----|----------------|--------------|
| 0   | ( 15,  15)     | ( 40,  40)   |
| 1   | (232,  15)     | (257,  40)   |
| 2   | (232, 145)     | (257, 170)   |
| 3   | ( 15, 145)     | ( 40, 170)   |

**H-centre spacing:**  257 − 40 = **217 mm**
**V-centre spacing:**  170 − 40 = **130 mm**

## Using the mat

1. Place the mat on a flat surface.
2. Position the fish (or object) within the four markers.
3. Capture an image with the CatchCheck app.
4. The app detects the four ArUco markers, solves the homography,
   and computes the pixel-to-mm scale.

## ArUco dictionary

- **Dictionary:**  `DICT_4X4_50`  (4-bit-per-side markers, 50 in total)
- **Marker IDs used:**  0, 1, 2, 3
- **Border bits:**  1  (standard white border embedded in the marker image)
- **Quiet zone:**  10 mm printed white border around every marker (outside the marker square)

## Re-generating

```bash
python tools/make_mat.py
```

Output lands in `tools/mats/`. Requires `opencv-python` (with contrib)
and `reportlab`.
