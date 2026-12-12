#!/usr/bin/env python3
"""
Applique la nouvelle icône M3Notes au projet Android.

Produit, à partir de la géométrie de `gen_icone.py` :

  res/values/colors.xml                    fond de l'icône adaptative
  res/mipmap-anydpi-v26/ic_launcher.xml    référence le VectorDrawable
  res/mipmap-anydpi-v33/ic_launcher.xml    + couche monochrome
  res/drawable/ic_launcher_foreground.xml  le glyphe
  res/mipmap-*/ic_launcher_legacy.png      icône carrée, 5 densités
  res/drawable-nodpi/pwa_icon.png          logo de l'écran de connexion

Le taux de remplissage du glyphe est calé sur les autres applications M3,
mesuré sur une capture d'écran du lanceur : M3Finances 69 %, M3Board 71 %,
M3Calculatrice 61 %. On vise 68 %.
"""
import math
import pathlib
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import gen_icone as g  # noqa: E402

# --- Échelle ------------------------------------------------------------------
#
# Dans une icône adaptative, le lanceur ne montre que les 72 dp centraux d'un
# canevas de 108 dp. Le SVG du logo officiel, lui, était cadré serré sur le
# dessin : posé tel quel, le glyphe occupait 86 % de la tuile visible (mesuré
# 88 % sur une capture du lanceur) — trop gros à côté des autres applications M3.
#
# Référence mesurée sur capture : M3Board 71 %, M3Finances 69 %,
# M3Calculatrice 61 %. On vise le haut de cette fourchette sans dépasser la
# zone sûre : la page garde ses proportions, le glyphe est simplement réduit.
GLYPH_W, GLYPH_H = 133.0, 141.0
GLYPH_CX, GLYPH_CY = 129.5, 126.5

VISIBLE = 72 / 108 * g.VIEWPORT          # taille de la tuile vue par le lanceur
SAFE_R = 66 / 108 * g.VIEWPORT / 2       # rayon où le contenu reste visible partout
HALF_DIAG = math.hypot(GLYPH_W, GLYPH_H) / 2

# Plafond imposé par la zone sûre, avec une marge d'un pour cent.
SCALE = SAFE_R / HALF_DIAG * 0.99
FILL = GLYPH_H * SCALE / VISIBLE

TX = g.VIEWPORT / 2 - GLYPH_CX * SCALE
TY = g.VIEWPORT / 2 - GLYPH_CY * SCALE

RES = pathlib.Path("app/src/main/res")


def vector(body: str) -> str:
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp"\n'
        '    android:height="108dp"\n'
        f'    android:viewportWidth="{g.VIEWPORT}"\n'
        f'    android:viewportHeight="{g.VIEWPORT}">\n'
        f'{body}\n'
        '</vector>\n'
    )


def group(body: str) -> str:
    return (
        f'    <group android:scaleX="{SCALE:.5f}"\n'
        f'        android:scaleY="{SCALE:.5f}"\n'
        f'        android:translateX="{TX:.2f}"\n'
        f'        android:translateY="{TY:.2f}">\n'
        f'{body}'
        f'    </group>'
    )


def circle_path(cx: float, cy: float, r: float) -> str:
    """Un cercle en `pathData` : <path> ne connaît pas d'élément circle."""
    return (
        f"M{cx - r:.2f},{cy:.2f} "
        f"a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0 "
        f"a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0"
    )


def foreground() -> str:
    body = [
        f'        <path android:pathData="{g.BODY}" android:fillColor="{g.NAVY}"/>\n',
        f'        <path android:pathData="{g.FOLD}" android:fillColor="{g.SAGE}"/>\n',
    ]
    for x, y, w in g.DASHES:
        body.append(
            f'        <path android:pathData="{g.rounded_bar(x, y, w)}" '
            f'android:fillColor="{g.CREAM}"/>\n'
        )
    body.append(f'        <path android:pathData="{g.stylus_path()}" android:fillColor="{g.CREAM}"/>\n')
    body.append(
        f'        <path android:pathData="{circle_path(*g.DOT)}" '
        f'android:fillColor="{g.GREEN}"/>\n'
    )
    return vector(group("".join(body)))


