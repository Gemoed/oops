"""Convert SVG icon files into Android Vector Drawable XML files following Android guidelines."""

from __future__ import annotations

import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

SVG_NS = "{http://www.w3.org/2000/svg}"
ANDROID_HEADER = '<?xml version="1.0" encoding="utf-8"?>'


def _strip_px(value: str | None, default: float = 24.0) -> str:
    if not value:
        return _fmt_num(default)
    cleaned = re.sub(r"[^0-9.+-]", "", value)
    if not cleaned:
        return _fmt_num(default)
    return _fmt_num(float(cleaned))


def _fmt_num(value: float) -> str:
    if value.is_integer():
        return str(int(value))
    return f"{value:.4f}".rstrip("0").rstrip(".")


def _parse_viewport(root: ET.Element) -> tuple[str, str]:
    view_box = root.get("viewBox")
    if view_box:
        parts = [p for p in re.split(r"[\s,]+", view_box.strip()) if p]
        if len(parts) == 4:
            return _strip_px(parts[2]), _strip_px(parts[3])
    return _strip_px(root.get("width")), _strip_px(root.get("height"))


def _normalize_color(raw: str | None, default: str = "#FF000000") -> str:
    if not raw:
        return default
    color = raw.strip()
    if color.lower() == "none":
        return "none"
    if color.startswith("#"):
        hex_part = color[1:]
        if len(hex_part) == 3:
            r, g, b = hex_part
            return f"#FF{r}{r}{g}{g}{b}{b}".upper()
        if len(hex_part) == 6:
            return f"#FF{hex_part}".upper()
        if len(hex_part) == 8:
            return f"#{hex_part}".upper()
    return default


def _escape_xml(value: str) -> str:
    return (
        value.replace("&", "&amp;")
        .replace('"', "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    )


def convert_svg_to_vector_xml(svg_text: str, *, default_tint: str = "#FF000000") -> str:
    root = ET.fromstring(svg_text)
    viewport_w, viewport_h = _parse_viewport(root)
    root_fill = _normalize_color(root.get("fill"), default=default_tint)
    root_fill_rule = (root.get("fill-rule") or "").strip().lower()

    path_blocks: list[str] = []
    for elem in root.iter():
        tag = elem.tag.removeprefix(SVG_NS)
        if tag != "path":
            continue
        path_data = elem.get("d", "").strip()
        if not path_data:
            continue

        attrs: list[str] = [f'android:pathData="{_escape_xml(path_data)}"']

        fill = elem.get("fill")
        resolved_fill = _normalize_color(fill, default=root_fill)
        if resolved_fill != "none":
            # Normalize Material Symbols placeholder fill (#E3E3E3) to standard #FF000000
            if resolved_fill == "#FFE3E3E3":
                resolved_fill = default_tint
            attrs.append(f'android:fillColor="{resolved_fill}"')

        fill_rule = (elem.get("fill-rule") or root_fill_rule).strip().lower()
        if fill_rule == "evenodd":
            attrs.append('android:fillType="evenOdd"')

        fill_opacity = elem.get("fill-opacity")
        if fill_opacity:
            attrs.append(f'android:fillAlpha="{_escape_xml(fill_opacity.strip())}"')

        stroke = elem.get("stroke")
        if stroke and stroke.strip().lower() != "none":
            attrs.append(f'android:strokeColor="{_normalize_color(stroke, default=default_tint)}"')
            stroke_width = elem.get("stroke-width")
            if stroke_width:
                attrs.append(f'android:strokeWidth="{_strip_px(stroke_width, 1.0)}"')
            line_cap = elem.get("stroke-linecap")
            if line_cap in ("butt", "round", "square"):
                attrs.append(f'android:strokeLineCap="{line_cap}"')
            line_join = elem.get("stroke-linejoin")
            if line_join in ("miter", "round", "bevel"):
                attrs.append(f'android:strokeLineJoin="{line_join}"')

        joined_attrs = "\n        ".join(attrs)
        path_blocks.append(f"    <path\n        {joined_attrs} />")

    if not path_blocks:
        raise ValueError("SVG contains no <path> elements with 'd' attribute.")

    paths_xml = "\n".join(path_blocks)
    return (
        f"{ANDROID_HEADER}\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        f'    android:viewportWidth="{viewport_w}"\n'
        f'    android:viewportHeight="{viewport_h}">\n'
        f"{paths_xml}\n"
        "</vector>\n"
    )


def target_drawable_name(svg_path: Path, prefix: str = "ic_") -> str:
    stem = re.sub(r"[^a-zA-Z0-9_]+", "_", svg_path.stem.lower()).strip("_")
    if prefix and not stem.startswith(prefix):
        stem = f"{prefix}{stem}"
    return f"{stem}.xml"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Import SVG icons into Android Vector Drawable XML files."
    )
    parser.add_argument(
        "inputs",
        nargs="+",
        type=Path,
        help="Input SVG file(s) or directory containing SVG files.",
    )
    parser.add_argument(
        "-o",
        "--output-dir",
        type=Path,
        required=True,
        help="Target Android res/drawable directory.",
    )
    parser.add_argument(
        "--prefix",
        default="ic_",
        help="Filename prefix for generated drawables (default: ic_).",
    )
    args = parser.parse_args(argv)

    svg_files: list[Path] = []
    for item in args.inputs:
        if item.is_dir():
            svg_files.extend(sorted(item.glob("*.svg")))
        elif item.is_file():
            svg_files.append(item)
        else:
            print(f"[WARN] Skipping missing path: {item}", file=sys.stderr)

    if not svg_files:
        print("No SVG files found.", file=sys.stderr)
        return 1

    args.output_dir.mkdir(parents=True, exist_ok=True)
    for svg_file in svg_files:
        xml_content = convert_svg_to_vector_xml(svg_file.read_text(encoding="utf-8"))
        out_name = target_drawable_name(svg_file, prefix=args.prefix)
        out_path = args.output_dir / out_name
        out_path.write_text(xml_content, encoding="utf-8")
        print(f"[OK] {svg_file.name} -> {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
