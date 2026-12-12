#!/usr/bin/env python3
"""Genera los Lottie de "confeti de pelillos" (design/lottie/).

  python3 scripts/lottie_pelillos.py

- pelillos_rafaga.json: ráfaga de 2 s desde el centro (celebración; se reproduce una vez).
- pelillos_lluvia.json: lluvia en bucle perfecto de 3 s (fondo).
Cada uno en dos tonos: el normal para fondo claro y `_oscuro` (tonos claros) para los temas oscuros.
Los pelillos son los mismos en ambos; solo cambia el color. Todos contrastan 3:1 o más con su fondo.
La app usa las ráfagas: tras correrlo, copia `pelillos_rafaga*.json` a core/designsystem/components/src/main/res/raw/.

Cada pelillo es un mechón relleno y afilado en las puntas (forma de C o de S).
El movimiento usa pocas claves con curvas de aceleración, así el archivo pesa poco.
Semilla fija: el resultado es el mismo en cada corrida.
"""

import json
import math
import random
from pathlib import Path

SIZE = 512
OUT = Path(__file__).resolve().parent.parent / "design" / "lottie"

# Tonos de cabello: negro, castaño oscuro, castaño, cobrizo, rubio, canoso (fondo claro, crema #F6F1E7).
HAIR_CLARO = ["#1A1410", "#3B2417", "#6B4226", "#9A5A26", "#A87B32", "#7E7B76"]
# Para fondos oscuros: castaño claro, caramelo, cobrizo, miel, rubio dorado, platino.
HAIR_OSCURO = ["#A0714B", "#C68E5A", "#D07A45", "#DDAE6A", "#EFD08E", "#D8D4CC"]
WEIGHTS = [5, 4, 4, 2, 2, 2]

LINEAR = ({"x": [0.0], "y": [0.0]}, {"x": [1.0], "y": [1.0]})
EASE_OUT = ({"x": [0.33], "y": [1.0]}, {"x": [0.68], "y": [1.0]})
EASE_IN = ({"x": [0.45], "y": [0.0]}, {"x": [0.85], "y": [0.5]})
IN_OUT = ({"x": [0.45], "y": [0.0]}, {"x": [0.55], "y": [1.0]})


def r1(v):
    return round(v, 1)


def rgb(hex_):
    h = hex_.lstrip("#")
    return [round(int(h[i : i + 2], 16) / 255, 4) for i in (0, 2, 4)] + [1]


def anim(keys):
    """keys: lista de (t, valor o lista, curva o "hold"). La curva sale de esa clave."""
    k = []
    for i, (t, v, ease) in enumerate(keys):
        s = [r1(x) for x in v] if isinstance(v, list) else [r1(v)]
        kf = {"t": r1(t), "s": s}
        if i < len(keys) - 1:
            if ease == "hold":
                kf["h"] = 1
            else:
                o, inn = ease
                kf["o"], kf["i"] = o, inn
        k.append(kf)
    return {"a": 1, "k": k}


def static(v):
    return {"a": 0, "k": v}


def strand(rng, hair, scale=1.0):
    """Mechón cerrado de 2 vértices: borde de arriba y de abajo se juntan en las puntas."""
    length = rng.uniform(16, 32) * scale
    w = rng.uniform(1.1, 1.9) * scale  # medio grosor en el centro
    b1 = rng.uniform(2, 7) * scale * rng.choice([-1, 1])
    b2 = b1 if rng.random() < 0.55 else -b1 * rng.uniform(0.6, 1.2)  # C o S
    hl = length / 2
    third = length / 3
    path = {
        "c": True,
        "v": [[r1(-hl), 0], [r1(hl), 0]],
        # o[0]/i[1]: borde de arriba; o[1]/i[0]: borde de abajo (regreso).
        "o": [[r1(third), r1(b1 - w)], [r1(-third), r1(b2 + w)]],
        "i": [[r1(third), r1(b1 + w)], [r1(-third), r1(b2 - w)]],
    }
    return [
        {
            "ty": "gr",
            "nm": "mechon",
            "it": [
                {"ty": "sh", "nm": "forma", "ks": static(path)},
                {
                    "ty": "fl",
                    "nm": "color",
                    "c": static(rgb(rng.choices(hair, WEIGHTS)[0])),
                    "o": static(100),
                    "r": 1,
                },
                {
                    "ty": "tr",
                    "p": static([0, 0]),
                    "a": static([0, 0]),
                    "s": static([100, 100]),
                    "r": static(0),
                    "o": static(100),
                },
            ],
        }
    ]


def layer(ind, ip, op, ks, shapes):
    return {
        "ddd": 0,
        "ind": ind,
        "ty": 4,
        "nm": f"pelillo {ind}",
        "sr": 1,
        "ks": ks,
        "ao": 0,
        "shapes": shapes,
        "ip": ip,
        "op": op,
        "st": 0,
        "bm": 0,
    }


