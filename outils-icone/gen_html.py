#!/usr/bin/env python3
"""
Construit `apercu-icone.html` : une page autonome (aucune ressource externe)
qui montre l'icône M3Notes et permet de télécharger les fichiers sources.

Les coordonnées viennent de `gen_icone.py`, pour qu'aperçu et fichiers livrés
ne puissent pas diverger.
"""
import base64
import pathlib
import sys
import urllib.parse

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import gen_icone as g  # noqa: E402

# --- Géométrie ---------------------------------------------------------------
BODY, FOLD = g.BODY, g.FOLD
DASHES, DOT = g.DASHES, g.DOT
STYLUS = g.stylus_path()
CREAM, NAVY, GREEN, SAGE = g.CREAM, g.NAVY, g.GREEN, g.SAGE

# Échelle appliquée au glyphe dans une icône adaptative (zone de sécurité).
SAFE_SCALE = 0.7683
SAFE_TX, SAFE_TY = 23.62, 26.31


def glyph(mono=False) -> str:
    """Le glyphe seul, en coordonnées absolues, prêt à poser dans un <svg>."""
    if mono:
        holes = [g.rounded_bar(x, y, w) for x, y, w in DASHES] + [STYLUS]
        d = " ".join([BODY, FOLD] + holes)
        return (
            f'<path d="{d}" fill="#111111" fill-rule="evenodd"/>'
            f'<circle cx="{DOT[0]}" cy="{DOT[1]}" r="{DOT[2]}" fill="#111111"/>'
        )
    parts = [
        f'<path d="{BODY}" fill="{NAVY}"/>',
        f'<path d="{FOLD}" fill="{SAGE}"/>',
        *[f'<path d="{g.rounded_bar(x, y, w)}" fill="{CREAM}"/>' for x, y, w in DASHES],
        f'<path d="{STYLUS}" fill="{CREAM}"/>',
        f'<circle cx="{DOT[0]}" cy="{DOT[1]}" r="{DOT[2]}" fill="{GREEN}"/>',
    ]
    return "".join(parts)


def svg(size: int, extra_class: str = "", mono=False, scale=None) -> str:
    """Une icône complète : fond crème arrondi + glyphe (éventuellement réduit)."""
    inner = glyph(mono=mono)
    if scale:
        inner = (
            f'<g transform="translate({SAFE_TX} {SAFE_TY}) scale({scale})">{inner}</g>'
        )
    bg = "" if mono else f'<rect width="247" height="247" rx="56" fill="{CREAM}"/>'
    return (
        f'<svg class="{extra_class}" width="{size}" height="{size}" '
        f'viewBox="0 0 247 247" xmlns="http://www.w3.org/2000/svg" '
        f'role="img">{bg}{inner}</svg>'
    )


# --- Fichiers téléchargeables -------------------------------------------------
def official_png(path: str) -> str:
    """Le logo officiel, embarqué en base64 : comparaison sans réseau."""
    try:
        return base64.b64encode(pathlib.Path(path).read_bytes()).decode()
    except OSError:
        return ""


def data_uri(text: str, mime: str) -> str:
    return f"data:{mime};charset=utf-8," + urllib.parse.quote(text)


FILES = {
    "icone-m3notes.svg": g.coloured(tile=True),
    "glyphe-seul.svg": g.coloured(tile=False),
    "icone-monochrome.svg": g.monochrome(),
}
XML_FILES = {}
for name in ("ic_launcher_foreground.xml", "ic_launcher_monochrome.xml"):
    p = pathlib.Path("icone") / name
    if p.exists():
        XML_FILES[name] = p.read_text()


def download_links() -> str:
    rows = []
    for name, text in FILES.items():
        rows.append(
            f'<a class="dl" download="{name}" href="{data_uri(text, "image/svg+xml")}">'
            f'<span class="dl-name">{name}</span><span class="dl-hint">SVG vectoriel</span></a>'
        )
    for name, text in XML_FILES.items():
        rows.append(
            f'<a class="dl" download="{name}" href="{data_uri(text, "text/xml")}">'
            f'<span class="dl-name">{name}</span><span class="dl-hint">VectorDrawable Android</span></a>'
        )
    return "\n".join(rows)


