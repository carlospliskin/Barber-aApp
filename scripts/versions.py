#!/usr/bin/env python3
"""Q6: revisa la regla «librerías en versión n o n-1» contra los repositorios públicos.

Lee gradle/libs.versions.toml, busca un artefacto por cada versión (librerías y plugins) en Google Maven,
Maven Central y el portal de plugins de Gradle, y compara con las versiones estables publicadas.

  python3 scripts/versions.py          # tabla; sale con 1 si alguna está por debajo de n-1
  python3 scripts/versions.py --test   # pruebas de la lógica (sin red)

n = la línea mayor.menor más nueva; n-1 = la anterior (un parche atrás se avisa con «+parche»). Estable = sin alpha/beta/rc/dev/eap/M/SNAPSHOT.
"""
import re
import sys
import tomllib
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPOS = [
    "https://dl.google.com/android/maven2",
    "https://repo1.maven.org/maven2",
    "https://plugins.gradle.org/m2",
]
UNSTABLE = re.compile(r"(alpha|beta|rc|dev|eap|snapshot|preview|-m\d|\.m\d)", re.IGNORECASE)


def is_stable(v: str) -> bool:
    return not UNSTABLE.search(v)


def key(v: str):
    """Orden de versiones: los números como números ("1.10" > "1.9")."""
    return [int(p) if p.isdigit() else p for p in re.split(r"[.\-]", v)]


def line(v: str) -> str:
    """Línea de versión: mayor.menor ("9.5.3" → "9.5"; el BOM "2026.12.00" → "2026.12")."""
    return ".".join(re.split(r"[.\-]", v)[:2])


def classify(used: str, published: list[str]) -> tuple[str, str]:
    """(estado, última estable) por línea mayor.menor. Estado: "n", "n-1", "vieja", "?" o "nueva".

    Un parche atrás dentro de la línea n o n-1 cuenta como esa línea (se marca con "+parche").
    """
    stable = sorted({v for v in published if is_stable(v)}, key=key)
    if not stable:
        return "?", "-"
    latest = stable[-1]
    if used not in stable and key(used) > key(latest):
        return "nueva", latest
    lines = sorted({line(v) for v in stable}, key=key)
    newest_in_line = max((v for v in stable if line(v) == line(used)), key=key, default=used)
    patch = "" if used == newest_in_line else " +parche"
    if line(used) == lines[-1]:
        return "n" + patch, latest
    if len(lines) >= 2 and line(used) == lines[-2]:
        return "n-1" + patch, latest
    return "vieja", latest


def artifacts(toml: dict) -> dict[str, str]:
    """version.ref → "grupo:artefacto" (el primero que la usa; los plugins por su marcador)."""
    out: dict[str, str] = {}
    for lib in toml.get("libraries", {}).values():
        if isinstance(lib, dict) and "version" in lib and isinstance(lib["version"], dict):
            ref = lib["version"].get("ref")
        else:
            ref = lib.get("version.ref") if isinstance(lib, dict) else None
        if ref and "module" in lib:
            out.setdefault(ref, lib["module"])
    for plugin in toml.get("plugins", {}).values():
        ref = plugin.get("version", {}).get("ref") if isinstance(plugin.get("version"), dict) else None
        if ref:
            out.setdefault(ref, f"{plugin['id']}:{plugin['id']}.gradle.plugin")
    return out


def published(module: str) -> list[str]:
    group, name = module.split(":")
    for repo in REPOS:
        url = f"{repo}/{group.replace('.', '/')}/{name}/maven-metadata.xml"
        try:
            with urllib.request.urlopen(url, timeout=15) as r:
                return re.findall(r"<version>([^<]+)</version>", r.read().decode())
        except Exception:
            continue
    return []


def main() -> int:
    toml = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text())
    versions = toml["versions"]
    bad = 0
    print(f"{'versión':22} {'usada':14} {'última':14} estado")
    for ref, module in sorted(artifacts(toml).items()):
        used = versions.get(ref)
        if used is None:
            continue
        state, latest = classify(used, published(module))
        bad += state == "vieja"
        print(f"{ref:22} {used:14} {latest:14} {state}")
    if bad:
        print(f"\n{bad} por debajo de n-1: actualizar (y anotar en docs/PLAN.md › Versiones).")
    return 1 if bad else 0


def test() -> int:
    pub = ["1.7.0", "1.8.0", "1.9.0", "1.10.0-alpha01", "1.9.1", "2.0.0-rc1"]
    assert classify("1.9.1", pub) == ("n", "1.9.1")
    assert classify("1.9.0", pub) == ("n +parche", "1.9.1")
    assert classify("1.8.0", pub) == ("n-1", "1.9.1")
    assert classify("1.7.0", pub) == ("vieja", "1.9.1")
    assert classify("2026.09.00", ["2026.09.00", "2026.11.00", "2026.12.00"]) == ("vieja", "2026.12.00")
    assert classify("1.10.0", ["1.9.0"]) == ("nueva", "1.9.0")
    assert classify("1.0", []) == ("?", "-")
    assert key("1.10.0") > key("1.9.0")
    assert not is_stable("2026.12.00-beta01") and is_stable("2026.09.00")
    toml = tomllib.loads(
        '[versions]\nk = "1"\n[libraries]\na = { module = "g:a", version.ref = "k" }\n'
        '[plugins]\np = { id = "x.y", version.ref = "q" }\n'
    )
    assert artifacts(toml) == {"k": "g:a", "q": "x.y:x.y.gradle.plugin"}
    print("ok")
    return 0


if __name__ == "__main__":
    sys.exit(test() if "--test" in sys.argv else main())
