#!/usr/bin/env python3
"""
CatchCheck Reference Mat Generator
===================================

Generates printable A3 and A4 reference-mat PDFs with
ArUco DICT_4X4_50 markers at known physical coordinates.

Usage
-----
    python tools/make_mat.py          # generates all four PDFs
    python tools/make_mat.py --list   # print marker coordinates only

Output
------
    tools/mats/
        CatchCheck_Mat_A3_DarkNavy.pdf
        CatchCheck_Mat_A3_LightGrey.pdf
        CatchCheck_Mat_A4_DarkNavy.pdf
        CatchCheck_Mat_A4_LightGrey.pdf
        README.md
"""

import argparse
import sys
from io import BytesIO
from pathlib import Path

import cv2
import numpy as np
from reportlab.lib.colors import HexColor
from reportlab.lib.pagesizes import A3, A4
from reportlab.lib.units import mm
from reportlab.lib.utils import ImageReader
from reportlab.pdfgen import canvas

# ---------------------------------------------------------------------------
# Constants
# ---------------------------------------------------------------------------

DICT_ID   = cv2.aruco.DICT_4X4_50
MARKER_IDS = [0, 1, 2, 3]

# ReportLab page tuples are (width_pt, height_pt); we swap Y/X for landscape.
A3_LANDSCAPE  = (A3[1], A3[0])   # 420×297 mm  →  (1190.55, 841.89) pt
A4_LANDSCAPE  = (A4[1], A4[0])   # 297×210 mm  →  ( 841.89, 595.28) pt

PT_PER_MM = mm  # = 2.8346…

QUIET_ZONE_MM = 10  # white border around every marker, added to improve ArUco detection

# ---------------------------------------------------------------------------
# Mat definitions  (all dimensions in mm, origin = top-left)
# ---------------------------------------------------------------------------

MAT_DEFS = {
    "A3": {
        "label":            "A3 · 420 × 297 mm",
        "page_points":      A3_LANDSCAPE,
        "width_mm":         420,
        "height_mm":        297,
        "marker_size_mm":   60,
        "margin_mm":        20,
        "marker_px":        600,          # marker raster resolution
    },
    "A4": {
        "label":            "A4 · 297 × 210 mm",
        "page_points":      A4_LANDSCAPE,
        "width_mm":         297,
        "height_mm":        210,
        "marker_size_mm":   50,
        "margin_mm":        15,
        "marker_px":        500,
    },
}

# Colour themes
COLOURS = {
    "dark_navy": {
        "bg":          HexColor("#0D1B2A"),
        "text":        HexColor("#E0E8F0"),
        "accent":      HexColor("#4FC3F7"),
        "calib_line":  HexColor("#FFFFFF"),
    },
    "light_grey": {
        "bg":          HexColor("#E8E8E8"),
        "text":        HexColor("#1A1A2E"),
        "accent":      HexColor("#0D47A1"),
        "calib_line":  HexColor("#1A1A2E"),
    },
}

# ---------------------------------------------------------------------------
# Marker geometry helpers
# ---------------------------------------------------------------------------

def top_left(mm_top, mm_left):
    """Shorthand: (x, y) pair in mm from top-left origin."""
    return (mm_left, mm_top)


def compute_marker_positions(width_mm, height_mm, marker_mm, margin_mm):
    """Return {marker_id: {top_left: (x,y), centre: (x,y)}} in mm.

    Layout  (viewed from above, origin = top-left corner of page):
      ┌──────────────────────────────────────────────┐
      │  ID 0 ────────────────────────────── ID 1    │
      │   │                                      │    │
      │   │          measurement area            │    │
      │   │                                      │    │
      │  ID 3 ────────────────────────────── ID 2    │
      └──────────────────────────────────────────────┘
    """
    W, H   = width_mm, height_mm
    S      = marker_mm
    M      = margin_mm

    pos = {}
    # ID 0 — top-left corner
    pos[0] = {"top_left": (M, M), "centre": (M + S/2, M + S/2)}
    # ID 1 — top-right corner
    pos[1] = {"top_left": (W - M - S, M), "centre": (W - M - S/2, M + S/2)}
    # ID 2 — bottom-right corner
    pos[2] = {"top_left": (W - M - S, H - M - S), "centre": (W - M - S/2, H - M - S/2)}
    # ID 3 — bottom-left corner
    pos[3] = {"top_left": (M, H - M - S), "centre": (M + S/2, H - M - S/2)}

    return pos


def marker_spacing(positions):
    """Return (h_spacing_mm, v_spacing_mm) between opposing marker centres."""
    cx = [positions[i]["centre"][0] for i in MARKER_IDS]
    cy = [positions[i]["centre"][1] for i in MARKER_IDS]
    return max(cx) - min(cx), max(cy) - min(cy)


