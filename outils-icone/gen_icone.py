#!/usr/bin/env python3
"""
Génère l'icône M3Notes (SVG) et les VectorDrawable Android.

Toutes les coordonnées sont dans le repère de la capture d'écran (tuile de
247 px), ce qui rend les mesures vérifiables. Le SVG utilise donc
`viewBox="0 0 247 247"`, et le VectorDrawable `viewportWidth=247`.

Géométrie relevée sur le logo officiel :

    page    x 63..177   y 56..197     coin haut-droit chanfreiné, coins r=18
    pli     triangle replié, pointe arrondie vers (143, 88)
    traits  3 barres arrondies, centres y 106,5 / 126,5 / 146
    stylo   pointe (145, 178), axe à -53,3°, capuchon vers (176, 137)
    point   centre (187, 128), rayon 9

Couleurs prélevées sur le SVG officiel :
    crème #EEEBDA   marine #223150   vert #7DE37F   sauge #AFC2AE
"""

import math
import pathlib
import subprocess

CREAM = "#EEEBDA"
NAVY = "#223150"
GREEN = "#7DE37F"
SAGE = "#AFC2AE"

VIEWPORT = 247

# --- Page -------------------------------------------------------------------
BODY = (
    "M81 56 H145 L177 90 V179 A18 18 0 0 1 159 197 H81 "
    "A18 18 0 0 1 63 179 V74 A18 18 0 0 1 81 56 Z"
)
# --- Rabat du coin ----------------------------------------------------------
FOLD = "M145 56 L177 90 L147 88.2 Q143.2 88 143.4 84.2 Z"

DASHES = [(84.0, 106.5, 72.0), (84.5, 126.5, 69.5), (85.5, 146.0, 47.5)]
DASH_H = 9.5

# --- Stylo : défini dans son repère, puis tourné et placé --------------------
STYLUS_TIP = (145.0, 178.0)
STYLUS_ANGLE = -53.3
STYLUS_LOCAL = "M0 0 L12 -6.5 H51.5 A6.5 6.5 0 0 1 51.5 6.5 H12 Z"

DOT = (187.0, 128.0, 9.0)


def rotate(x: float, y: float) -> tuple:
    """Applique la rotation puis la translation du stylo."""
    a = math.radians(STYLUS_ANGLE)
    return (
        STYLUS_TIP[0] + x * math.cos(a) - y * math.sin(a),
        STYLUS_TIP[1] + x * math.sin(a) + y * math.cos(a),
    )


def stylus_path(scale_y=1.0) -> str:
    """
    Le stylo en coordonnées absolues, sans transformation : indispensable au
    VectorDrawable, qui ne sait pas appliquer de matrice à un chemin.

    Le contour local est un trapèze à bouts arrondis. On le convertit point par
    point ; les rayons des arcs sont conservés, car une rotation les préserve.
    """
    pts = [(0.0, 0.0), (12.0, -6.5 * scale_y), (51.5, -6.5 * scale_y)]
    a = rotate(*pts[0])
    b = rotate(*pts[1])
    c = rotate(*pts[2])
    d = rotate(51.5, 6.5 * scale_y)
    e = rotate(12.0, 6.5 * scale_y)
    r = 6.5
    return (
        f"M{a[0]:.2f} {a[1]:.2f} "
        f"L{b[0]:.2f} {b[1]:.2f} "
        f"H{c[0]:.2f} ".replace("H" + f"{c[0]:.2f} ", f"L{c[0]:.2f} {c[1]:.2f} ")
        + f"A{r} {r} 0 0 1 {d[0]:.2f} {d[1]:.2f} "
        f"L{e[0]:.2f} {e[1]:.2f} Z"
    )


def rounded_bar(x: float, cy: float, w: float) -> str:
    h = DASH_H
    r = h / 2
    y0, y1 = cy - r, cy + r
    return (
        f"M{x + r:.2f} {y0:.2f} H{x + w - r:.2f} "
        f"A{r} {r} 0 0 1 {x + w - r:.2f} {y1:.2f} "
        f"H{x + r:.2f} A{r} {r} 0 0 1 {x + r:.2f} {y0:.2f} Z"
    )


def svg_document(body: str, monochrome=False) -> str:
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{VIEWPORT}" '
        f'height="{VIEWPORT}" viewBox="0 0 {VIEWPORT} {VIEWPORT}">\n  {body}\n</svg>\n'
    )


def tile_rect() -> str:
    return f'<rect width="{VIEWPORT}" height="{VIEWPORT}" rx="56" fill="{CREAM}"/>'


def coloured(tile=True) -> str:
    parts = ([tile_rect()] if tile else []) + [
        f'<path d="{BODY}" fill="{NAVY}"/>',
        f'<path d="{FOLD}" fill="{SAGE}"/>',
        *[f'<path d="{rounded_bar(x, y, w)}" fill="{CREAM}"/>' for x, y, w in DASHES],
        f'<path d="{stylus_path()}" fill="{CREAM}"/>',
        f'<circle cx="{DOT[0]}" cy="{DOT[1]}" r="{DOT[2]}" fill="{GREEN}"/>',
    ]
    return svg_document("\n  ".join(parts))


def monochrome() -> str:
    """
    Icône monochrome (Android 13+) : une seule teinte, recolorée par le
    système. Le pli, les traits et le stylo sont donc **évidés** dans la page
    (règle even-odd), sans quoi ils disparaîtraient.
    """
    # Le pli et le point vert débordent de la page : ils font donc partie de la
    # silhouette pleine. Seuls les traits et le stylo, qui sont *dans* la page,
    # sont évidés.
    solid = [BODY, FOLD]
    holes = [rounded_bar(x, y, w) for x, y, w in DASHES] + [stylus_path()]
    d = " ".join(solid) + " " + " ".join(holes)
    return svg_document(
        f'<path d="{d}" fill="#000000" fill-rule="evenodd"/>\n  '
        f'<circle cx="{DOT[0]}" cy="{DOT[1]}" r="{DOT[2]}" fill="#000000"/>'
    )


def render(src_svg: str, dst_png: str, width: int):
    node = f"""
const fs = require('fs');
const {{ Resvg }} = require('/tmp/node_modules/@resvg/resvg-js');
const svg = fs.readFileSync({src_svg!r}, 'utf8');
const png = new Resvg(svg, {{ fitTo: {{ mode: 'width', value: {width} }} }}).render().asPng();
fs.writeFileSync({dst_png!r}, png);
"""
    subprocess.run(["node", "-e", node], check=True)


if __name__ == "__main__":
    out = pathlib.Path("icone")
    out.mkdir(exist_ok=True)
    (out / "icone-m3notes.svg").write_text(coloured(tile=True))
    (out / "glyphe-seul.svg").write_text(coloured(tile=False))
    (out / "icone-monochrome.svg").write_text(monochrome())
    render(str(out / "icone-m3notes.svg"), str(out / "apercu-432.png"), 432)
    render(str(out / "glyphe-seul.svg"), str(out / "apercu-glyphe.png"), 432)
    render(str(out / "icone-monochrome.svg"), str(out / "apercu-monochrome.png"), 432)
    print("généré —\n " + stylus_path())
