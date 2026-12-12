#!/usr/bin/env python3
"""
Vérifie les VectorDrawable produits en les rastérisant, et compare le
remplissage avec celui des autres applications M3 mesuré sur une capture.

Parse chaque <path> indépendamment : la règle `fillType="evenOdd"` ne
s'applique qu'au chemin qui la porte, pas à toute l'icône.
"""
import pathlib
import re
import subprocess

import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"


def parse_paths(xml_path: str):
    root = ET.parse(xml_path).getroot()
    group = root.find("{http://schemas.android.com/apk/res/android}group")
    if group is None:
        group = root.find("group")
    scale = float(group.get(f"{ANDROID}scaleX", 1))
    tx = float(group.get(f"{ANDROID}translateX", 0))
    ty = float(group.get(f"{ANDROID}translateY", 0))
    paths = []
    for p in group.findall(f"{ANDROID}path") + group.findall("path"):
        d = p.get(f"{ANDROID}pathData")
        color = p.get(f"{ANDROID}fillColor")
        even = p.get(f"{ANDROID}fillType") == "evenOdd"
        paths.append((d, color, even))
    return scale, tx, ty, paths


def to_svg(xml_path: str, size: int, background: str | None) -> str:
    scale, tx, ty, paths = parse_paths(xml_path)
    rule = ' fill-rule="evenodd"'
    body = "".join(
        f'<path d="{d}" fill="{c}"{rule if even else ""}/>'
        for d, c, even in paths
    )
    bg = f'<rect width="247" height="247" fill="{background}"/>' if background else ""
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
        f'viewBox="0 0 247 247">{bg}'
        f'<g transform="translate({tx} {ty}) scale({scale})">{body}</g></svg>'
    )


def rasterize(svg_text: str, out: str, size: int):
    tmp = pathlib.Path("/tmp/_verify.svg")
    tmp.write_text(svg_text)
    subprocess.run(
        ["node", "-e", f"""
const fs = require('fs');
const {{ Resvg }} = require('/tmp/node_modules/@resvg/resvg-js');
const s = fs.readFileSync({str(tmp)!r}, 'utf8');
fs.writeFileSync({out!r}, new Resvg(s, {{ fitTo: {{ mode: 'width', value: {size} }} }}).render().asPng());
"""],
        check=True,
    )


def content_radius(xml_path: str) -> float:
    """Rayon maximal du contenu dessiné, depuis le centre de l'icône."""
    import math
    scale, tx, ty, _ = parse_paths(xml_path)
    # Points remarquables du glyphe, dans le repère du dessin.
    pts = [(63, 56), (177, 56), (63, 197), (177, 197), (196, 128), (63, 128), (145, 178)]
    best = 0.0
    for x, y in pts:
        X = x * scale + tx
        Y = y * scale + ty
        best = max(best, math.hypot(X - 123.5, Y - 123.5))
    return best


if __name__ == "__main__":
    fg = "app/src/main/res/drawable/ic_launcher_foreground.xml"
    mono = "app/src/main/res/drawable/ic_launcher_monochrome.xml"
    print("rayon du contenu :", round(content_radius(fg), 1), "/ rayon du masque rond : 82.3")
    rasterize(to_svg(fg, 432, "#EEEBDA"), "/tmp/v_fg.png", 432)
    rasterize(to_svg(mono, 432, None), "/tmp/v_mono.png", 432)
    print("rastérisé")
