#!/usr/bin/env python3
"""Genera el catálogo de cortes (R-17) desde design/haircuts/haircut_catalog.json.

Salidas (no editar a mano):
  - feature/catalog/domain/.../model/Haircuts.kt  → datos puros (categorías y cortes)
  - core/designsystem/.../component/HaircutIcons.kt → id del corte → drawable chico/grande

Los drawables `cut_<id>_sm.xml` / `cut_<id>_lg.xml` van en core/designsystem/src/main/res/drawable.
Uso: python3 scripts/haircuts.py
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "design/haircuts/haircut_catalog.json"
DRAWABLES = ROOT / "core/designsystem/src/main/res/drawable"
DOMAIN = ROOT / "feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/model/Haircuts.kt"
ICONS = ROOT / "core/designsystem/src/main/kotlin/com/barberia/core/designsystem/component/HaircutIcons.kt"

HEADER = "// Generado por scripts/haircuts.py desde design/haircuts/haircut_catalog.json. No editar a mano.\n"


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def main() -> int:
    data = json.loads(SRC.read_text(encoding="utf-8"))
    cuts = data["cuts"]
    ids = {c["id"] for c in cuts}
    missing = [
        f"{c['assets'][k]}.xml"
        for c in cuts
        for k in ("small", "large")
        if not (DRAWABLES / f"{c['assets'][k]}.xml").exists()
    ]
    if missing:
        print("Faltan drawables:", missing[:5], file=sys.stderr)
        return 1
    for cat in data["categories"]:
        unknown = [i for i in cat["cuts"] if i not in ids]
        if unknown:
            print(f"Categoría {cat['id']} con cortes desconocidos: {unknown}", file=sys.stderr)
            return 1

    lines = [HEADER, "package com.barberia.feature.catalog.domain.model\n"]
    lines.append("/** Catálogo fijo de cortes con ícono (R-17). El dueño elige de aquí los estilos de cada servicio. */")
    lines.append("object Haircuts {")
    lines.append("    val categories: List<HaircutCategory> = listOf(")
    for cat in data["categories"]:
        lines.append(f"        HaircutCategory(\n            {kstr(cat['id'])},\n            {kstr(cat['name'])},\n            listOf(")
        lines.extend(f"                {kstr(i)}," for i in cat["cuts"])
        lines.append("            )\n        ),")
    lines.append("    )\n")
    lines.append("    val all: List<Haircut> = listOf(")
    for c in cuts:
        fields = ",\n".join(f"            {kstr(c[k])}" for k in ("id", "name", "description", "length", "sides"))
        lines.append(f"        Haircut(\n{fields}\n        ),")
    lines.append("    )\n")
    lines.append("    private val byId = all.associateBy { it.id }")
    lines.append("    private val byLowerName = all.associateBy { it.name.lowercase() }\n")
    lines.append("    fun byId(id: String): Haircut? = byId[id]\n")
    lines.append("    /** El servicio guarda el nombre del estilo; si coincide con un corte (sin importar mayúsculas), tiene ícono. */")
    lines.append("    fun byName(name: String): Haircut? = byLowerName[name.trim().lowercase()]\n")
    lines.append("    fun cutsOf(category: HaircutCategory): List<Haircut> = category.cutIds.mapNotNull(byId::get)")
    lines.append("}\n")
    lines.append("data class HaircutCategory(val id: String, val name: String, val cutIds: List<String>)\n")
    lines.append(
        "data class Haircut(val id: String, val name: String, val description: String, val length: String, val sides: String)"
    )
    DOMAIN.write_text("\n".join(lines) + "\n", encoding="utf-8")

    icons = [HEADER, "package com.barberia.core.designsystem.component\n", "import com.barberia.core.designsystem.R\n"]
    icons.append("/** Íconos de cortes (R-17): chico para el grid (80 dp), grande para el detalle (184 dp). */")
    icons.append("object HaircutIcons {")
    icons.append("    private val small: Map<String, Int> = mapOf(")
    for c in cuts:
        icons.append(f"        {kstr(c['id'])} to R.drawable.{c['assets']['small']},")
    icons.append("    )\n")
    icons.append("    private val large: Map<String, Int> = mapOf(")
    for c in cuts:
        icons.append(f"        {kstr(c['id'])} to R.drawable.{c['assets']['large']},")
    icons.append("    )\n")
    icons.append("    fun small(id: String): Int? = small[id]\n")
    icons.append("    fun large(id: String): Int? = large[id]")
    icons.append("}")
    ICONS.write_text("\n".join(icons) + "\n", encoding="utf-8")
    print(f"{len(cuts)} cortes en {len(data['categories'])} categorías")
    return 0


if __name__ == "__main__":
    sys.exit(main())
