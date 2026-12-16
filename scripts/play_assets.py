#!/usr/bin/env python3
"""BR-5: gráficos de Google Play en negro y oro, salidos del ícono real de la app.

Genera en ../diseno/play/negro-oro/ (fuera de git):
  - icono-512.png              ícono de la ficha (512 × 512, cuadrado; Play le pone la máscara)
  - grafico-destacado-1024x500.png

El poste sale de app/src/main/res/drawable/ic_launcher_foreground.xml (el mismo del teléfono) y las letras de las
fuentes de la app (Syne y Manrope). Usa Chrome sin ventana para dibujar.

Uso: python3 scripts/play_assets.py
"""
import pathlib
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
FONTS = ROOT / "core/designsystem/theme/src/main/res/font"
OUT = ROOT.parent / "diseno/play/negro-oro"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
A = "{http://schemas.android.com/apk/res/android}"

OBSIDIAN = "#0E0E0E"
GOLD = "#C9A84C"
CREAM = "#F2E8D5"


def color(argb: str) -> str:
    """#AARRGGBB de Android → #RRGGBB con opacidad aparte."""
    v = argb.lstrip("#")
    return "#" + (v[2:] if len(v) == 8 else v)


def launcher_svg_body() -> str:
    """El contenido del vector (viewport 512) como elementos SVG."""
    tree = ET.parse(RES / "drawable/ic_launcher_foreground.xml").getroot()
    parts, clips = [], 0

    def path(el):
        fill = el.get(f"{A}fillColor")
        stroke = el.get(f"{A}strokeColor")
        width = el.get(f"{A}strokeWidth")
        attrs = [f'd="{el.get(f"{A}pathData")}"', f'fill="{color(fill)}"' if fill else 'fill="none"']
        if stroke:
            attrs += [f'stroke="{color(stroke)}"', f'stroke-width="{width or 1}"']
        return f"<path {' '.join(attrs)}/>"

    for el in tree:
        if el.tag == "path":
            parts.append(path(el))
        elif el.tag == "group":
            clip = el.find("clip-path")
            clips += 1
            cid = f"c{clips}"
            inner = "".join(path(p) for p in el if p.tag == "path")
            if clip is not None:
                parts.append(f'<clipPath id="{cid}"><path d="{clip.get(f"{A}pathData")}"/></clipPath>')
                parts.append(f'<g clip-path="url(#{cid})">{inner}</g>')
            else:
                parts.append(f"<g>{inner}</g>")
    return "".join(parts)


def fonts_css() -> str:
    return f"""
@font-face {{ font-family: Syne; src: url('file://{FONTS / "syne.ttf"}'); font-weight: 400 800; }}
@font-face {{ font-family: Manrope; src: url('file://{FONTS / "manrope.ttf"}'); font-weight: 200 800; }}
html, body {{ margin: 0; padding: 0; background: {OBSIDIAN}; overflow: hidden; }}
"""


def render(html: str, width: int, height: int, out: pathlib.Path):
    with tempfile.TemporaryDirectory() as tmp:
        page = pathlib.Path(tmp) / "p.html"
        page.write_text(html, encoding="utf-8")
        subprocess.run(
            [CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
             "--allow-file-access-from-files", f"--window-size={width},{height}",
             "--virtual-time-budget=3000", f"--screenshot={out}", page.as_uri()],
            check=True, capture_output=True,
        )
    print(f"✔ {out.relative_to(ROOT.parent)}")


def icon(body: str):
    html = f"""<!doctype html><meta charset="utf-8"><style>{fonts_css()}</style>
<svg width="512" height="512" viewBox="0 0 512 512" xmlns="http://www.w3.org/2000/svg">
<rect width="512" height="512" fill="{OBSIDIAN}"/>{body}</svg>"""
    render(html, 512, 512, OUT / "icono-512.png")


def feature(body: str):
    # Play recorta y tapa los bordes en algunos lugares: lo importante va al centro y lejos de las orillas.
    html = f"""<!doctype html><meta charset="utf-8"><style>{fonts_css()}
.f {{ width: 1024px; height: 500px; position: relative;
     background: radial-gradient(ellipse at 28% 50%, #1d1a14 0%, {OBSIDIAN} 62%); }}
.poste {{ position: absolute; left: 96px; top: 70px; width: 360px; height: 360px; }}
.txt {{ position: absolute; left: 470px; top: 0; height: 500px; display: flex; flex-direction: column;
       justify-content: center; }}
.marca {{ font-family: Syne; font-weight: 700; font-size: 92px; letter-spacing: 6px; color: {GOLD}; line-height: 1; }}
.sub {{ font-family: Manrope; font-weight: 600; font-size: 24px; letter-spacing: 12px; color: {CREAM};
        opacity: .85; margin-top: 14px; }}
.linea {{ width: 64px; height: 2px; background: {GOLD}; margin: 34px 0 26px; opacity: .8; }}
.lema {{ font-family: Manrope; font-weight: 500; font-size: 30px; color: {CREAM}; line-height: 1.35; }}
</style>
<div class="f">
  <svg class="poste" viewBox="0 0 512 512" xmlns="http://www.w3.org/2000/svg">{body}</svg>
  <div class="txt">
    <div class="marca">THE ROOM</div>
    <div class="sub">BARBERÍA</div>
    <div class="linea"></div>
    <div class="lema">Reserva tu estilo.<br>Tu barbería, en orden.</div>
  </div>
</div>"""
    render(html, 1024, 500, OUT / "grafico-destacado-1024x500.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    body = launcher_svg_body()
    icon(body)
    feature(body)
