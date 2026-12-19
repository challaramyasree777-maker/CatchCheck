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
