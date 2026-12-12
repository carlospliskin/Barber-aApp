#!/usr/bin/env python3
"""Genera el catálogo de estilos con dibujo: cortes (R-17, design/haircuts/haircut_catalog.json) y
barbas (R-18, design/beards/beard_catalog.json, mismo esquema con `beards` y `zone`).

Salidas (no editar a mano):
  - feature/catalog/domain/.../model/Haircuts.kt  → datos puros (categorías y cortes)
  - core/designsystem/icons/.../component/HaircutIcons.kt → id del corte → drawable chico/grande

Los drawables `cut_<id>_*.xml` y `beard_<id>_*.xml` (sm/lg) van en core/designsystem/icons/src/main/res/drawable.
Uso: python3 scripts/haircuts.py
"""
import json
import re
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "design/haircuts/haircut_catalog.json"
BEARDS = ROOT / "design/beards/beard_catalog.json"
DRAWABLES = ROOT / "core/designsystem/icons/src/main/res/drawable"
DOMAIN = ROOT / "feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/model/Haircuts.kt"
ICONS = ROOT / "core/designsystem/icons/src/main/kotlin/com/barberia/core/designsystem/component/HaircutIcons.kt"

HEADER = (
    "// Generado por scripts/haircuts.py desde design/haircuts/haircut_catalog.json y\n"
    "// design/beards/beard_catalog.json. No editar a mano.\n"
)


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def main() -> int:
    data = json.loads(SRC.read_text(encoding="utf-8"))
    # R-18: las barbas entran al mismo catálogo (después de los cortes); `zone` ocupa el lugar de `sides`.
    beards = json.loads(BEARDS.read_text(encoding="utf-8"))
    data["categories"] += [
        {"id": c["id"], "name": c["name"], "description": c["description"], "cuts": c["beards"]} for c in beards["categories"]
    ]
    data["cuts"] += [{**b, "sides": b["zone"]} for b in beards["beards"]]
    cuts = data["cuts"]
    names = [c["name"].lower() for c in cuts]
    if len(set(names)) != len(names) or len({c["id"] for c in cuts}) != len(cuts):
        print("Hay ids o nombres repetidos entre cortes y barbas", file=sys.stderr)
        return 1
    if any(len(c["name"]) > 24 for c in cuts):
        print("Un nombre pasa de 24 letras (límite del estilo en la cita)", file=sys.stderr)
        return 1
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
    for pop in (data["popular"], beards["popular"]):
        if any(i not in ids for i in pop):
            print("Un corte de 'popular' no existe", file=sys.stderr)
            return 1
    # R-17-b: las citas y servicios guardan el NOMBRE del estilo. Si un corte cambia de nombre, el anterior va en
    # "aliases" para que lo ya guardado siga encontrando su ícono. Se compara con el Haircuts.kt que ya existe.
    taken = {c["name"].lower() for c in cuts}
    aliases = {}
    for c in cuts:
        for a in c.get("aliases", []):
            if a.lower() in taken or a.lower() in aliases:
                print(f"El alias '{a}' choca con un nombre u otro alias", file=sys.stderr)
                return 1
            aliases[a.lower()] = (a, c["id"])
    if DOMAIN.exists():
        before = dict(re.findall(r'Haircut\(\s*"([^"]+)",\s*"([^"]+)"', DOMAIN.read_text(encoding="utf-8")))
        for c in cuts:
            old = before.get(c["id"])
            if old and old != c["name"] and old.lower() not in aliases and old.lower() != c["name"].lower():
                print(f"'{old}' ahora se llama '{c['name']}': agrega \"aliases\": [\"{old}\"] a ese corte"
                      " para que las citas guardadas no pierdan el ícono", file=sys.stderr)
                return 1
    for cat in data["categories"]:
        unknown = [i for i in cat["cuts"] if i not in ids]
        if unknown:
            print(f"Categoría {cat['id']} con cortes desconocidos: {unknown}", file=sys.stderr)
            return 1

    lines = [HEADER, "package com.barberia.feature.catalog.domain.model\n"]
    lines.append("/** Catálogo fijo de estilos con ícono: cortes (R-17) y barbas (R-18). El dueño elige de aquí los de cada servicio. */")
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
    lines.append("    /** R-17-b: nombres anteriores de un corte → su id (las citas guardadas siguen encontrando su ícono). */")
    lines.append("    val aliases: Map<String, String> = mapOf(")
    lines.extend(f"        {kstr(a)} to {kstr(i)}," for a, i in aliases.values())
    lines.append("    )\n")
    lines.append("    private val byId = all.associateBy { it.id }")
    lines.append("    private val byKey = all.associateBy { key(it.name) } + aliases.map { (old, id) -> key(old) to byId.getValue(id) }\n")
    lines.append("    /** R-17-b: sin acentos, sin mayúsculas y con un solo espacio entre palabras. */")
    lines.append("    private fun key(name: String) = java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)")
    lines.append("        .replace(Regex(\"\\\\p{M}+\"), \"\").lowercase().replace(Regex(\"\\\\s+\"), \" \")\n")
    lines.append("    fun byId(id: String): Haircut? = byId[id]\n")
    lines.append("    /** El servicio guarda el nombre del estilo; si coincide con un corte (o un nombre anterior, o su id), tiene ícono. */")
    lines.append("    fun byName(name: String): Haircut? = byKey[key(name)] ?: byId[name.trim()]\n")
    lines.append("    fun cutsOf(category: HaircutCategory): List<Haircut> = category.cutIds.mapNotNull(byId::get)")
    beard_ids = ", ".join(kstr(c["id"]) for c in beards["categories"])
    lines.append("\n    /** R-18: categorías de barba (van después de los cortes). */")
    lines.append(f"    val beardCategoryIds: Set<String> = linkedSetOf({beard_ids})\n")
    lines.append("    private val beardWords = listOf(\"barba\", \"bigote\", \"beard\", \"perfilado\")")
    lines.append("    private val hairWords = listOf(\"corte\", \"cabello\", \"pelo\", \"fade\", \"hair\", \"cut\")\n")
    lines.append("    /** STY-1: lo que no es corte ni barba (mascarilla, tinte, cejas…) no lleva estilos, salvo que diga «corte». */")
    lines.append("    private val noStyleWords = listOf(")
    lines.append("        \"mascarilla\", \"facial\", \"tinte\", \"color\", \"ceja\", \"afeitado\", \"diseño\", \"linea\", \"línea\",")
    lines.append("        \"exfolia\", \"masaje\", \"lavado\", \"tratamiento\", \"keratina\", \"decolora\", \"mechas\", \"depila\",")
    lines.append("        \"limpieza\", \"hidrata\", \"manicure\", \"pedicure\", \"mask\"")
    lines.append("    )\n")
    lines.append("    private fun isBeard(name: String) = beardWords.any { it in name }\n")
    lines.append("    /** ST-2: con barba y corte en el nombre (\"Corte y barba\") es un combo: ve los dos. */")
    lines.append("    private fun isCombo(name: String) = isBeard(name) && hairWords.any { it in name }\n")
    lines.append("    /** R-18 / ST-2: un corte solo ve cortes; una barba solo barbas (bigote primero si lo dice); un combo, ambos. */")
    lines.append("    fun categoriesFor(serviceName: String): List<HaircutCategory> {")
    lines.append("        val name = serviceName.lowercase()")
    lines.append("        if (hairWords.none { it in name } && noStyleWords.any { it in name }) return emptyList()")
    lines.append("        val (beard, hair) = categories.partition { it.id in beardCategoryIds }")
    lines.append("        if (isCombo(name)) return hair + beard")
    lines.append("        if (!isBeard(name)) return hair")
    lines.append("        return if (\"bigote\" in name) beard.sortedBy { if (it.id == \"bigote\") 0 else 1 } else beard")
    lines.append("    }\n")
    lines.append("    /** STY-1: el servicio deja elegir estilo (corte o barba); una mascarilla o un tinte no. */")
    lines.append("    fun offersStyles(serviceName: String): Boolean = categoriesFor(serviceName).isNotEmpty()\n")
    def klist(kind: str, ids: list) -> str:
        return f"{kind}(\n" + "".join(f"        {kstr(i)},\n" for i in ids) + "    )"

    lines.append(f"    val beardIds: Set<String> = {klist('setOf', [b['id'] for b in beards['beards']])}\n")
    lines.append("    /** ST-1: los más pedidos, en orden; se ven primero al elegir los estilos de un servicio. */")
    lines.append(f"    private val popularCuts = {klist('listOf', data['popular'])}")
    lines.append(f"    private val popularBeards = {klist('listOf', beards['popular'])}\n")
    lines.append("    fun featuredFor(serviceName: String): List<Haircut> {")
    lines.append("        val name = serviceName.lowercase()")
    lines.append("        val ids = when {")
    lines.append("            isCombo(name) -> popularCuts + popularBeards")
    lines.append("            isBeard(name) -> popularBeards")
    lines.append("            else -> popularCuts")
    lines.append("        }")
    lines.append("        return ids.mapNotNull(byId::get)")
    lines.append("    }")
    lines.append("}\n")
    lines.append("data class HaircutCategory(val id: String, val name: String, val cutIds: List<String>)\n")
    lines.append(
        "data class Haircut(val id: String, val name: String, val description: String, val length: String, val sides: String)"
    )
    DOMAIN.write_text("\n".join(lines) + "\n", encoding="utf-8")

    icons = [HEADER, "package com.barberia.core.designsystem.component\n", "import com.barberia.core.designsystem.icons.R\n"]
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
    print(f"{len(cuts)} estilos ({len(beards['beards'])} barbas) en {len(data['categories'])} categorías")
    return 0


if __name__ == "__main__":
    sys.exit(main())