# ---------------------------------------------------------------------------
# ArUco marker image
# ---------------------------------------------------------------------------

def generate_marker_png(dictionary, marker_id, side_pixels=600):
    """Return a BytesIO containing a PNG of the marker (black cells on white)."""
    grey = cv2.aruco.generateImageMarker(dictionary, marker_id, side_pixels, borderBits=1)
    bgr  = cv2.cvtColor(grey, cv2.COLOR_GRAY2BGR)
    ok, data = cv2.imencode(".png", bgr)
    if not ok:
        raise RuntimeError(f"Failed to encode marker {marker_id}")
    return BytesIO(data.tobytes())


# ---------------------------------------------------------------------------
# PDF coordinate helpers  (ReportLab uses bottom-left origin; we use top-left)
# ---------------------------------------------------------------------------

def pdf_x(x_mm):
    return x_mm * PT_PER_MM


def pdf_y(y_mm, object_height_mm, page_height_mm):
    """Convert a top-left y_mm to ReportLab's bottom-left y."""
    return (page_height_mm - y_mm - object_height_mm) * PT_PER_MM


def pdf_w(obj_mm):
    return obj_mm * PT_PER_MM


# ---------------------------------------------------------------------------
# Drawing helpers
# ---------------------------------------------------------------------------

def draw_calibration_bar(c, page_w_mm, page_h_mm, bar_length_mm, colour, text_colour):
    """Draw a 100-mm calibration bar centred horizontally near the bottom."""
    bar_y_mm  = page_h_mm - 22        # 22 mm from bottom edge
    tick_h_mm = 5                      # tick mark height
    bar_x_mid = page_w_mm / 2
    bar_half  = bar_length_mm / 2

    x1_mm = bar_x_mid - bar_half
    x2_mm = bar_x_mid + bar_half

    # main bar
    c.setStrokeColor(colour)
    c.setLineWidth(1.2)
    y_pt = pdf_y(bar_y_mm, 0, page_h_mm)
    c.line(pdf_x(x1_mm), y_pt, pdf_x(x2_mm), y_pt)

    # end ticks
    c.setLineWidth(1.5)
    for x_mm in (x1_mm, x2_mm):
        c.line(pdf_x(x_mm), y_pt - tick_h_mm * PT_PER_MM / 2,
               pdf_x(x_mm), y_pt + tick_h_mm * PT_PER_MM / 2)

    # arrow heads (small triangles)
    arrow_w = 3  # mm
    for x_mm, dx in ((x1_mm, +1), (x2_mm, -1)):
        tip_x  = pdf_x(x_mm)
        base_x = pdf_x(x_mm + dx * arrow_w)
        c.setFillColor(colour)
        c.setStrokeColor(colour)
        path = c.beginPath()
        path.moveTo(tip_x, y_pt - arrow_w * PT_PER_MM)
        path.lineTo(base_x, y_pt)
        path.lineTo(tip_x, y_pt + arrow_w * PT_PER_MM)
        path.close()
        c.drawPath(path, fill=1, stroke=0)

    # label
    c.setFillColor(text_colour)
    c.setFont("Helvetica", 8)
    label_y = pdf_y(bar_y_mm - 2, 0, page_h_mm)  # 2 mm below bar baseline
    c.drawCentredString(pdf_x(bar_x_mid), label_y, f"{int(bar_length_mm)} mm")


def draw_quiet_zone(c, tl_x_mm, tl_y_mm, marker_mm, quiet_zone_mm, page_h_mm):
    """Draw a white filled rectangle around a marker (the quiet zone / border).

    The quiet zone extends ``quiet_zone_mm`` beyond each edge of the marker,
    giving the ArUco detector a clean white margin.
    """
    qz_x = tl_x_mm - quiet_zone_mm
    qz_y = tl_y_mm - quiet_zone_mm
    qz_size = marker_mm + 2 * quiet_zone_mm

    c.setFillColor(HexColor("#FFFFFF"))
    c.setStrokeColor(HexColor("#FFFFFF"))
    c.setLineWidth(0)
    c.rect(pdf_x(qz_x),
           pdf_y(qz_y, qz_size, page_h_mm),
           pdf_w(qz_size),
           pdf_w(qz_size),
           fill=1, stroke=0)


def draw_marker_label(c, marker_id, cx_mm, cy_mm, marker_mm, text_colour,
                      page_h_mm, quiet_zone_mm):
    """Place a small 'ID N' label centred below the marker, outside the quiet zone."""
    c.setFillColor(text_colour)
    c.setFont("Helvetica", 7)
    # Position label 2 mm below the quiet zone (which extends quiet_zone_mm
    # beyond the marker edge).
    label_y = pdf_y(cy_mm + marker_mm / 2 + quiet_zone_mm + 2, 0, page_h_mm)
    c.drawCentredString(pdf_x(cx_mm), label_y, f"ID {marker_id}")