def monochrome() -> str:
    # Le pli et le point vert font partie de la silhouette ; les traits et le
    # stylo sont des trous (evenOdd), sinon tout serait un bloc plein.
    holes = [g.rounded_bar(x, y, w) for x, y, w in g.DASHES] + [g.stylus_path()]
    d = " ".join([g.BODY, g.FOLD] + holes)
    body = (
        f'        <path android:pathData="{d}" android:fillColor="#000000" '
        f'android:fillType="evenOdd"/>\n'
        f'        <path android:pathData="{circle_path(*g.DOT)}" '
        f'android:fillColor="#000000"/>\n'
    )
    return vector(group(body))


ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
{MONO}</adaptive-icon>
"""


def render(svg_text: str, dst: pathlib.Path, width: int):
    tmp = pathlib.Path("/tmp/_icon.svg")
    tmp.write_text(svg_text)
    node = f"""
const fs = require('fs');
const {{ Resvg }} = require('/tmp/node_modules/@resvg/resvg-js');
const svg = fs.readFileSync({str(tmp)!r}, 'utf8');
const png = new Resvg(svg, {{ fitTo: {{ mode: 'width', value: {width} }} }}).render().asPng();
fs.writeFileSync({str(dst)!r}, png);
"""
    subprocess.run(["node", "-e", node], check=True)


def full_icon_svg(size: int, radius: float) -> str:
    """Icône complète (fond arrondi + glyphe) pour les PNG hérités."""
    inner = [
        f'<path d="{g.BODY}" fill="{g.NAVY}"/>',
        f'<path d="{g.FOLD}" fill="{g.SAGE}"/>',
        *[f'<path d="{g.rounded_bar(x, y, w)}" fill="{g.CREAM}"/>' for x, y, w in g.DASHES],
        f'<path d="{g.stylus_path()}" fill="{g.CREAM}"/>',
        f'<circle cx="{g.DOT[0]}" cy="{g.DOT[1]}" r="{g.DOT[2]}" fill="{g.GREEN}"/>',
    ]
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
        f'viewBox="0 0 {g.VIEWPORT} {g.VIEWPORT}">'
        f'<rect width="{g.VIEWPORT}" height="{g.VIEWPORT}" rx="{radius}" fill="{g.CREAM}"/>'
        f'<g transform="translate({TX:.2f} {TY:.2f}) scale({SCALE:.5f})">'
        + "".join(inner) +
        '</g></svg>'
    )


def main():
    print(f"échelle glyphe : {SCALE:.4f} → glyphe à {FILL:.1%} de la tuile visible")
    print(f"translation    : ({TX:.2f}, {TY:.2f})")

    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(foreground())
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(monochrome())

    mono_block = '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
    (RES / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(ADAPTIVE.replace("{MONO}", ""))
    (RES / "mipmap-anydpi-v33" / "ic_launcher.xml").write_text(ADAPTIVE.replace("{MONO}", mono_block))
    # La couche monochrome vient d'un drawable : les PNG ne servent plus.
    for png in (RES / "mipmap-xxxhdpi").glob("ic_launcher_foreground.png"):
        png.unlink()
    for png in (RES / "mipmap-xxxhdpi").glob("ic_launcher_monochrome.png"):
        png.unlink()

    # Icône carrée : 48 dp, densités mdpi → xxxhdpi.
    for folder, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        svg = full_icon_svg(px, radius=px * 0.22)
        render(svg, RES / f"mipmap-{folder}" / "ic_launcher_legacy.png", px)

    render(full_icon_svg(192, radius=192 * 0.18), RES / "drawable-nodpi" / "pwa_icon.png", 192)
    print("icône appliquée")


if __name__ == "__main__":
    main()