OFFICIAL_NOTES = official_png("/tmp/off-notes-s.png")
OFFICIAL_FIN = official_png("/tmp/off-fin-s.png")


# --- Page ---------------------------------------------------------------------
HTML = f"""<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>M3Notes — icône, aperçu</title>
<style>
  :root {{
    --cream: {CREAM};
    --navy: {NAVY};
    --green: {GREEN};
    --sage: {SAGE};
    --page: #14161a;
    --card: #1d2026;
    --ink: #e9e7e0;
    --muted: #9aa0a8;
  }}
  * {{ box-sizing: border-box; }}
  body {{
    margin: 0; padding: 28px 20px 60px;
    background: var(--page); color: var(--ink);
    font: 15px/1.55 -apple-system, "Segoe UI", Roboto, system-ui, sans-serif;
  }}
  .wrap {{ max-width: 960px; margin: 0 auto; }}
  h1 {{ font-size: 22px; margin: 0 0 4px; letter-spacing: -0.01em; }}
  .sub {{ color: var(--muted); margin: 0 0 26px; font-size: 14px; }}
  h2 {{ font-size: 14px; text-transform: uppercase; letter-spacing: .09em;
        color: var(--muted); margin: 34px 0 14px; font-weight: 600; }}
  .grid {{ display: grid; gap: 16px; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); }}
  .official {{ border-radius: 22%; display: block; }}
  .card {{ background: var(--card); border-radius: 16px; padding: 16px;
           display: flex; flex-direction: column; align-items: center; gap: 12px; }}
  .caption {{ font-size: 12.5px; color: var(--muted); text-align: center; }}
  .mask {{ width: 180px; height: 180px; display: grid; place-items: center; overflow: hidden; }}
  .mask.squircle {{ border-radius: 22%; }}
  .mask.round {{ border-radius: 50%; }}
  .mask svg {{ display: block; }}
  .brut {{ width: 180px; height: 180px; border-radius: 22%; background: #2b2f36;
           display: grid; place-items: center; }}
  .themed {{ width: 180px; height: 180px; border-radius: 22%;
             background: #203c27; display: grid; place-items: center; }}
  .themed svg path, .themed svg circle {{ fill: #c6e2be !important; }}
  .themed svg path[fill-rule="evenodd"] {{ fill: #c6e2be; }}
  .sizes {{ display: flex; align-items: flex-end; gap: 26px; flex-wrap: wrap; }}
  .size-item {{ display: flex; flex-direction: column; align-items: center; gap: 6px; }}
  .size-label {{ font-size: 11.5px; color: var(--muted); }}
  .swatches {{ display: grid; gap: 12px; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); }}
  .swatch {{ display: flex; align-items: center; gap: 12px; background: var(--card);
             padding: 12px 14px; border-radius: 12px; }}
  .chip {{ width: 38px; height: 38px; border-radius: 10px; border: 1px solid #ffffff22; flex: none; }}
  .swatch b {{ display: block; font-size: 13px; }}
  .swatch code {{ font-size: 12px; color: var(--muted); }}
  .dl {{ display: flex; justify-content: space-between; align-items: center;
         background: var(--card); color: var(--ink); text-decoration: none;
         padding: 13px 16px; border-radius: 12px; margin-bottom: 10px;
         border: 1px solid #ffffff12; }}
  .dl:hover {{ border-color: var(--green); }}
  .dl-name {{ font-family: ui-monospace, "SF Mono", Menlo, monospace; font-size: 13px; }}
  .dl-hint {{ font-size: 11.5px; color: var(--muted); }}
  .home {{ background: linear-gradient(#1a2230, #101722); border-radius: 20px;
           padding: 34px; display: flex; gap: 26px; justify-content: center; }}
  .home .item {{ display: flex; flex-direction: column; align-items: center; gap: 8px; }}
  .home .label {{ font-size: 13px; }}
  ul {{ margin: 8px 0 0; padding-left: 20px; color: var(--muted); font-size: 13.5px; }}
  li {{ margin-bottom: 6px; }}
</style>
</head>
<body>
<div class="wrap">

  <h1>M3Notes — nouvelle icône</h1>
  <p class="sub">Proposition reconstruite en vectoriel d'après le logo officiel.
     Aucune ressource externe : cette page s'ouvre hors ligne.</p>

  <h2>Comparaison</h2>
  <div class="grid">
    <div class="card">
      <img class="official" width="180" height="180" alt="Logo officiel M3Notes"
           src="data:image/png;base64,{OFFICIAL_NOTES}">
      <div class="caption"><b>Officiel</b> (ta capture)</div>
    </div>
    <div class="card">
      {svg(180)}
      <div class="caption">Proposition — couleur</div>
    </div>
    <div class="card">
      <div class="themed">{svg(180, mono=True)}</div>
      <div class="caption">Monochrome, recolorée par le système<br>(Android 13+)</div>
    </div>
    <div class="card">
      <div class="brut"><svg width="180" height="180" viewBox="0 0 247 247">{glyph(mono=True)}</svg></div>
      <div class="caption">Monochrome, silhouette brute<br>(les trous sont les traits)</div>
    </div>
  </div>

  <h2>Masques du lanceur</h2>
  <div class="grid">
    <div class="card">
      <div class="mask squircle">{svg(180)}</div>
      <div class="caption">Arrondi (squircle), forme par défaut</div>
    </div>
    <div class="card">
      <div class="mask round">{svg(180)}</div>
      <div class="caption">Rond — le cas le plus contraignant</div>
    </div>
  </div>

  <h2>Tailles réelles</h2>
  <div class="card">
    <div class="sizes">
      <div class="size-item">{svg(96)}<span class="size-label">96 px</span></div>
      <div class="size-item">{svg(72)}<span class="size-label">72 px</span></div>
      <div class="size-item">{svg(48)}<span class="size-label">48 px</span></div>
      <div class="size-item">{svg(32)}<span class="size-label">32 px</span></div>
      <div class="size-item">{svg(24)}<span class="size-label">24 px</span></div>
    </div>
  </div>

  <h2>Sur l'écran d'accueil</h2>
  <div class="home">
    <div class="item">
      <img class="official" width="80" height="80" alt="M3Finances"
           src="data:image/png;base64,{OFFICIAL_FIN}">
      <span class="label">M3Finances</span>
    </div>
    <div class="item">
      <div class="mask squircle" style="width:80px;height:80px">{svg(80)}</div>
      <span class="label">M3Notes</span>
    </div>
  </div>

  <h2>Couleurs</h2>
  <div class="swatches">
    <div class="swatch"><div class="chip" style="background:{CREAM}"></div>
      <div><b>Crème</b><code>{CREAM}</code></div></div>
    <div class="swatch"><div class="chip" style="background:{NAVY}"></div>
      <div><b>Marine</b><code>{NAVY}</code></div></div>
    <div class="swatch"><div class="chip" style="background:{GREEN}"></div>
      <div><b>Vert</b><code>{GREEN}</code></div></div>
    <div class="swatch"><div class="chip" style="background:{SAGE}"></div>
      <div><b>Sauge (pli)</b><code>{SAGE}</code></div></div>
  </div>
  <ul>
    <li>Aucune de ces couleurs n'existe encore dans le dépôt : l'icône actuelle est bleue
        (<code>#1A73E8</code>), le vert du widget est <code>#3C6A1C</code>.</li>
    <li>Elles remplacent donc entièrement la palette de l'icône.</li>
  </ul>

  <h2>Téléchargements</h2>
  {download_links()}

  <h2>Points techniques</h2>
  <ul>
    <li>Le glyphe déborde de la page (point vert, stylo) : dans une icône adaptative,
        il est réduit à 77 % et centré, sinon le lanceur le rogne sur masque rond.</li>
    <li>Le monochrome doit être <b>évidé</b> (règle even-odd) : traits et stylo sont des trous
        dans la page, sans quoi tout serait un bloc plein.</li>
    <li>Android dessine lui-même la forme : le fond est une couleur unie, pas un arrondi.</li>
    <li>Rien n'a été ajouté au dépôt pour l'instant — c'était une proposition.</li>
  </ul>

</div>
</body>
</html>
"""

if __name__ == "__main__":
    pathlib.Path("apercu-icone.html").write_text(HTML, encoding="utf-8")
    print("apercu-icone.html :", len(HTML), "octets")