def draw_info_panel(c, mat_def, positions, theme_c, page_w_mm, page_h_mm,
                    calib_mm, quiet_zone_mm):
    """Draw a small dimension panel at the top-centre of the mat, clear of quiet zones.

    The panel must fit in the strip above the top markers' quiet zones,
    whose top edge is at ``margin - quiet_zone`` mm from the page top.
    """
    s = mat_def["marker_size_mm"]
    m = mat_def["margin_mm"]
    h_spacing, v_spacing = marker_spacing(positions)

    # Available height above the top markers' quiet zone
    avail_h = m - quiet_zone_mm  # mm from page top to quiet-zone top edge

    line = (
        f"Marker {s}×{s} mm"
        f"  |  H-spacing {h_spacing:.0f} mm"
        f"  |  V-spacing {v_spacing:.0f} mm"
        f"  |  Cal bar {int(calib_mm)} mm"
        f"  |  Quiet zone {quiet_zone_mm} mm"
    )

    panel_x_mm = 10
    panel_w_mm = page_w_mm - 20

    if avail_h >= 6:
        # Enough room for a background box with text
        panel_y = 1
        panel_h_mm = avail_h - 2
        c.setFillColor(theme_c["bg"])
        c.setStrokeColor(theme_c["accent"])
        c.setLineWidth(0.5)
        c.roundRect(pdf_x(panel_x_mm),
                    pdf_y(panel_y + panel_h_mm, 0, page_h_mm),
                    pdf_w(panel_w_mm),
                    pdf_w(panel_h_mm),
                    3 * PT_PER_MM, fill=1, stroke=1)
        text_y = pdf_y(panel_y + panel_h_mm / 2 + 2, 0, page_h_mm)
        c.setFont("Helvetica", 6)
    else:
        # Tight fit — text only, no background box
        text_y = pdf_y(avail_h / 2 + 1.5, 0, page_h_mm)
        c.setFont("Helvetica", 5)

    c.setFillColor(theme_c["text"])
    c.drawCentredString(pdf_x(page_w_mm / 2), text_y, line)


def draw_corner_coord_table(c, positions, mat_def, theme_c, page_h_mm):
    """Draw a small table of marker corner coordinates in the bottom-centre."""
    s = mat_def["marker_size_mm"]
    m = mat_def["margin_mm"]

    c.setFillColor(theme_c["text"])
    c.setFont("Helvetica", 6.5)

    header_y = 10  # mm from bottom (above cal bar)
    lines = []
    for mid in MARKER_IDS:
        tl = positions[mid]["top_left"]
        lines.append(f"  ID {mid}:  top-left corner  ({tl[0]:.0f}, {tl[1]:.0f}) mm")

    for i, line in enumerate(lines):
        ly = pdf_y(page_h_mm - header_y + i * 4.2, 0, page_h_mm)
        c.drawString(pdf_x(10), ly, line)


# ---------------------------------------------------------------------------
# PDF generation
# ---------------------------------------------------------------------------

def generate_mat(output_dir, mat_name, mat_def, colour_name, colour_def):
    """Generate one mat PDF and return the output path."""
    pp  = mat_def["page_points"]
    W   = mat_def["width_mm"]
    H   = mat_def["height_mm"]
    S   = mat_def["marker_size_mm"]
    M   = mat_def["margin_mm"]
    PX  = mat_def["marker_px"]

    positions    = compute_marker_positions(W, H, S, M)
    h_sp, v_sp   = marker_spacing(positions)

    # Build the ArUco dictionary once
    dictionary = cv2.aruco.getPredefinedDictionary(DICT_ID)

    fname = f"CatchCheck_Mat_{mat_name}_{colour_name.replace(' ', '').title()}.pdf"
    if colour_name == "dark_navy":
        fname = f"CatchCheck_Mat_{mat_name}_DarkNavy.pdf"
    elif colour_name == "light_grey":
        fname = f"CatchCheck_Mat_{mat_name}_LightGrey.pdf"
    out_path = output_dir / fname

    c = canvas.Canvas(str(out_path), pagesize=pp)
    c.setTitle(f"CatchCheck {mat_name} Reference Mat — {colour_name.replace('_', ' ').title()}")
    c.setAuthor("CatchCheck Reference Mat Generator")
    c.setSubject(f"ArUco DICT_4X4_50 markers 0-3; marker {S}mm; "
                 f"quiet-zone {QUIET_ZONE_MM}mm; "
                 f"H-spacing {h_sp:.0f}mm; V-spacing {v_sp:.0f}mm")

    # Fill background
    c.setFillColor(colour_def["bg"])
    c.rect(0, 0, pp[0], pp[1], fill=1, stroke=0)

    # Draw white quiet zones first (behind markers)
    for mid in MARKER_IDS:
        tl = positions[mid]["top_left"]
        draw_quiet_zone(c, tl[0], tl[1], S, QUIET_ZONE_MM, H)

    # Place markers
    for mid in MARKER_IDS:
        buf = generate_marker_png(dictionary, mid, PX)
        img = ImageReader(buf)
        tl  = positions[mid]["top_left"]
        c.drawImage(img,
                    pdf_x(tl[0]),
                    pdf_y(tl[1], S, H),
                    width=pdf_w(S),
                    height=pdf_w(S))

        # Label (outside quiet zone)
        draw_marker_label(c, mid, positions[mid]["centre"][0],
                          positions[mid]["centre"][1], S,
                          colour_def["text"], H, QUIET_ZONE_MM)

    # Calibration bar
    draw_calibration_bar(c, W, H, 100, colour_def["calib_line"], colour_def["text"])

    # Info panel (clear of quiet zones)
    draw_info_panel(c, mat_def, positions, colour_def, W, H, 100, QUIET_ZONE_MM)

    # Small corner-coordinate table (optional — keep it clean)
    # draw_corner_coord_table(c, positions, mat_def, colour_def, H)

    c.save()
    buf.close() if 'buf' in dir() else None  # noqa (handled by GC)

    return out_path


