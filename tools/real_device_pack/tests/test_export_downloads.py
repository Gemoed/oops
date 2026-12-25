"""Unit tests for Downloads export and chronological video stitching."""

from __future__ import annotations

import json
from pathlib import Path
import tempfile
import unittest

import cv2
import numpy as np

from tools.real_device_pack.cli import main as cli_main
from tools.real_device_pack.export_downloads import export_bundle_to_downloads


def _write_synthetic_mp4(path: Path, color_bgr: tuple[int, int, int], frames: int = 4) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    writer = cv2.VideoWriter(str(path), cv2.VideoWriter_fourcc(*"mp4v"), 10.0, (64, 64))
    assert writer.isOpened()
    try:
        frame = np.full((64, 64, 3), color_bgr, dtype=np.uint8)
        for _ in range(frames):
            writer.write(frame)
    finally:
        writer.release()


def _write_synthetic_png(path: Path, color_bgr: tuple[int, int, int]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img = np.full((32, 32, 3), color_bgr, dtype=np.uint8)
    ok, buf = cv2.imencode(".png", img)
    assert ok
    path.write_bytes(buf.tobytes())


class ExportDownloadsTests(unittest.TestCase):
    def _build_bundle(self, root: Path, run_id: str = "20261225-210000_test") -> Path:
        bundle = root / run_id
        bundle.mkdir(parents=True, exist_ok=True)
        (bundle / "manifest.json").write_text(json.dumps({"run_id": run_id}), encoding="utf-8")
        (bundle / "REPORT.md").write_text("# Report\n", encoding="utf-8")
        (bundle / "report.json").write_text(json.dumps({"run": {"run_id": run_id}}), encoding="utf-8")
        (bundle / "coverage-matrix.csv").write_text("item_id,outcome\nITEM-1,passed\n", encoding="utf-8")

        p1 = bundle / "evidence" / "ITEM-2" / "s01_pre.png"
        p2 = bundle / "evidence" / "ITEM-1" / "s01_pre.png"
        v1 = bundle / "evidence" / "ITEM-2" / "clip.mp4"
        v2 = bundle / "evidence" / "ITEM-1" / "clip.mp4"
        _write_synthetic_png(p1, (255, 0, 0))
        _write_synthetic_png(p2, (0, 255, 0))
        _write_synthetic_mp4(v1, (255, 0, 0), frames=3)
        _write_synthetic_mp4(v2, (0, 255, 0), frames=5)

        index_data = {
            "run_id": run_id,
            "artifacts": [
                {"item_id": "ITEM-2", "path": "evidence/ITEM-2/s01_pre.png"},
                {"item_id": "ITEM-2", "path": "evidence/ITEM-2/clip.mp4"},
                {"item_id": "ITEM-1", "path": "evidence/ITEM-1/s01_pre.png"},
                {"item_id": "ITEM-1", "path": "evidence/ITEM-1/clip.mp4"},
            ],
        }
        (bundle / "evidence" / "index.json").write_text(json.dumps(index_data), encoding="utf-8")
        return bundle

    def test_exports_media_stitches_full_sweep_and_avoids_overwrite(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            bundle = self._build_bundle(tmp_path / "bundles")
            downloads = tmp_path / "Downloads"

            res1 = export_bundle_to_downloads(bundle, downloads_dir=downloads)
            exp1 = Path(res1["export_dir"])
            self.assertEqual(exp1.name, "oops-e2e-sweep-20261225-210000_test")
            self.assertEqual(res1["screenshots_count"], 2)
            self.assertEqual(res1["videos_count"], 2)
            self.assertEqual(res1["full_sweep_frames"], 8)
            self.assertTrue((exp1 / "REPORT.md").is_file())
            self.assertTrue((exp1 / "report.json").is_file())
            self.assertTrue((exp1 / "coverage-matrix.csv").is_file())
            self.assertTrue((exp1 / "screenshots" / "ITEM-2__s01_pre.png").is_file())
            self.assertTrue((exp1 / "screenshots" / "ITEM-1__s01_pre.png").is_file())
            self.assertTrue((exp1 / "videos" / "ITEM-2__clip.mp4").is_file())
            self.assertTrue((exp1 / "videos" / "ITEM-1__clip.mp4").is_file())
            full = exp1 / "full_sweep.mp4"
            self.assertTrue(full.is_file())
            self.assertGreater(full.stat().st_size, 0)

            # Verify chronological order: first frame blue (ITEM-2), later frame green (ITEM-1).
            cap = cv2.VideoCapture(str(full))
            ok0, f0 = cap.read()
            self.assertTrue(ok0)
            self.assertGreater(int(f0[0, 0, 0]), 200)
            for _ in range(4):
                ok_n, fn = cap.read()
            cap.release()
            self.assertTrue(ok_n)
            self.assertGreater(int(fn[0, 0, 1]), 200)

            # Second export creates -2 suffix instead of overwriting.
            res2 = export_bundle_to_downloads(bundle, downloads_dir=downloads)
            self.assertEqual(Path(res2["export_dir"]).name, "oops-e2e-sweep-20261225-210000_test-2")

    def test_cli_export_downloads_command(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            bundle = self._build_bundle(tmp_path / "bundles", run_id="20261225-210500_cli")
            downloads = tmp_path / "Downloads"
            rc = cli_main([
                "export-downloads",
                "--bundle", str(bundle),
                "--downloads-dir", str(downloads),
            ])
            self.assertEqual(rc, 0)
            exp = downloads / "oops-e2e-sweep-20261225-210500_cli"
            self.assertTrue((exp / "full_sweep.mp4").is_file())


if __name__ == "__main__":  # pragma: no cover
    unittest.main()
