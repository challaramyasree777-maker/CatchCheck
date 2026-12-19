#!/usr/bin/env python3
"""
CatchCheck Synthetic Test Image Generator
==========================================

Generates synthetic calibration test images containing ArUco markers
and fish silhouettes with exact ground-truth data for testing the
CatchCheck CV pipeline.

**Calibration set** (`--type calibration`): full synthetic scene —
    reference mat with ArUco markers, perspective distortion, rotation,
    mild blur, image noise, and a fish-shaped silhouette of known
    physical length.  Each image ships with a ``_truth.json`` sidecar
    that records exact marker coordinates, homography, fish endpoints,
    and the synthetic transform parameters.

**Detection set** (`--type detection`): low-realism marker-only
    images — four ArUco markers on a plain background, no fish, no
    blur / noise.  Designed to stress-test ArUco detection and
    homography recovery under varied perspective and rotation.

These images are **only for software testing**.  Never present synthetic
results as real-world measurement accuracy.

Usage
-----
    # Activate the project venv first:
    .venv\\Scripts\\activate

    python tools/make_test_images.py                        # generate both sets (default: 10 each)
    python tools/make_test_images.py --type calibration     # calibration set only
    python tools/make_test_images.py --type detection       # detection set only
    python tools/make_test_images.py --type both --count 5  # 5 images per set
    python tools/make_test_images.py --list                 # print summary of existing images

Output
------
    tools/test_images/
    ├── README.md                   # usage documentation
    ├── calibration/
    │   ├── test_000.png            # 1920 × 1080 synthetic calibration image
    │   ├── test_000_truth.json     # ground-truth sidecar
    │   ├── test_001.png
    │   ├── test_001_truth.json
    │   └── ...
    └── detection/
        ├── detect_000.png          # 1920 × 1080 marker-only image
        ├── detect_000_truth.json
        └── ...

Dependencies
------------
    opencv-contrib-python  (cv2 with aruco module)
    numpy

Mat layout
----------
    Same marker geometry as ``tools/make_mat.py``:
    - Four ArUco DICT_4X4_50 markers (IDs 0–3) at the four corners
    - 10 mm white quiet zone around every marker
    - A4 mat (297 × 210 mm) by default; A3 optional
"""

from __future__ import annotations

import argparse
import json
import random
import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Tuple

import cv2
import numpy as np

# ============================================================================
# Constants
# ============================================================================

DICT_ID = cv2.aruco.DICT_4X4_50
MARKER_IDS = [0, 1, 2, 3]
QUIET_ZONE_MM = 10               # white border around every marker (matches make_mat.py)
WORLD_DPI = 10                    # pixels per mm in the overhead "world" canvas
OUTPUT_W, OUTPUT_H = 1920, 1080   # default output image size (pixels)

SCRIPT_VERSION = "1.0.0"

# ============================================================================
# Mat definitions  (matching tools/make_mat.py layout)
# ============================================================================

MAT_DEFS = {
    "A4": {
        "width_mm":         297,
        "height_mm":        210,
        "marker_size_mm":    50,
        "margin_mm":         15,
    },
    "A3": {
        "width_mm":         420,
        "height_mm":        297,
        "marker_size_mm":    60,
        "margin_mm":         20,
    },
}

# Background colours for the mat (same hex values as make_mat.py)
MAT_COLOURS = {
    "light_grey":  (0xE8, 0xE8, 0xE8),   # #E8E8E8
    "dark_navy":   (0x0D, 0x1B, 0x2A),   # #0D1B2A
}

# Fish silhouette colours  (BGR for OpenCV drawing)
FISH_COLOURS = [
    (60, 120, 180),    # steel blue
    (50, 160, 80),     # olive green
    (180, 100, 60),    # bronze
    (140, 80, 160),    # plum
]

ENDPOINT_COLOUR = (0, 0, 255)      # red dots for measurement endpoints (BGR)
ENDPOINT_RADIUS_PX = 6


# ============================================================================
# Geometry helpers
# ============================================================================

def compute_marker_positions(
    width_mm: float, height_mm: float,
    marker_mm: float, margin_mm: float,
) -> Dict[int, Dict[str, Tuple[float, float]]]:
    """Return {marker_id: {top_left: (x,y), centre: (x,y)}} in mm.

    Layout (viewed from above, origin = top-left corner):
      ┌─────────────────────────────────────────┐
      │  ID 0 ───────────────────────── ID 1    │
      │   │                                 │    │
      │   │       measurement area          │    │
      │   │                                 │    │
      │  ID 3 ───────────────────────── ID 2    │
      └─────────────────────────────────────────┘
    """
    W, H = width_mm, height_mm
    S, M = marker_mm, margin_mm

    return {
        0: {"top_left": (M, M),               "centre": (M + S / 2, M + S / 2)},
        1: {"top_left": (W - M - S, M),       "centre": (W - M - S / 2, M + S / 2)},
        2: {"top_left": (W - M - S, H - M - S), "centre": (W - M - S / 2, H - M - S / 2)},
        3: {"top_left": (M, H - M - S),       "centre": (M + S / 2, H - M - S / 2)},
    }