# ---------------------------------------------------------------------------
# README generator
# ---------------------------------------------------------------------------

README_TEXT = """\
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
"""


def write_readme(output_dir):
    path = output_dir / "README.md"
    path.write_text(README_TEXT, encoding="utf-8")
    return path


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(
        description="Generate CatchCheck reference mat PDFs")
    parser.add_argument("--list", action="store_true",
                        help="Print marker coordinates and exit")
    parser.add_argument("--output", "-o", type=Path,
                        default=None,
                        help="Output directory (default: tools/mats/)")
    args = parser.parse_args()

    # Resolve output dir relative to repo root
    repo_root = Path(__file__).resolve().parent.parent
    output_dir = args.output or (repo_root / "tools" / "mats")
    output_dir.mkdir(parents=True, exist_ok=True)

    if args.list:
        for mat_name, md in MAT_DEFS.items():
            pos = compute_marker_positions(
                md["width_mm"], md["height_mm"],
                md["marker_size_mm"], md["margin_mm"])
            h_sp, v_sp = marker_spacing(pos)
            print(f"\n{'='*60}")
            print(f"  {mat_name} mat  ({md['width_mm']} × {md['height_mm']} mm, "
                  f"marker {md['marker_size_mm']}×{md['marker_size_mm']} mm, "
                  f"quiet zone {QUIET_ZONE_MM} mm)")
            print(f"{'='*60}")
            print(f"  {'ID':<6} {'Top-left (x,y) mm':<22} {'Centre (x,y) mm'}")
            print(f"  {'-'*6} {'-'*22} {'-'*20}")
            for mid in MARKER_IDS:
                tl = pos[mid]["top_left"]
                ct = pos[mid]["centre"]
                print(f"  {mid:<6} ({tl[0]:6.1f}, {tl[1]:6.1f})        "
                      f"({ct[0]:6.1f}, {ct[1]:6.1f})")
            print(f"  H-centre spacing: {h_sp:.1f} mm")
            print(f"  V-centre spacing: {v_sp:.1f} mm")
        return

    # Generate all PDFs
    print("CatchCheck Reference Mat Generator")
    print("==================================\n")

    generated = []
    for mat_name, md in MAT_DEFS.items():
        for colour_name, cd in COLOURS.items():
            try:
                path = generate_mat(output_dir, mat_name, md, colour_name, cd)
                generated.append(path)
                pos = compute_marker_positions(
                    md["width_mm"], md["height_mm"],
                    md["marker_size_mm"], md["margin_mm"])
                h_sp, v_sp = marker_spacing(pos)
                print(f"  OK  {path.name}")
                print(f"      {md['label']}  |  marker {md['marker_size_mm']}x{md['marker_size_mm']} mm"
                      f"  |  quiet zone {QUIET_ZONE_MM} mm"
                      f"  |  H-spacing {h_sp:.0f} mm  |  V-spacing {v_sp:.0f} mm")
                print(f"      corners (mm) — "
                      + ",  ".join(
                          f"ID{mid}:({pos[mid]['top_left'][0]:.0f},{pos[mid]['top_left'][1]:.0f})"
                          for mid in MARKER_IDS))
            except Exception as exc:
                print(f"  FAIL  {mat_name}/{colour_name}  —  {exc}")

    # Write README
    readme_path = write_readme(output_dir)
    generated.append(readme_path)
    print(f"\n  README  ->  {readme_path}")

    # Summary
    print(f"\n{len(generated)-1} PDFs + README written to {output_dir}")
    print("Done.")


if __name__ == "__main__":
    main()