def tumble(rng, t_from, t_to, period, pop=False):
    """Escala X que oscila entre 100 y un valor bajo/negativo: el pelillo "voltea"."""
    low = rng.uniform(-100, 20)
    keys = []
    t = t_from
    if pop:
        keys.append((t, [0, 0], EASE_OUT))
        t += 4
    flip = True
    while t < t_to:
        keys.append((t, [100 if flip else low, 100], IN_OUT))
        flip = not flip
        t += period / 2
    keys.append((t_to, [100 if flip else low, 100], IN_OUT))
    return anim(keys)


def comp(name, frames, layers):
    return {
        "v": "5.7.4",
        "fr": 60,
        "ip": 0,
        "op": frames,
        "w": SIZE,
        "h": SIZE,
        "nm": name,
        "ddd": 0,
        "assets": [],
        "layers": layers,
        "markers": [],
    }


def rafaga(hair, count=70, frames=120, seed=7):
    rng = random.Random(seed)
    cx, cy = SIZE / 2, SIZE * 0.55
    layers = []
    for n in range(count):
        t0 = rng.uniform(0, 5)
        te = min(frames - 1, t0 + rng.uniform(85, 112))
        tp = t0 + rng.uniform(16, 28)
        a = math.radians(rng.uniform(-165, -15))
        spread = rng.uniform(70, 240)
        up = rng.uniform(80, 240) * (0.55 + 0.45 * abs(math.sin(a)))
        fall = rng.uniform(260, 420)
        spin = rng.uniform(200, 720) * rng.choice([-1, 1])
        r0 = rng.uniform(0, 360)
        ks = {
            "o": anim([(t0, 100, LINEAR), (te - 20, 100, LINEAR), (te, 0, LINEAR)]),
            "r": anim([(t0, r0, EASE_OUT), (te, r0 + spin, EASE_OUT)]),
            "p": {
                "s": True,
                "x": anim([(t0, cx, ({"x": [0.15], "y": [0.8]}, {"x": [0.5], "y": [1.0]})), (te, cx + math.cos(a) * spread, LINEAR)]),
                "y": anim([(t0, cy, EASE_OUT), (tp, cy - up, EASE_IN), (te, cy - up + fall, LINEAR)]),
            },
            "a": static([0, 0, 0]),
            "s": tumble(rng, t0, te, rng.uniform(14, 30), pop=True),
        }
        layers.append(layer(n + 1, round(t0), round(te) + 1, ks, strand(rng, hair)))
    return comp("Pelillos - rafaga", frames, layers)


def lluvia(hair, count=40, frames=180, seed=11):
    rng = random.Random(seed)
    top, bottom = -40, SIZE + 40
    layers = []
    for n in range(count):
        depth = rng.uniform(0.6, 1.1)  # más chico = más lejos
        laps = rng.choice([1, 1, 1, 2])
        cycle = frames / laps
        speed = (bottom - top) / (cycle - 1)
        phase = rng.uniform(0, cycle)
        # Posición Y: cae lineal, se congela 1 cuadro fuera de pantalla y brinca arriba.
        y_keys = []
        start = -phase
        while start < frames:
            end = start + cycle - 1
            a, b = max(start, 0), min(end, frames)
            ya = top + speed * (a - start)
            yb = top + speed * (b - start)
            if not y_keys or y_keys[-1][0] < a:
                y_keys.append((a, ya, LINEAR))
            if b < frames:
                y_keys.append((b, yb, "hold"))
            else:
                y_keys.append((frames, yb, LINEAR))
            start += cycle
        # X: vaivén periódico.
        xb = rng.uniform(10, SIZE - 10)
        amp = rng.uniform(6, 22)
        sways = rng.choice([1, 2, 3])
        x_keys = []
        step = frames / (2 * sways)
        t, sign = 0.0, rng.choice([-1, 1])
        while t <= frames + 0.01:
            x_keys.append((t, xb + sign * amp, IN_OUT))
            sign = -sign
            t += step
        turns = rng.choice([-1, 1])
        r0 = rng.uniform(0, 360)
        ks = {
            "o": static(round(70 + 30 * (depth - 0.6) / 0.5)),
            "r": anim([(0, r0, LINEAR), (frames, r0 + 360 * turns, LINEAR)]),
            "p": {"s": True, "x": anim(x_keys), "y": anim(y_keys)},
            "a": static([0, 0, 0]),
            "s": tumble(rng, 0, frames, frames / rng.choice([3, 4, 5, 6])),
        }
        layers.append(layer(n + 1, 0, frames, ks, strand(rng, hair, depth)))
    return comp("Pelillos - lluvia", frames, layers)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    files = {
        "pelillos_rafaga.json": rafaga(HAIR_CLARO),
        "pelillos_rafaga_oscuro.json": rafaga(HAIR_OSCURO),
        "pelillos_lluvia.json": lluvia(HAIR_CLARO),
        "pelillos_lluvia_oscuro.json": lluvia(HAIR_OSCURO),
    }
    for name, data in files.items():
        path = OUT / name
        path.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")
        print(f"{path.relative_to(OUT.parent.parent)}  {path.stat().st_size / 1024:.0f} KB")


if __name__ == "__main__":
    main()