def marker_corners_world(tl_x_mm: float, tl_y_mm: float, size_mm: float) -> np.ndarray:
    """Return the four corner points of a marker in world mm coords.

    Returns 4×2 float32 array: [top-left, top-right, bottom-right, bottom-left].
    """
    return np.array([
        [tl_x_mm,            tl_y_mm],
        [tl_x_mm + size_mm,  tl_y_mm],
        [tl_x_mm + size_mm,  tl_y_mm + size_mm],
        [tl_x_mm,            tl_y_mm + size_mm],
    ], dtype=np.float32)


# ============================================================================
# ArUco marker image
# ============================================================================

def generate_marker_image(marker_id: int, side_px: int = 500) -> np.ndarray:
    """Return a BGR image (side_px × side_px) of the ArUco marker.

    Black cells on white background with 1 border bit (standard).
    """
    grey = cv2.aruco.generateImageMarker(
        cv2.aruco.getPredefinedDictionary(DICT_ID),
        marker_id, side_px, borderBits=1,
    )
    return cv2.cvtColor(grey, cv2.COLOR_GRAY2BGR)


# ============================================================================
# Fish silhouette
# ============================================================================

def make_fish_contour_px(
    length_px: float,
    height_px: float,
) -> np.ndarray:
    """Return an N×2 int32 array of polygon vertices defining a fish silhouette.

    The fish points to the **right** (+x) in local coordinates.
    The nose (measurement endpoint A) is at (0, 0).
    The fork centre (measurement endpoint B) is at (0.85 * length_px, 0).

    Parameters
    ----------
    length_px : float
        Total length from nose tip to the tip of the longest tail lobe.
    height_px : float
        Approximate maximum body height (dorsal to ventral).

    Returns
    -------
    contour : np.ndarray  shape (N, 2), dtype int32
        Closed polygon approximating the fish outline.
    """
    L = length_px
    H = height_px

    # Body — an ellipse approximated by a polygon
    body_cx = 0.35 * L          # centre x
    body_rx = 0.30 * L          # semi-axis x
    body_ry = 0.10 * H          # semi-axis y  (body is vertically thin)
    n_body = 60                  # number of sample points
    t = np.linspace(-np.pi, np.pi, n_body, endpoint=True)
    body_x = body_cx + body_rx * np.cos(t)
    body_y = body_ry * np.sin(t)

    # Nose — a sharp point that extends past the ellipse
    nose_x = np.array([0.0])
    nose_y = np.array([0.0])

    # Tail upper lobe — triangle
    tail_upper = np.array([
        [0.65 * L,  0.02 * H],
        [L,         0.10 * H],
        [0.85 * L,  0.00],
    ])

    # Tail lower lobe — triangle
    tail_lower = np.array([
        [0.65 * L, -0.02 * H],
        [L,        -0.10 * H],
        [0.85 * L,  0.00],
    ])

    # Dorsal fin — small triangle on top
    dorsal = np.array([
        [0.30 * L,  0.08 * H],
        [0.48 * L,  0.14 * H],
        [0.42 * L,  0.08 * H],
    ])

    # Ventral / anal fin
    ventral = np.array([
        [0.55 * L, -0.06 * H],
        [0.62 * L, -0.11 * H],
        [0.68 * L, -0.06 * H],
    ])

    # Combine all parts into one shape by drawing on a binary mask
    # and extracting the outer contour.
    pad = int(L * 0.15)
    mask_w = int(np.ceil(L)) + 2 * pad
    mask_h = int(np.ceil(H * 1.4)) + 2 * pad
    mask = np.zeros((mask_h, mask_w), dtype=np.uint8)

    def draw_part(coords: np.ndarray, offset_x: int = pad, offset_y: int = mask_h // 2):
        pts = coords.copy()
        pts[:, 0] += offset_x
        pts[:, 1] += offset_y
        pts_i = pts.astype(np.int32).reshape(-1, 1, 2)
        cv2.fillPoly(mask, [pts_i], 255)

    # Draw body as filled ellipse
    cv2.ellipse(
        mask,
        (int(body_cx + pad), mask_h // 2),
        (int(body_rx), int(body_ry)),
        0, 0, 360, 255, -1,
    )

    draw_part(tail_upper)
    draw_part(tail_lower)
    draw_part(dorsal)
    draw_part(ventral)

    # Find the outer contour
    contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    if not contours:
        raise RuntimeError("Fish contour generation failed — no contour found")
    contour = contours[0].squeeze(1)  # N×2

    # Shift back to local coordinates (nose at origin)
    contour = contour.astype(np.float64)
    contour[:, 0] -= pad
    contour[:, 1] -= mask_h // 2

    return contour.astype(np.int32)


def transform_contour(
    contour_px: np.ndarray,
    nose_world_px: Tuple[float, float],
    direction_rad: float,
) -> np.ndarray:
    """Rotate + translate a local-space contour to world pixel coordinates.

    The contour is in local coords (fish points +x, nose at origin).
    Returns N×2 int32 array in world pixel coordinates.
    """
    c = contour_px.astype(np.float64)
    cos_a = np.cos(direction_rad)
    sin_a = np.sin(direction_rad)
    r = np.array([[cos_a, -sin_a], [sin_a, cos_a]])
    c_rotated = c @ r.T
    c_rotated[:, 0] += nose_world_px[0]
    c_rotated[:, 1] += nose_world_px[1]
    return c_rotated.astype(np.int32)


# ============================================================================
# World canvas rendering
# ============================================================================

def render_world_canvas(
    mat_def: Dict,
    colour_name: str,
    dictionary,
) -> Tuple[np.ndarray, Dict[int, Dict]]:
    """Render the mat + markers as a top-down 'world' image.

    Returns
    -------
    canvas : np.ndarray  (H_w, W_w, 3) uint8 BGR image
    marker_info : dict  {id: {top_left_mm, corners_world_mm, corners_world_px}}
    """
    W_mm = mat_def["width_mm"]
    H_mm = mat_def["height_mm"]
    S_mm = mat_def["marker_size_mm"]
    M_mm = mat_def["margin_mm"]

    W_px = int(W_mm * WORLD_DPI)
    H_px = int(H_mm * WORLD_DPI)
    S_px = int(S_mm * WORLD_DPI)
    QZ_px = int(QUIET_ZONE_MM * WORLD_DPI)

    bg = MAT_COLOURS[colour_name]
    canvas = np.zeros((H_px, W_px, 3), dtype=np.uint8)
    canvas[:] = bg[::-1]  # RGB → BGR (but these are gray tones so order doesn't matter)

    positions = compute_marker_positions(W_mm, H_mm, S_mm, M_mm)

    marker_info = {}
    markers_img = {}

    # Generate marker images
    for mid in MARKER_IDS:
        markers_img[mid] = generate_marker_image(mid, S_px)

    # Draw quiet zones (white rectangles behind markers)
    for mid in MARKER_IDS:
        tl = positions[mid]["top_left"]
        x0 = int((tl[0] - QUIET_ZONE_MM) * WORLD_DPI)
        y0 = int((tl[1] - QUIET_ZONE_MM) * WORLD_DPI)
        x1 = x0 + S_px + 2 * QZ_px
        y1 = y0 + S_px + 2 * QZ_px
        cv2.rectangle(canvas, (x0, y0), (x1, y1), (255, 255, 255), -1)

    # Draw markers
    for mid in MARKER_IDS:
        tl = positions[mid]["top_left"]
        x0 = int(tl[0] * WORLD_DPI)
        y0 = int(tl[1] * WORLD_DPI)
        x1 = x0 + S_px
        y1 = y0 + S_px
        canvas[y0:y1, x0:x1] = markers_img[mid]

        # Record world coordinates
        corners_world_mm = marker_corners_world(tl[0], tl[1], S_mm)
        corners_world_px = corners_world_mm * WORLD_DPI
        marker_info[mid] = {
            "top_left_mm": tl,
            "corners_world_mm": corners_world_mm,
            "corners_world_px": corners_world_px,
        }

    return canvas, positions, marker_info


# ============================================================================
# Perspective transform
# ============================================================================

def random_dst_corners(
    src_corners_px: np.ndarray,
    img_w: int,
    img_h: int,
    perspective_strength: float,
    rotation_deg: float,
    scale: float,
    rng: np.random.RandomState,
) -> np.ndarray:
    """Generate random destination corners for a perspective warp.

    Parameters
    ----------
    src_corners_px : np.ndarray  shape (4, 2), float32
        The four corners of the world mat in world pixels.
    img_w, img_h : int
        Output image dimensions.
    perspective_strength : float
        0–1; maximum corner displacement as fraction of the smaller image dimension.
    rotation_deg : float
        In-plane rotation in degrees.
    scale : float
        Scale factor of the mat relative to the image (0.3–1.0).
    rng : np.random.RandomState
        Seeded RNG for reproducibility.

    Returns
    -------
    dst_corners : np.ndarray  shape (4, 2), float32
    """
    src_center = np.mean(src_corners_px, axis=0)
    img_center = np.array([img_w / 2.0, img_h / 2.0])

    # Translate to origin, scale, rotate, translate to image centre
    rotation_rad = np.radians(rotation_deg)
    cos_r, sin_r = np.cos(rotation_rad), np.sin(rotation_rad)
    R = np.array([[cos_r, -sin_r], [sin_r, cos_r]])

    offset = src_corners_px - src_center
    offset_scaled = offset * scale
    rotated = offset_scaled @ R.T

    base_corners = rotated + img_center

    # Add random perspective perturbation per corner
    # Each corner can move independently up to `perspective_strength * min(img_w, img_h)`
    max_disp = perspective_strength * min(img_w, img_h)
    perturbation = rng.uniform(-1, 1, (4, 2)) * max_disp
    dst_corners = base_corners + perturbation

    # Ensure corners stay within [0, w] × [0, h] (with some margin)
    dst_corners[:, 0] = np.clip(dst_corners[:, 0], -0.2 * img_w, 1.2 * img_w)
    dst_corners[:, 1] = np.clip(dst_corners[:, 1], -0.2 * img_h, 1.2 * img_h)

    return dst_corners.astype(np.float32)


# ============================================================================
# Generate one test case
# ============================================================================

def generate_calibration_case(
    index: int,
    mat_name: str,
    mat_def: Dict,
    colour_name: str,
    dictionary,
    rng: np.random.RandomState,
    out_w: int = OUTPUT_W,
    out_h: int = OUTPUT_H,
) -> Tuple[np.ndarray, Dict]:
    """Generate one synthetic calibration test image + truth data.

    Returns
    -------
    image : np.ndarray  (out_h, out_w, 3) uint8 BGR
    truth : dict ready for JSON serialization
    """
    S_mm = mat_def["marker_size_mm"]

    # ── 1.  Render the world canvas ──────────────────────────────────────
    world_canvas, positions, marker_info = render_world_canvas(
        mat_def, colour_name, dictionary,
    )
    world_h, world_w = world_canvas.shape[:2]

    # World-image corners (for perspective)
    src_corners = np.array([
        [0, 0],
        [world_w, 0],
        [world_w, world_h],
        [0, world_h],
    ], dtype=np.float32)

    # ── 2.  Random fish parameters ───────────────────────────────────────
    fish_length_mm = rng.uniform(80, 180)
    fish_nose_world_mm = (
        rng.uniform(mat_def["margin_mm"] + S_mm + QUIET_ZONE_MM + 10,
                    mat_def["width_mm"] - mat_def["margin_mm"] - S_mm - QUIET_ZONE_MM - 10),
        rng.uniform(mat_def["margin_mm"] + S_mm + QUIET_ZONE_MM + 10,
                    mat_def["height_mm"] - mat_def["margin_mm"] - S_mm - QUIET_ZONE_MM - 10),
    )
    fish_direction_rad = rng.uniform(0, 2 * np.pi)
    fish_colour_bgr = FISH_COLOURS[rng.randint(0, len(FISH_COLOURS))]

    # Fork-centre endpoint
    fork_fraction = 0.85
    fork_length_mm = fish_length_mm * fork_fraction
    fish_fork_world_mm = (
        fish_nose_world_mm[0] + fork_length_mm * np.cos(fish_direction_rad),
        fish_nose_world_mm[1] + fork_length_mm * np.sin(fish_direction_rad),
    )

    # Convert to world pixels
    fish_nose_world_px = (fish_nose_world_mm[0] * WORLD_DPI,
                          fish_nose_world_mm[1] * WORLD_DPI)
    fish_fork_world_px = (fish_fork_world_mm[0] * WORLD_DPI,
                          fish_fork_world_mm[1] * WORLD_DPI)

    # Draw fish on world canvas
    fish_length_px = fish_length_mm * WORLD_DPI
    fish_height_px = fish_length_mm * 0.4 * WORLD_DPI  # body ~40% of length
    fish_contour_local = make_fish_contour_px(fish_length_px, fish_height_px)
    fish_contour_world = transform_contour(
        fish_contour_local, fish_nose_world_px, fish_direction_rad,
    )
    cv2.fillPoly(world_canvas, [fish_contour_world], fish_colour_bgr)

    # Draw endpoint markers (red dots)
    cv2.circle(world_canvas,
               (int(fish_nose_world_px[0]), int(fish_nose_world_px[1])),
               ENDPOINT_RADIUS_PX, ENDPOINT_COLOUR, -1)
    cv2.circle(world_canvas,
               (int(fish_fork_world_px[0]), int(fish_fork_world_px[1])),
               ENDPOINT_RADIUS_PX, ENDPOINT_COLOUR, -1)

    # ── 3.  Random perspective parameters ────────────────────────────────
    perspective_strength = round(rng.uniform(0.10, 0.45), 3)
    rotation_deg = round(rng.uniform(-35, 35), 1)
    scale = round(rng.uniform(0.45, 0.85), 3)
    blur_sigma = round(rng.uniform(0.3, 2.0), 2)
    noise_std = round(rng.uniform(2.0, 12.0), 1)

    # ── 4.  Compute perspective warp ─────────────────────────────────────
    dst_corners = random_dst_corners(
        src_corners, out_w, out_h,
        perspective_strength, rotation_deg, scale, rng,
    )
    H, _ = cv2.findHomography(src_corners, dst_corners)

    # Warp the world canvas
    warped = cv2.warpPerspective(world_canvas, H, (out_w, out_h),
                                 borderMode=cv2.BORDER_CONSTANT,
                                 borderValue=(64, 64, 64))

    # ── 5.  Apply blur and noise ─────────────────────────────────────────
    if blur_sigma > 0.01:
        ksize = max(3, int(np.ceil(blur_sigma * 4)) | 1)  # odd kernel
        warped = cv2.GaussianBlur(warped, (ksize, ksize), blur_sigma)

    if noise_std > 0.1:
        noise = rng.randn(*warped.shape).astype(np.float32) * noise_std
        noisy = warped.astype(np.float32) + noise
        warped = np.clip(noisy, 0, 255).astype(np.uint8)

    # ── 6.  Transform ground-truth points through H ──────────────────────
    def transform_points(pts_world_px: np.ndarray) -> np.ndarray:
        """Apply homography H to world-pixel points → image-pixel points."""
        pts_h = np.column_stack([pts_world_px, np.ones(len(pts_world_px))])
        warped_h = pts_h @ H.T
        warped_h[:, :2] /= warped_h[:, 2:3]
        return warped_h[:, :2]

    markers_truth = []
    for mid in MARKER_IDS:
        corners_wp = marker_info[mid]["corners_world_px"]
        corners_ip = transform_points(corners_wp)

        # Check visibility: at least one corner must be inside the output frame
        visible = np.any(
            (corners_ip[:, 0] >= 0) & (corners_ip[:, 0] < out_w) &
            (corners_ip[:, 1] >= 0) & (corners_ip[:, 1] < out_h)
        )

        markers_truth.append({
            "id": int(mid),
            "world_tl_mm": [float(marker_info[mid]["corners_world_mm"][0, 0]),
                            float(marker_info[mid]["corners_world_mm"][0, 1])],
            "world_corners_px": corners_wp.tolist(),
            "image_corners_px": corners_ip.tolist(),
            "visible": bool(visible),
        })

    fish_endpoints_world_px = np.array([fish_nose_world_px, fish_fork_world_px])
    fish_endpoints_ip = transform_points(fish_endpoints_world_px)

    fish_length_world_px = float(np.linalg.norm(
        np.array(fish_fork_world_px) - np.array(fish_nose_world_px)))
    fish_length_world_mm = fish_length_world_px / WORLD_DPI

    # ── 7.  Assemble truth ───────────────────────────────────────────────
    truth = {
        "generator_version": SCRIPT_VERSION,
        "generated_utc": datetime.now(timezone.utc).isoformat(),
        "image_file": f"test_{index:03d}.png",
        "image_size_px": [out_w, out_h],
        "mat": mat_name,
        "mat_size_mm": [mat_def["width_mm"], mat_def["height_mm"]],
        "marker_size_mm": S_mm,
        "quiet_zone_mm": QUIET_ZONE_MM,
        "aruco_dict": "DICT_4X4_50",
        "world_dpi": WORLD_DPI,
        "world_to_image_homography": H.tolist(),
        "markers": markers_truth,
        "fish": {
            "length_mm": round(fish_length_world_mm, 2),
            "endpoint_a_world_mm": [round(fish_nose_world_mm[0], 2),
                                     round(fish_nose_world_mm[1], 2)],
            "endpoint_b_world_mm": [round(fish_fork_world_mm[0], 2),
                                     round(fish_fork_world_mm[1], 2)],
            "endpoint_a_image_px": fish_endpoints_ip[0].tolist(),
            "endpoint_b_image_px": fish_endpoints_ip[1].tolist(),
            "endpoint_a_label": "nose_tip",
            "endpoint_b_label": "tail_fork_centre",
        },
        "transform_params": {
            "perspective_strength": perspective_strength,
            "rotation_deg": rotation_deg,
            "scale": scale,
            "blur_sigma": blur_sigma,
            "noise_std": noise_std,
        },
    }

    return warped, truth


# ============================================================================
# Detection-only test case
# ============================================================================

def generate_detection_case(
    index: int,
    mat_name: str,
    mat_def: Dict,
    dictionary,
    rng: np.random.RandomState,
    out_w: int = OUTPUT_W,
    out_h: int = OUTPUT_H,
) -> Tuple[np.ndarray, Dict]:
    """Generate a marker-only (no fish) test image for detection testing.

    Returns
    -------
    image : np.ndarray  (out_h, out_w, 3) uint8 BGR
    truth : dict
    """
    S_mm = mat_def["marker_size_mm"]
    M_mm = mat_def["margin_mm"]

    W_px = int(mat_def["width_mm"] * WORLD_DPI)
    H_px = int(mat_def["height_mm"] * WORLD_DPI)
    S_px = int(S_mm * WORLD_DPI)
    QZ_px = int(QUIET_ZONE_MM * WORLD_DPI)

    # Plain light background
    bg_grey = rng.randint(200, 240)
    canvas = np.full((H_px, W_px, 3), bg_grey, dtype=np.uint8)

    positions = compute_marker_positions(
        mat_def["width_mm"], mat_def["height_mm"], S_mm, M_mm,
    )

    marker_info = {}
    for mid in MARKER_IDS:
        tl = positions[mid]["top_left"]
        x0 = int((tl[0] - QUIET_ZONE_MM) * WORLD_DPI)
        y0 = int((tl[1] - QUIET_ZONE_MM) * WORLD_DPI)
        x1 = x0 + S_px + 2 * QZ_px
        y1 = y0 + S_px + 2 * QZ_px
        cv2.rectangle(canvas, (x0, y0), (x1, y1), (255, 255, 255), -1)

        marker_img = generate_marker_image(mid, S_px)
        x0m = int(tl[0] * WORLD_DPI)
        y0m = int(tl[1] * WORLD_DPI)
        x1m = x0m + S_px
        y1m = y0m + S_px
        canvas[y0m:y1m, x0m:x1m] = marker_img

        corners_world_mm = marker_corners_world(tl[0], tl[1], S_mm)
        corners_world_px = corners_world_mm * WORLD_DPI
        marker_info[mid] = {
            "top_left_mm": tl,
            "corners_world_mm": corners_world_mm,
            "corners_world_px": corners_world_px,
        }

    # Perspective parameters (wider ranges for stress-testing detection)
    src_corners = np.array([
        [0, 0], [W_px, 0], [W_px, H_px], [0, H_px],
    ], dtype=np.float32)

    perspective_strength = round(rng.uniform(0.05, 0.55), 3)
    rotation_deg = round(rng.uniform(-55, 55), 1)
    scale = round(rng.uniform(0.35, 0.95), 3)

    dst_corners = random_dst_corners(
        src_corners, out_w, out_h,
        perspective_strength, rotation_deg, scale, rng,
    )
    H, _ = cv2.findHomography(src_corners, dst_corners)

    warped = cv2.warpPerspective(canvas, H, (out_w, out_h),
                                 borderMode=cv2.BORDER_CONSTANT,
                                 borderValue=(bg_grey, bg_grey, bg_grey))

    # Transform marker corners
    def transform_points(pts_world_px: np.ndarray) -> np.ndarray:
        pts_h = np.column_stack([pts_world_px, np.ones(len(pts_world_px))])
        warped_h = pts_h @ H.T
        warped_h[:, :2] /= warped_h[:, 2:3]
        return warped_h[:, :2]

    markers_truth = []
    for mid in MARKER_IDS:
        corners_wp = marker_info[mid]["corners_world_px"]
        corners_ip = transform_points(corners_wp)
        visible = np.any(
            (corners_ip[:, 0] >= 0) & (corners_ip[:, 0] < out_w) &
            (corners_ip[:, 1] >= 0) & (corners_ip[:, 1] < out_h)
        )
        markers_truth.append({
            "id": int(mid),
            "world_tl_mm": [float(marker_info[mid]["corners_world_mm"][0, 0]),
                            float(marker_info[mid]["corners_world_mm"][0, 1])],
            "world_corners_px": corners_wp.tolist(),
            "image_corners_px": corners_ip.tolist(),
            "visible": bool(visible),
        })

    truth = {
        "generator_version": SCRIPT_VERSION,
        "generated_utc": datetime.now(timezone.utc).isoformat(),
        "image_file": f"detect_{index:03d}.png",
        "image_size_px": [out_w, out_h],
        "mat": mat_name,
        "mat_size_mm": [mat_def["width_mm"], mat_def["height_mm"]],
        "marker_size_mm": S_mm,
        "quiet_zone_mm": QUIET_ZONE_MM,
        "aruco_dict": "DICT_4X4_50",
        "world_dpi": WORLD_DPI,
        "world_to_image_homography": H.tolist(),
        "markers": markers_truth,
        "transform_params": {
            "perspective_strength": perspective_strength,
            "rotation_deg": rotation_deg,
            "scale": scale,
        },
    }

    return warped, truth


# ============================================================================
# Batch generation
# ============================================================================

def generate_set(
    output_dir: Path,
    set_type: str,          # "calibration" or "detection"
    count: int,
    mat_name: str,
    seed: int,
) -> List[Path]:
    """Generate a batch of test images and return list of created files."""
    mat_def = MAT_DEFS[mat_name]
    set_dir = output_dir / set_type
    set_dir.mkdir(parents=True, exist_ok=True)

    dictionary = cv2.aruco.getPredefinedDictionary(DICT_ID)
    rng = np.random.RandomState(seed)

    created = []
    colours = list(MAT_COLOURS.keys())

    for i in range(count):
        colour_name = colours[i % len(colours)]

        if set_type == "calibration":
            image, truth = generate_calibration_case(
                i, mat_name, mat_def, colour_name, dictionary, rng,
            )
            prefix = f"test_{i:03d}"
        else:
            image, truth = generate_detection_case(
                i, mat_name, mat_def, dictionary, rng,
            )
            prefix = f"detect_{i:03d}"

        # Write image
        img_path = set_dir / f"{prefix}.png"
        cv2.imwrite(str(img_path), image)
        created.append(img_path)

        # Write truth sidecar
        truth_path = set_dir / f"{prefix}_truth.json"
        truth_path.write_text(
            json.dumps(truth, indent=2, ensure_ascii=False),
            encoding="utf-8",
        )
        created.append(truth_path)

        marker_vis = sum(1 for m in truth.get("markers", []) if m.get("visible"))
        fish_info = ""
        if set_type == "calibration" and "fish" in truth:
            fish_info = (f"  |  fish {truth['fish']['length_mm']:.0f} mm"
                         f" @ rot={truth['transform_params']['rotation_deg']:.0f} deg")
        print(f"  {prefix}  |  markers visible: {marker_vis}/4"
              f"  |  blur sigma={truth['transform_params'].get('blur_sigma', 0):.2f}"
              f"  |  noise sigma={truth['transform_params'].get('noise_std', 0):.1f}"
              f"{fish_info}")

    return created


# ============================================================================
# README generator
# ============================================================================

CALIBRATION_README = """\
# CatchCheck Synthetic Test Images

> **⚠️  These images are for software testing only.**
> Never present synthetic results as real-world measurement accuracy.

## What these are

Synthetic images that simulate photographs of the CatchCheck reference mat,
generated with known ground truth so the CV pipeline can be tested
deterministically.

Two sets are provided:

### Calibration set (`calibration/`)

Full-scene synthetic images containing:

| Element | Details |
|---|---|
| **Reference mat** | A4 or A3 with printed background colour (light grey / dark navy) |
| **ArUco markers** | 4× DICT_4X4_50 (IDs 0–3) at known physical positions |
| **Quiet zones** | 10 mm white border around every marker |
| **Fish silhouette** | Parametric fish shape of known physical length |
| **Endpoint dots** | Red dots marking the exact measurement endpoints |
| **Perspective** | Simulated camera angle with controlled distortion |
| **Rotation** | Random in-plane rotation (-35° to +35°) |
| **Blur** | Gaussian blur (σ = 0.3–2.0) simulating slight defocus |
| **Noise** | Gaussian pixel noise (σ = 2–12) simulating sensor noise |

Each image is accompanied by a `_truth.json` sidecar containing:

- Exact ArUco marker corner positions in both world (mm) and image (px) coordinates
- The true homography matrix (world → image)
- Fish endpoint positions in both world and image coordinates
- Known physical length of the fish (mm)
- All transform parameters used to generate the image

### Detection-only set (`detection/`)

Simpler marker-only images for stress-testing ArUco detection:

- Four markers on a plain grey background
- No fish, no blur, no sensor noise
- Wider perspective and rotation ranges
- Truth sidecars include marker positions and homography

## How to use in tests

```python
import json
import cv2
import numpy as np

# Load a test case
img = cv2.imread("tools/test_images/calibration/test_000.png")
with open("tools/test_images/calibration/test_000_truth.json") as f:
    truth = json.load(f)

# Ground-truth homography
H_true = np.array(truth["world_to_image_homography"])

# Ground-truth marker image positions
for m in truth["markers"]:
    corners = np.array(m["image_corners_px"])
    # ... use for validation

# Ground-truth fish length
fish_mm = truth["fish"]["length_mm"]
# ... compare against pipeline output
```

## Re-generating

```bash
# Activate the project venv first, then:
python tools/make_test_images.py                        # both sets, 10 each
python tools/make_test_images.py --count 20             # 20 each
python tools/make_test_images.py --type calibration     # calibration only
python tools/make_test_images.py --type detection       # detection only
python tools/make_test_images.py --seed 42              # reproducible run
python tools/make_test_images.py --list                 # list existing images
```

## Parameters

| Flag | Default | Description |
|---|---|---|
| `--type` | `both` | `calibration`, `detection`, or `both` |
| `--count` | `10` | Number of images per set |
| `--seed` | Random | RNG seed for reproducibility |
| `--mat` | `A4` | Mat size: `A4` (297×210 mm) or `A3` (420×297 mm) |
| `--output` | `tools/test_images/` | Output directory |
| `--list` | — | Print summary of existing images and exit |
"""


def write_readme(output_dir: Path) -> Path:
    path = output_dir / "README.md"
    path.write_text(CALIBRATION_README, encoding="utf-8")
    return path


# ============================================================================
# List existing
# ============================================================================

def list_existing(output_dir: Path):
    """Print a summary of existing test images."""
    for set_type in ("calibration", "detection"):
        set_dir = output_dir / set_type
        if not set_dir.is_dir():
            print(f"\n  {set_type}/  --  directory does not exist")
            continue

        pngs = sorted(set_dir.glob("*.png"))
        jsons = sorted(set_dir.glob("*_truth.json"))
        print(f"\n  {set_type}/  --  {len(pngs)} images, {len(jsons)} truth files")

        for png in pngs:
            json_path = png.with_name(f"{png.stem}_truth.json")
            if json_path.exists():
                try:
                    t = json.loads(json_path.read_text(encoding="utf-8"))
                    fish = t.get("fish", {})
                    fish_str = ""
                    if fish:
                        fish_str = f"  fish={fish.get('length_mm', '?')} mm"
                    tx = t.get("transform_params", {})
                    print(f"    {png.name}  "
                          f"rot={tx.get('rotation_deg', '?'):.0f} deg  "
                          f"scale={tx.get('scale', '?'):.2f}  "
                          f"blur={tx.get('blur_sigma', 0):.2f}  "
                          f"noise={tx.get('noise_std', 0):.1f}"
                          f"{fish_str}")
                except Exception:
                    print(f"    {png.name}  (truth unreadable)")
            else:
                print(f"    {png.name}  (no truth file)")


# ============================================================================
# Main
# ============================================================================

def main():
    parser = argparse.ArgumentParser(
        description="Generate synthetic CatchCheck calibration test images",
    )
    parser.add_argument(
        "--type", choices=["calibration", "detection", "both"],
        default="both",
        help="Which test set to generate (default: both)",
    )
    parser.add_argument(
        "--count", "-n", type=int, default=10,
        help="Number of images per set (default: 10)",
    )
    parser.add_argument(
        "--seed", type=int, default=None,
        help="RNG seed for reproducibility (default: random)",
    )
    parser.add_argument(
        "--mat", choices=["A4", "A3"], default="A4",
        help="Mat size (default: A4)",
    )
    parser.add_argument(
        "--output", "-o", type=Path,
        default=None,
        help="Output directory (default: tools/test_images/)",
    )
    parser.add_argument(
        "--list", action="store_true",
        help="List existing test images and exit",
    )
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    output_dir = args.output or (repo_root / "tools" / "test_images")

    if args.list:
        list_existing(output_dir)
        return

    seed = args.seed if args.seed is not None else random.randint(0, 2**31 - 1)
    print(f"CatchCheck Synthetic Test Image Generator  v{SCRIPT_VERSION}")
    print(f"==========================================")
    print(f"  Seed: {seed}")
    print(f"  Mat:  {args.mat}")
    print(f"  Count per set: {args.count}")
    print(f"  Output: {output_dir}\n")

    all_created = []

    if args.type in ("calibration", "both"):
        print("--- Calibration set ---")
        created = generate_set(
            output_dir, "calibration", args.count, args.mat, seed,
        )
        all_created.extend(created)
        print(f"  -> {args.count} images + {args.count} truth files\n")

    if args.type in ("detection", "both"):
        det_seed = seed + 1_000_000
        print("--- Detection-only set ---")
        created = generate_set(
            output_dir, "detection", args.count, args.mat, det_seed,
        )
        all_created.extend(created)
        print(f"  -> {args.count} images + {args.count} truth files\n")

    # Write README
    readme_path = write_readme(output_dir)
    all_created.append(readme_path)
    print(f"  -> {readme_path}")

    # Summary
    png_count = sum(1 for p in all_created if p.suffix == ".png")
    json_count = sum(1 for p in all_created if p.suffix == ".json")
    print(f"\n  Total: {png_count} images + {json_count} truth files + README")
    print("  Done.")


if __name__ == "__main__":
    main()