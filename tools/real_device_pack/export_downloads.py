"""Export sweep screenshots, per-item videos, stitched full_sweep.mp4, and reports to Downloads."""

from __future__ import annotations

import json
import os
from pathlib import Path
import shutil
from typing import Any


SUMMARY_FILES = ("REPORT.md", "report.json", "coverage-matrix.csv")


def _default_downloads_dir() -> Path:
    return Path.home() / "Downloads"


def _unique_export_dir(downloads_dir: Path, run_id: str) -> Path:
    base_name = f"oops-e2e-sweep-{run_id}"
    candidate = downloads_dir / base_name
    suffix = 2
    while candidate.exists():
        candidate = downloads_dir / f"{base_name}-{suffix}"
        suffix += 1
    return candidate


def _atomic_copy(src: Path, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    tmp = dst.with_name(f".{dst.name}.tmp")
    shutil.copy2(src, tmp)
    os.replace(tmp, dst)


def _export_filename(rel_path: Path, item_id: str | None) -> str:
    name = rel_path.name
    prefix = item_id or (rel_path.parts[1] if len(rel_path.parts) >= 3 and rel_path.parts[0] == "evidence" else "")
    if prefix and not name.startswith(f"{prefix}__"):
        return f"{prefix}__{name}"
    return name


def _collect_evidence_media(bundle_root: Path) -> tuple[list[tuple[Path, str | None]], list[tuple[Path, str | None]]]:
    evidence_dir = bundle_root / "evidence"
    index_path = evidence_dir / "index.json"
    ordered_pngs: list[tuple[Path, str | None]] = []
    ordered_mp4s: list[tuple[Path, str | None]] = []
    seen_paths: set[Path] = set()

    if index_path.is_file():
        try:
            data = json.loads(index_path.read_text(encoding="utf-8"))
            artifacts = data.get("artifacts", []) if isinstance(data, dict) else []
            for art in artifacts:
                rel = str(art.get("path") or "").strip()
                if not rel:
                    continue
                src = (bundle_root / rel).resolve()
                if not src.is_file() or src in seen_paths:
                    continue
                item_id = art.get("item_id")
                suffix = src.suffix.lower()
                if suffix == ".png":
                    ordered_pngs.append((src, item_id))
                    seen_paths.add(src)
                elif suffix == ".mp4":
                    ordered_mp4s.append((src, item_id))
                    seen_paths.add(src)
        except Exception:
            pass

    if evidence_dir.is_dir():
        for src in sorted(evidence_dir.rglob("*")):
            if not src.is_file():
                continue
            resolved = src.resolve()
            if resolved in seen_paths:
                continue
            suffix = src.suffix.lower()
            if suffix == ".png":
                ordered_pngs.append((resolved, None))
                seen_paths.add(resolved)
            elif suffix == ".mp4":
                ordered_mp4s.append((resolved, None))
                seen_paths.add(resolved)

    return ordered_pngs, ordered_mp4s


def stitch_videos(video_paths: list[Path], output_path: Path) -> int:
    """Concatenate MP4 clips chronologically into output_path using OpenCV. Returns total frames written."""
    if not video_paths:
        return 0
    import cv2  # noqa: PLC0415

    target_size: tuple[int, int] | None = None
    fps = 24.0
    for vp in video_paths:
        cap = cv2.VideoCapture(str(vp))
        if not cap.isOpened():
            cap.release()
            continue
        w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH) or 0)
        h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT) or 0)
        v_fps = float(cap.get(cv2.CAP_PROP_FPS) or 0.0)
        cap.release()
        if w > 0 and h > 0:
            target_size = (w, h)
            if 1.0 <= v_fps <= 120.0:
                fps = v_fps
            break

    if target_size is None:
        raise RuntimeError("No readable video frames found in per-item MP4 clips")

    output_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = output_path.with_name(f"{output_path.stem}.tmp{output_path.suffix}")
    fourcc = cv2.VideoWriter_fourcc(*"mp4v")
    writer = cv2.VideoWriter(str(tmp_path), fourcc, fps, target_size)
    if not writer.isOpened():
        raise RuntimeError(f"Failed to open VideoWriter for {tmp_path}")

    frames_written = 0
    try:
        for vp in video_paths:
            cap = cv2.VideoCapture(str(vp))
            if not cap.isOpened():
                cap.release()
                continue
            try:
                while True:
                    ok, frame = cap.read()
                    if not ok or frame is None:
                        break
                    if (frame.shape[1], frame.shape[0]) != target_size:
                        frame = cv2.resize(frame, target_size)
                    writer.write(frame)
                    frames_written += 1
            finally:
                cap.release()
    finally:
        writer.release()

    if frames_written == 0 or not tmp_path.is_file() or tmp_path.stat().st_size == 0:
        if tmp_path.exists():
            tmp_path.unlink()
        raise RuntimeError("Stitched video produced zero frames or empty file")

    os.replace(tmp_path, output_path)
    return frames_written


def export_bundle_to_downloads(
    bundle_dir: str | Path,
    downloads_dir: str | Path | None = None,
) -> dict[str, Any]:
    """Export all screenshots, per-item videos, stitched full_sweep.mp4, and summary files."""
    bundle_root = Path(bundle_dir).resolve()
    if not bundle_root.is_dir():
        raise FileNotFoundError(f"Bundle directory does not exist: {bundle_root}")

    run_id = bundle_root.name
    manifest_path = bundle_root / "manifest.json"
    if manifest_path.is_file():
        try:
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            run_id = str(manifest.get("run_id") or run_id)
        except Exception:
            pass

    target_downloads = Path(downloads_dir).resolve() if downloads_dir else _default_downloads_dir()
    target_downloads.mkdir(parents=True, exist_ok=True)
    export_dir = _unique_export_dir(target_downloads, run_id)
    export_dir.mkdir(parents=True, exist_ok=False)

    screenshots_dir = export_dir / "screenshots"
    videos_dir = export_dir / "videos"
    screenshots_dir.mkdir(parents=True, exist_ok=True)
    videos_dir.mkdir(parents=True, exist_ok=True)

    exported_summaries: list[str] = []
    for name in SUMMARY_FILES:
        src = bundle_root / name
        if src.is_file() and src.stat().st_size > 0:
            dst = export_dir / name
            _atomic_copy(src, dst)
            exported_summaries.append(str(dst))

    pngs, mp4s = _collect_evidence_media(bundle_root)
    exported_screenshots: list[Path] = []
    for src, item_id in pngs:
        rel = src.relative_to(bundle_root)
        dst = screenshots_dir / _export_filename(rel, item_id)
        _atomic_copy(src, dst)
        if dst.stat().st_size == 0:
            raise RuntimeError(f"Exported zero-byte screenshot: {dst}")
        exported_screenshots.append(dst)

    exported_videos: list[Path] = []
    for src, item_id in mp4s:
        rel = src.relative_to(bundle_root)
        dst = videos_dir / _export_filename(rel, item_id)
        _atomic_copy(src, dst)
        if dst.stat().st_size == 0:
            raise RuntimeError(f"Exported zero-byte video: {dst}")
        exported_videos.append(dst)

    full_sweep_path: Path | None = None
    stitched_frames = 0
    if exported_videos:
        full_sweep_path = export_dir / "full_sweep.mp4"
        stitched_frames = stitch_videos(exported_videos, full_sweep_path)
        if not full_sweep_path.is_file() or full_sweep_path.stat().st_size == 0:
            raise RuntimeError(f"full_sweep.mp4 missing or empty: {full_sweep_path}")

    return {
        "run_id": run_id,
        "source_bundle_dir": str(bundle_root),
        "export_dir": str(export_dir),
        "screenshots_count": len(exported_screenshots),
        "videos_count": len(exported_videos),
        "full_sweep_video": str(full_sweep_path) if full_sweep_path else None,
        "full_sweep_frames": stitched_frames,
        "summary_files": exported_summaries,
    }
