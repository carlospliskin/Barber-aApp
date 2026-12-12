// Generado por scripts/haircuts.py desde design/haircuts/haircut_catalog.json y
// design/beards/beard_catalog.json. No editar a mano.

package com.barberia.feature.catalog.domain.model

/** Catálogo fijo de estilos con ícono: cortes (R-17) y barbas (R-18). El dueño elige de aquí los de cada servicio. */
object Haircuts {
    val categories: List<HaircutCategory> = listOf(
        HaircutCategory(
            "fade",
            "Cortes Fade",
            listOf(
                "low_fade",
                "mid_fade",
                "high_fade",
                "skin_fade",
                "bald_fade",
                "zero_fade",
                "drop_fade",
                "burst_fade",
                "shadow_fade",
                "taper_fade",
                "temple_fade",
                "brooklyn_fade",
                "southside_fade",
                "razor_fade",
                "mid_skin_fade",
                "low_skin_fade",
                "high_skin_fade",
                "high_drop_fade",
                "low_drop_fade",
                "curved_fade"
            )
        ),
        HaircutCategory(
            "taper",
            "Cortes Taper",
            listOf(
                "low_taper",
                "mid_taper",
                "high_taper",
                "classic_taper",
                "temple_taper",
                "neck_taper",
                "tapered_neckline",
                "blowout_taper",
                "curly_taper",
                "afro_taper",
                "burst_taper",
                "modern_taper"
            )
        ),
        HaircutCategory(
            "clasicos",
            "Cortes clásicos",
            listOf(
                "crew_cut",
                "buzz_cut",
                "ivy_league",
                "french_crop",
                "caesar_cut",
                "regulation_cut",
                "butch_cut",
                "burr_cut",
                "induction_cut",
                "princeton_cut",
                "executive_contour",
                "side_part",
                "classic_scissor",
                "short_back_sides"
            )
        ),
        HaircutCategory(
            "undercut",
            "Cortes Undercut",
            listOf(
                "classic_undercut",
                "disconnected_undercut",
                "textured_undercut",
                "slick_back_undercut",
                "pompadour_undercut",
                "side_swept_undercut",
                "curly_undercut",
                "long_undercut",
                "fade_undercut"
            )
        ),
        HaircutCategory(
            "textura",
            "Cortes con textura",
            listOf(
                "textured_crop",
                "french_textured_crop",
                "messy_crop",
                "choppy_crop",
                "textured_fringe",
                "textured_quiff",
                "textured_spiky",
                "messy_haircut",
                "short_textured",
                "layered_crop"
            )
        ),
        HaircutCategory(
            "flequillo",
            "Cortes con flequillo",
            listOf(
                "french_fringe",
                "caesar_fringe",
                "korean_fringe",
                "curtain_fringe",
                "blunt_fringe",
                "textured_fringe",
                "side_swept_fringe",
                "angular_fringe",
                "curly_fringe",
                "messy_fringe",
                "micro_fringe",
                "long_fringe"
            )
        ),
        HaircutCategory(
            "volumen",
            "Cortes con volumen",
            listOf(
                "pompadour",
                "modern_pompadour",
                "classic_pompadour",
                "quiff",
                "modern_quiff",
                "brush_up",
                "slick_back",
                "comb_over",
                "side_swept",
                "blowout",
                "faux_hawk",
                "spiky_hair",
                "brushed_back"
            )
        ),
        HaircutCategory(
            "largos",
            "Medianos y largos",
            listOf(
                "wolf_cut",
                "shag_cut",
                "mullet",
                "modern_mullet",
                "classic_mullet",
                "butterfly_layers",
                "layered_haircut",
                "bro_flow",
                "middle_part",
                "curtains",
                "surfer_hair",
                "long_shag",
                "shoulder_length",
                "hockey_flow",
                "long_slick_back"
            )
        ),
        HaircutCategory(
            "rizado",
            "Cabello rizado",
            listOf(
                "curly_fade",
                "curly_taper",
                "curly_undercut",
                "curly_crop",
                "curly_fringe",
                "curly_mullet",
                "curly_mohawk",
                "afro",
                "low_afro_fade",
                "high_afro_fade",
                "tapered_afro",
                "sponge_curls",
                "twist_out",
                "short_curly",
                "medium_curly_layers"
            )
        ),
        HaircutCategory(
            "ondulado",
            "Cabello ondulado",
            listOf(
                "wavy_crop",
                "wavy_quiff",
                "wavy_fringe",
                "wavy_side_part",
                "wavy_slick_back",
                "wavy_bro_flow",
                "wavy_mullet",
                "wavy_shag",
                "wavy_taper",
                "messy_waves"
            )
        ),
        HaircutCategory(
            "urbanos",
            "Urbanos y modernos",
            listOf(
                "edgar_cut",
                "takuache_cut",
                "mexican_edgar",
                "fluffy_hair",
                "two_block",
                "kpop_haircut",
                "korean_two_block",
                "modern_mohawk",
                "burst_fade_mohawk",
                "faux_hawk_fade",
                "v_shaped",
                "freestyle_haircut",
                "design_fade",
                "hard_part",
                "lightning_bolt"
            )
        ),
        HaircutCategory(
            "geometricos",
            "Geométricos y especiales",
            listOf(
                "bowl_cut",
                "mushroom_cut",
                "flat_top",
                "high_top_fade",
                "asymmetrical",
                "geometric_crop",
                "angular_cut",
                "disconnected_crop",
                "line_up_cut",
                "military_flat_top"
            )
        ),
        HaircutCategory(
            "maquina",
            "Máquina",
            listOf(
                "number_0",
                "number_1",
                "number_2",
                "number_3",
                "number_4",
                "number_5",
                "number_6",
                "number_7",
                "number_8",
                "skinhead"
            )
        ),
        HaircutCategory(
            "completa",
            "Barba completa",
            listOf(
                "full_beard",
                "short_boxed",
                "boxed_beard",
                "corporate_beard",
                "garibaldi",
                "verdi",
                "ducktail",
                "bandholz",
                "long_beard",
                "beard_fade",
                "hollywoodian"
            )
        ),
        HaircutCategory(
            "corta",
            "Barba corta, candado y contornos",
            listOf(
                "light_stubble",
                "heavy_stubble",
                "designer_stubble",
                "goatee",
                "extended_goatee",
                "circle_beard",
                "van_dyke",
                "balbo",
                "anchor",
                "soul_patch",
                "chin_strap",
                "chin_curtain",
                "mutton_chops",
                "friendly_mutton"
            )
        ),
        HaircutCategory(
            "bigote",
            "Bigotes",
            listOf(
                "chevron",
                "handlebar",
                "horseshoe",
                "pencil",
                "walrus",
                "fu_manchu",
                "english"
            )
        )
    )

    val all: List<Haircut> = listOf(
        Haircut(
            "low_fade",
            "Low Fade",
            "Empieza abajo, cerca de la oreja y la nuca. Discreto: a los lados se sigue viendo cabello.",
            "Corto",
            "Fade bajo"
        ),
        Haircut(
            "mid_fade",
            "Mid Fade",
            "Empieza a media altura, entre la oreja y la sien. El punto medio y de los más pedidos.",
            "Corto",
            "Fade medio"
        ),
        Haircut(
            "high_fade",
            "High Fade",
            "Empieza arriba, a la altura de la sien. Lados muy cortos y mucho contraste.",
            "Corto",
            "Fade alto"
        ),
        Haircut(
            "skin_fade",
            "Skin Fade",
            "El desvanecido termina rasurado a piel: abajo no queda rastro de cabello.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "bald_fade",
            "Bald Fade",
            "Llega a piel en muy poco espacio y desde arriba. Look muy limpio y de alto contraste.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "zero_fade",
            "Zero Fade",
            "Termina con máquina #0: muy pegado, pero queda una sombra mínima de cabello.",
            "Corto",
            "Fade #0"
        ),
        Haircut(
            "drop_fade",
            "Drop Fade",
            "La línea del fade baja por detrás de la oreja hacia la nuca, formando una curva.",
            "Corto",
            "Fade curvo"
        ),
        Haircut(
            "burst_fade",
            "Burst Fade",
            "Se desvanece en semicírculo alrededor de la oreja; la nuca conserva cabello.",
            "Corto",
            "Alrededor de la oreja"
        ),
        Haircut(
            "shadow_fade",
            "Shadow Fade",
            "Nunca llega a piel: abajo queda una sombra de cabello. Más suave y natural.",
            "Corto",
            "Fade sombra"
        ),
        Haircut(
            "taper_fade",
            "Taper Fade",
            "Solo se rebaja en patillas y nuca; los lados quedan con cabello. El más conservador.",
            "Corto",
            "Taper"
        ),
        Haircut(
            "temple_fade",
            "Temple Fade",
            "Se desvanece solo en las sienes, junto a la patilla. El resto queda igual.",
            "Corto",
            "Sienes"
        ),
        Haircut(
            "brooklyn_fade",
            "Brooklyn Fade",
            "Fade en las sienes con el contorno de la frente marcado (line up) y la nuca rebajada.",
            "Corto",
            "Sienes + nuca"
        ),
        Haircut(
            "southside_fade",
            "Southside Fade",
            "Los lados llevan fade alto, pero la nuca se deja con cabello.",
            "Corto",
            "Fade alto"
        ),
        Haircut(
            "razor_fade",
            "Razor Fade",
            "Se termina con navaja: piel totalmente lisa y bordes muy definidos.",
            "Corto",
            "Navaja"
        ),
        Haircut(
            "mid_skin_fade",
            "Mid Skin Fade",
            "Fade a media altura que termina en piel. El más versátil de los skin fade.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "low_skin_fade",
            "Low Skin Fade",
            "Fade bajo que termina en piel. Limpio sin perder mucho cabello a los lados.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "high_skin_fade",
            "High Skin Fade",
            "Fade alto que termina en piel. Lados casi rasurados y arriba destaca.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "high_drop_fade",
            "High Drop Fade",
            "Drop fade que empieza alto: la caída detrás de la oreja se nota mucho.",
            "Corto",
            "Fade curvo"
        ),
        Haircut(
            "low_drop_fade",
            "Low Drop Fade",
            "Drop fade que empieza bajo: la caída detrás de la oreja es sutil.",
            "Corto",
            "Fade curvo"
        ),
        Haircut(
            "curved_fade",
            "Curved Fade",
            "La línea forma un arco suave sobre la oreja, sin esquinas.",
            "Corto",
            "Fade en arco"
        ),
        Haircut(
            "low_taper",
            "Low Taper",
            "Rebaje suave solo en la parte más baja: patilla y nuca. Casi no se nota.",
            "Corto",
            "Taper bajo"
        ),
        Haircut(
            "mid_taper",
            "Mid Taper",
            "El rebaje sube un poco más, hasta la mitad de la oreja. Equilibrado y limpio.",
            "Corto",
            "Taper medio"
        ),
        Haircut(
            "high_taper",
            "High Taper",
            "El rebaje sube por encima de la oreja, pero sin llegar a piel.",
            "Corto",
            "Taper alto"
        ),
        Haircut(
            "classic_taper",
            "Classic Taper",
            "Taper tradicional con raya al lado y arriba peinado. El corte de oficina.",
            "Corto",
            "Taper"
        ),
        Haircut(
            "temple_taper",
            "Temple Taper",
            "Rebaje suave solo en las sienes, sin llegar a piel.",
            "Corto",
            "Sienes"
        ),
        Haircut(
            "neck_taper",
            "Neck Taper",
            "Solo se rebaja la nuca, de abajo hacia arriba. Los lados quedan igual.",
            "Corto",
            "Nuca"
        ),
        Haircut(
            "tapered_neckline",
            "Tapered Neckline",
            "La nuca se deja degradada en vez de cortada en línea recta. Crece más natural.",
            "Corto",
            "Nuca degradada"
        ),
        Haircut(
            "blowout_taper",
            "Blowout Taper",
            "Taper en los lados y arriba con volumen secado hacia arriba y atrás.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "curly_taper",
            "Curly Taper",
            "Rizos con volumen arriba y taper limpio en patillas y nuca.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "afro_taper",
            "Afro Taper",
            "Afro redondo arriba con taper en patillas y nuca para definir la forma.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "burst_taper",
            "Burst Taper",
            "Rebaje en semicírculo alrededor de la oreja, más suave que el burst fade.",
            "Corto",
            "Alrededor de la oreja"
        ),
        Haircut(
            "modern_taper",
            "Modern Taper",
            "Taper medio con arriba texturizado y despeinado. Actual y fácil de peinar.",
            "Corto",
            "Taper"
        ),
        Haircut(
            "crew_cut",
            "Crew Cut",
            "Arriba corto, un poco más largo al frente, y lados más cortos. Clásico militar.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "buzz_cut",
            "Buzz Cut",
            "Todo con máquina a la misma medida, corto y parejo.",
            "Muy corto",
            "Máquina"
        ),
        Haircut(
            "ivy_league",
            "Ivy League",
            "Crew cut más largo arriba para poder peinarlo de lado con raya.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "french_crop",
            "French Crop",
            "Arriba corto peinado hacia adelante con flequillo recto y corto.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "caesar_cut",
            "Caesar Cut",
            "Todo corto y parejo con un flequillo horizontal muy corto al frente.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "regulation_cut",
            "Regulation Cut",
            "Versión más larga del crew cut, con raya y lados cortos. Formal.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "butch_cut",
            "Butch Cut",
            "Todo con máquina pareja, un poco más largo que el buzz cut.",
            "Muy corto",
            "Máquina"
        ),
        Haircut(
            "burr_cut",
            "Burr Cut",
            "Máquina muy corta en toda la cabeza; casi se ve la piel.",
            "Muy corto",
            "Máquina"
        ),
        Haircut(
            "induction_cut",
            "Induction Cut",
            "El más corto con máquina sin llegar a navaja. Al ras.",
            "Muy corto",
            "Máquina"
        ),
        Haircut(
            "princeton_cut",
            "Princeton Cut",
            "Como el Ivy League, con un poco más de largo arriba para peinar.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "executive_contour",
            "Executive Contour",
            "Raya al lado, arriba peinado hacia atrás y lados rebajados con taper. Pulido.",
            "Corto",
            "Taper"
        ),
        Haircut(
            "side_part",
            "Side Part",
            "Raya marcada a un lado y el cabello peinado hacia el otro.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "classic_scissor",
            "Classic Scissor Cut",
            "Todo cortado con tijera: lados cortos pero sin máquina, acabado natural.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "short_back_sides",
            "Short Back and Sides",
            "Atrás y lados cortos, arriba un poco más largo. El clásico británico.",
            "Corto",
            "Cortos"
        ),
        Haircut(
            "classic_undercut",
            "Classic Undercut",
            "Arriba largo y lados rapados parejos con un corte marcado, sin transición.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "disconnected_undercut",
            "Disconnected Undercut",
            "Arriba y lados no se conectan: el largo de arriba cae sobre los lados rapados.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "textured_undercut",
            "Textured Undercut",
            "Undercut con la parte de arriba texturizada y despeinada.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "slick_back_undercut",
            "Slick Back Undercut",
            "Arriba peinado hacia atrás con gel o pomada y lados rapados.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "pompadour_undercut",
            "Pompadour Undercut",
            "Copete alto al frente y lados rapados. Mucho contraste.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "side_swept_undercut",
            "Side Swept Undercut",
            "Arriba peinado de lado cayendo hacia la frente, lados rapados.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "curly_undercut",
            "Curly Undercut",
            "Rizos sueltos arriba y lados rapados que los resaltan.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "long_undercut",
            "Long Undercut",
            "Arriba muy largo, que se puede recoger o dejar caer; lados rapados.",
            "Largo",
            "Undercut"
        ),
        Haircut(
            "fade_undercut",
            "Fade Undercut",
            "Undercut con los lados en fade en vez de rapado parejo.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "textured_crop",
            "Textured Crop",
            "Arriba corto con puntas irregulares hacia adelante y flequillo corto.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "french_textured_crop",
            "French Textured Crop",
            "French crop con flequillo más largo y textura en todo lo de arriba.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "messy_crop",
            "Messy Crop",
            "Crop despeinado a propósito, con mechones en distintas direcciones.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "choppy_crop",
            "Choppy Crop",
            "Crop con cortes marcados y puntas muy disparejas.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "textured_fringe",
            "Textured Fringe",
            "Flequillo con textura cayendo a la frente y lados rebajados.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "textured_quiff",
            "Textured Quiff",
            "Frente levantado hacia arriba con acabado despeinado.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "textured_spiky",
            "Textured Spiky Hair",
            "Puntas levantadas en picos con textura.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "messy_haircut",
            "Messy Haircut",
            "Largo medio despeinado y relajado, sin forma rígida.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "short_textured",
            "Short Textured Cut",
            "Corto con textura ligera; se peina con los dedos.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "layered_crop",
            "Layered Crop",
            "Crop por capas, más volumen arriba y flequillo suave.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "french_fringe",
            "French Fringe",
            "Flequillo recto y corto al frente, típico del french crop.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "caesar_fringe",
            "Caesar Fringe",
            "Flequillo horizontal muy corto, pegado a la frente.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "korean_fringe",
            "Korean Fringe",
            "Flequillo largo y suave que cubre la frente, con volumen redondeado.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "curtain_fringe",
            "Curtain Fringe",
            "Flequillo abierto al centro que cae a los lados, como cortinas.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "blunt_fringe",
            "Blunt Fringe",
            "Flequillo cortado en línea recta, de un solo nivel.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "side_swept_fringe",
            "Side Swept Fringe",
            "Flequillo peinado en diagonal hacia un lado de la frente.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "angular_fringe",
            "Angular Fringe",
            "Flequillo cortado en ángulo, más largo de un lado.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "curly_fringe",
            "Curly Fringe",
            "Rizos que caen al frente formando flequillo, lados rebajados.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "messy_fringe",
            "Messy Fringe",
            "Flequillo despeinado con mechones sueltos.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "micro_fringe",
            "Micro Fringe",
            "Flequillo muy corto, bien arriba de las cejas.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "long_fringe",
            "Long Fringe",
            "Flequillo largo que llega a las cejas o más abajo.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "pompadour",
            "Pompadour",
            "Gran copete al frente peinado hacia arriba y atrás.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "modern_pompadour",
            "Modern Pompadour",
            "Copete con lados en fade y acabado más natural.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "classic_pompadour",
            "Classic Pompadour",
            "Copete alto y brillante con lados peinados, al estilo de los 50.",
            "Medio",
            "Peinados"
        ),
        Haircut(
            "quiff",
            "Quiff",
            "El frente se levanta hacia arriba y un poco hacia atrás.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "modern_quiff",
            "Modern Quiff",
            "Quiff con lados en fade y textura arriba.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "brush_up",
            "Brush Up",
            "Todo el frente cepillado hacia arriba.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "slick_back",
            "Slick Back",
            "Todo peinado hacia atrás, liso y con brillo.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "comb_over",
            "Comb Over",
            "Peinado de lado desde la raya, cruzando la parte de arriba.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "side_swept",
            "Side Swept",
            "Cabello peinado hacia un lado con caída natural.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "blowout",
            "Blowout",
            "Volumen secado con secadora hacia arriba y atrás.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "faux_hawk",
            "Faux Hawk",
            "El cabello se junta al centro en una cresta, sin rapar los lados.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "spiky_hair",
            "Spiky Hair",
            "Picos levantados con gel o cera por toda la parte de arriba.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "brushed_back",
            "Brushed Back",
            "Peinado hacia atrás pero con volumen y sin efecto mojado.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "wolf_cut",
            "Wolf Cut",
            "Capas desfiladas con volumen arriba y largo atrás. Entre mullet y shag.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "shag_cut",
            "Shag Cut",
            "Muchas capas desfiladas y despeinadas en todo el cabello.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "mullet",
            "Mullet",
            "Corto al frente y a los lados, largo atrás.",
            "Largo atrás",
            "Cortos"
        ),
        Haircut(
            "modern_mullet",
            "Modern Mullet",
            "Mullet con lados en fade y arriba con textura.",
            "Largo atrás",
            "Fade"
        ),
        Haircut(
            "classic_mullet",
            "Classic Mullet",
            "El mullet de los 80: frente corto y mucho largo atrás.",
            "Largo atrás",
            "Cortos"
        ),
        Haircut(
            "butterfly_layers",
            "Butterfly Layers",
            "Capas cortas al frente y largas atrás que dan mucho movimiento.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "layered_haircut",
            "Layered Haircut",
            "Corte por capas para quitar peso y dar movimiento.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "bro_flow",
            "Bro Flow",
            "Largo medio peinado hacia atrás, cae detrás de las orejas.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "middle_part",
            "Middle Part",
            "Raya en medio con el cabello cayendo a los dos lados.",
            "Medio",
            "Largo"
        ),
        Haircut(
            "curtains",
            "Curtains",
            "Raya en medio con flequillo largo tipo cortina enmarcando la cara.",
            "Medio",
            "Largo"
        ),
        Haircut(
            "surfer_hair",
            "Surfer Hair",
            "Largo, ondulado y despeinado, como secado al sol.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "long_shag",
            "Long Shag",
            "Shag con más largo: capas hasta los hombros.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "shoulder_length",
            "Shoulder Length Cut",
            "Cabello parejo hasta los hombros.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "hockey_flow",
            "Hockey Flow",
            "Largo peinado hacia atrás con las puntas volteadas hacia afuera en la nuca.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "long_slick_back",
            "Long Slick Back",
            "Cabello largo peinado completamente hacia atrás, liso.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "curly_fade",
            "Curly Fade",
            "Rizos con volumen arriba y fade en los lados.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "curly_crop",
            "Curly Crop",
            "Rizos cortos arriba cayendo al frente, lados rebajados.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "curly_mullet",
            "Curly Mullet",
            "Mullet con rizos: corto al frente y rizos largos atrás.",
            "Largo atrás",
            "Fade"
        ),
        Haircut(
            "curly_mohawk",
            "Curly Mohawk",
            "Franja de rizos al centro con los lados rapados.",
            "Medio",
            "Rapado"
        ),
        Haircut(
            "afro",
            "Afro",
            "Rizos naturales con forma redonda y mucho volumen.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "low_afro_fade",
            "Low Afro Fade",
            "Afro arriba con fade bajo cerca de la oreja y la nuca.",
            "Medio",
            "Fade bajo"
        ),
        Haircut(
            "high_afro_fade",
            "High Afro Fade",
            "Afro arriba con fade alto; mucho contraste.",
            "Medio",
            "Fade alto"
        ),
        Haircut(
            "tapered_afro",
            "Tapered Afro",
            "Afro que se va haciendo más corto hacia los lados y la nuca.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "sponge_curls",
            "Sponge Curls",
            "Pequeños rizos o twists formados con esponja arriba.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "twist_out",
            "Twist Out",
            "Rizos definidos después de soltar trenzas o twists. Más volumen.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "short_curly",
            "Short Curly Cut",
            "Rizos cortos y parejos en toda la cabeza.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "medium_curly_layers",
            "Medium Curly Layers",
            "Rizos de largo medio en capas para controlar el volumen.",
            "Medio",
            "Capas"
        ),
        Haircut(
            "wavy_crop",
            "Wavy Crop",
            "Crop corto aprovechando la onda natural al frente.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "wavy_quiff",
            "Wavy Quiff",
            "Quiff con ondas: frente levantado con movimiento.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "wavy_fringe",
            "Wavy Fringe",
            "Flequillo ondulado cayendo a la frente.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "wavy_side_part",
            "Wavy Side Part",
            "Raya al lado con ondas peinadas hacia el otro lado.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "wavy_slick_back",
            "Wavy Slick Back",
            "Peinado hacia atrás dejando ver la onda.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "wavy_bro_flow",
            "Wavy Bro Flow",
            "Bro flow con ondas, cae suelto detrás de las orejas.",
            "Largo",
            "Largo"
        ),
        Haircut(
            "wavy_mullet",
            "Wavy Mullet",
            "Mullet con ondas en la parte larga de atrás.",
            "Largo atrás",
            "Fade"
        ),
        Haircut(
            "wavy_shag",
            "Wavy Shag",
            "Shag desfilado con ondas por todas partes.",
            "Largo",
            "Capas"
        ),
        Haircut(
            "wavy_taper",
            "Wavy Taper",
            "Ondas arriba con taper limpio en patillas y nuca.",
            "Medio",
            "Taper"
        ),
        Haircut(
            "messy_waves",
            "Messy Waves",
            "Ondas sueltas y despeinadas, sin forma rígida.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "edgar_cut",
            "Edgar Cut",
            "Flequillo recto y alto en línea perfecta, lados con fade alto a piel.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "takuache_cut",
            "Takuache Cut",
            "Variante del Edgar con arriba esponjado o rizado y fade alto.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "mexican_edgar",
            "Mexican Edgar",
            "Edgar con flequillo recto, lados a piel y contorno muy marcado.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "fluffy_hair",
            "Fluffy Hair",
            "Arriba suelto y esponjado con mucho volumen ligero.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "two_block",
            "Two Block",
            "Arriba largo que cae sobre lados rapados parejos. Muy coreano.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "kpop_haircut",
            "K-Pop Haircut",
            "Flequillo suave y largo con volumen arriba, estilo idol.",
            "Medio",
            "Tijera"
        ),
        Haircut(
            "korean_two_block",
            "Korean Two Block",
            "Two block con flequillo de cortina abierto al centro.",
            "Medio",
            "Undercut"
        ),
        Haircut(
            "modern_mohawk",
            "Modern Mohawk",
            "Franja ancha arriba con textura y lados en fade.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "burst_fade_mohawk",
            "Burst Fade Mohawk",
            "Mohicano con burst fade alrededor de la oreja; la nuca conserva cabello.",
            "Medio",
            "Alrededor de la oreja"
        ),
        Haircut(
            "faux_hawk_fade",
            "Faux Hawk Fade",
            "Faux hawk con los lados en fade.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "v_shaped",
            "V-Shaped Haircut",
            "Atrás el cabello termina en forma de V en la nuca.",
            "Medio",
            "Rebajado"
        ),
        Haircut(
            "freestyle_haircut",
            "Freestyle Haircut",
            "Corte con diseños libres hechos con navaja en los lados.",
            "Corto",
            "Fade + diseño"
        ),
        Haircut(
            "design_fade",
            "Design Fade",
            "Fade con líneas o figuras rasuradas en los lados.",
            "Corto",
            "Fade + diseño"
        ),
        Haircut(
            "hard_part",
            "Hard Part",
            "Raya rasurada con navaja que marca la separación.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "lightning_bolt",
            "Lightning Bolt Design",
            "Rayo rasurado en el lado de la cabeza.",
            "Corto",
            "Fade + diseño"
        ),
        Haircut(
            "bowl_cut",
            "Bowl Cut",
            "Forma de tazón: el cabello termina parejo alrededor de la cabeza.",
            "Medio",
            "Rapado abajo"
        ),
        Haircut(
            "mushroom_cut",
            "Mushroom Cut",
            "Como el bowl pero con más volumen redondo, como hongo.",
            "Medio",
            "Rapado abajo"
        ),
        Haircut(
            "flat_top",
            "Flat Top",
            "Arriba parado y cortado plano, como mesa.",
            "Corto",
            "Rebajado"
        ),
        Haircut(
            "high_top_fade",
            "High Top Fade",
            "Arriba muy alto y plano con fade en los lados.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "asymmetrical",
            "Asymmetrical Cut",
            "Un lado más largo que el otro, a propósito.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "geometric_crop",
            "Geometric Crop",
            "Crop con líneas rectas y esquinas marcadas.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "angular_cut",
            "Angular Cut",
            "Cortes en ángulo que dan una silueta afilada.",
            "Medio",
            "Fade"
        ),
        Haircut(
            "disconnected_crop",
            "Disconnected Crop",
            "Crop arriba que no se conecta con los lados rapados.",
            "Corto",
            "Undercut"
        ),
        Haircut(
            "line_up_cut",
            "Line Up Cut",
            "Contorno de frente, patillas y nuca marcado con navaja.",
            "Corto",
            "Fade"
        ),
        Haircut(
            "military_flat_top",
            "Military Flat Top",
            "Flat top corto con los lados casi rapados.",
            "Corto",
            "Fade a piel"
        ),
        Haircut(
            "number_0",
            "Number 0 Haircut",
            "Toda la cabeza con máquina del #0 (aprox. 1.5 mm).",
            "Muy corto",
            "Máquina #0"
        ),
        Haircut(
            "number_1",
            "Number 1 Haircut",
            "Toda la cabeza con máquina del #1 (aprox. 3 mm).",
            "Muy corto",
            "Máquina #1"
        ),
        Haircut(
            "number_2",
            "Number 2 Haircut",
            "Toda la cabeza con máquina del #2 (aprox. 6 mm).",
            "Muy corto",
            "Máquina #2"
        ),
        Haircut(
            "number_3",
            "Number 3 Haircut",
            "Toda la cabeza con máquina del #3 (aprox. 10 mm).",
            "Muy corto",
            "Máquina #3"
        ),
        Haircut(
            "number_4",
            "Number 4 Haircut",
            "Toda la cabeza con máquina del #4 (aprox. 13 mm).",
            "Corto",
            "Máquina #4"
        ),
        Haircut(
            "number_5",
            "Number 5 Haircut",
            "Toda la cabeza con máquina del #5 (aprox. 16 mm).",
            "Corto",
            "Máquina #5"
        ),
        Haircut(
            "number_6",
            "Number 6 Haircut",
            "Toda la cabeza con máquina del #6 (aprox. 19 mm).",
            "Corto",
            "Máquina #6"
        ),
        Haircut(
            "number_7",
            "Number 7 Haircut",
            "Toda la cabeza con máquina del #7 (aprox. 22 mm).",
            "Corto",
            "Máquina #7"
        ),
        Haircut(
            "number_8",
            "Number 8 Haircut",
            "Toda la cabeza con máquina del #8 (aprox. 25 mm).",
            "Corto",
            "Máquina #8"
        ),
        Haircut(
            "skinhead",
            "Skinhead Cut",
            "Rapado total con navaja o máquina sin guía.",
            "Rapado",
            "Rapado"
        ),
        Haircut(
            "full_beard",
            "Full Beard",
            "Barba completa y pareja: mejillas, mandíbula, barbilla y bigote unidos.",
            "Media",
            "Completa"
        ),
        Haircut(
            "short_boxed",
            "Short Boxed Beard",
            "Barba completa recortada corta, con mejillas y cuello bien definidos.",
            "Corta",
            "Completa"
        ),
        Haircut(
            "boxed_beard",
            "Boxed Beard",
            "Barba completa de largo medio con forma cuadrada y contornos limpios.",
            "Media",
            "Completa"
        ),
        Haircut(
            "corporate_beard",
            "Corporate Beard",
            "Barba corta y muy pareja, pensada para verse formal.",
            "Corta",
            "Completa"
        ),
        Haircut(
            "garibaldi",
            "Garibaldi",
            "Barba ancha y redondeada abajo, con bigote integrado. Más natural.",
            "Larga",
            "Completa"
        ),
        Haircut(
            "verdi",
            "Verdi",
            "Barba redondeada no muy larga con bigote marcado y separado.",
            "Media",
            "Completa"
        ),
        Haircut(
            "ducktail",
            "Ducktail",
            "Barba completa que termina en punta en la barbilla, como cola de pato.",
            "Larga",
            "Completa"
        ),
        Haircut(
            "bandholz",
            "Bandholz",
            "Barba larga, tupida y sin recortar mucho, con bigote unido.",
            "Larga",
            "Completa"
        ),
        Haircut(
            "long_beard",
            "Long Beard",
            "Barba muy larga que baja del cuello, al estilo vikingo.",
            "Muy larga",
            "Completa"
        ),
        Haircut(
            "beard_fade",
            "Beard Fade",
            "Barba completa que se desvanece hacia las patillas para unirse con el fade del cabello.",
            "Media",
            "Completa + fade"
        ),
        Haircut(
            "hollywoodian",
            "Hollywoodian",
            "Barba en mandíbula y barbilla con bigote, pero sin patillas.",
            "Media",
            "Sin patillas"
        ),
        Haircut(
            "light_stubble",
            "Light Stubble",
            "Barba de 1 a 3 días, apenas una sombra en la cara.",
            "Muy corta",
            "Completa"
        ),
        Haircut(
            "heavy_stubble",
            "Heavy Stubble",
            "Barba de una semana aprox.: se nota pareja pero sigue corta.",
            "Corta",
            "Completa"
        ),
        Haircut(
            "designer_stubble",
            "Designer Stubble",
            "Barba de pocos días con mejillas y cuello perfilados.",
            "Corta",
            "Perfilada"
        ),
        Haircut(
            "goatee",
            "Goatee",
            "Solo la barbilla, sin bigote ni mejillas.",
            "Corta",
            "Barbilla"
        ),
        Haircut(
            "extended_goatee",
            "Extended Goatee",
            "Candado más ancho y largo, con el bigote unido.",
            "Media",
            "Barbilla + bigote"
        ),
        Haircut(
            "circle_beard",
            "Circle Beard (Candado)",
            "Bigote y barbilla unidos alrededor de la boca. En México: candado.",
            "Corta",
            "Alrededor de la boca"
        ),
        Haircut(
            "van_dyke",
            "Van Dyke",
            "Bigote separado y barbilla en punta, sin mejillas.",
            "Media",
            "Barbilla + bigote"
        ),
        Haircut(
            "balbo",
            "Balbo",
            "Bigote suelto y barba en la barbilla que se abre un poco por la mandíbula.",
            "Corta",
            "Barbilla + bigote"
        ),
        Haircut(
            "anchor",
            "Anchor",
            "Bigote delgado y barba en forma de ancla en la barbilla.",
            "Corta",
            "Barbilla + bigote"
        ),
        Haircut(
            "soul_patch",
            "Soul Patch",
            "Solo un pequeño parche abajo del labio inferior.",
            "Muy corta",
            "Bajo el labio"
        ),
        Haircut(
            "chin_strap",
            "Chin Strap",
            "Línea delgada que sigue la mandíbula de oreja a oreja, sin bigote.",
            "Corta",
            "Mandíbula"
        ),
        Haircut(
            "chin_curtain",
            "Chin Curtain",
            "Franja más ancha por la mandíbula y barbilla, sin bigote.",
            "Media",
            "Mandíbula"
        ),
        Haircut(
            "mutton_chops",
            "Mutton Chops",
            "Patillas anchas que bajan por las mejillas; barbilla rasurada.",
            "Media",
            "Patillas"
        ),
        Haircut(
            "friendly_mutton",
            "Friendly Mutton Chops",
            "Mutton chops unidas por el bigote; solo la barbilla va rasurada.",
            "Media",
            "Patillas + bigote"
        ),
        Haircut(
            "chevron",
            "Chevron",
            "Bigote grueso y ancho que cubre el labio superior.",
            "Media",
            "Bigote"
        ),
        Haircut(
            "handlebar",
            "Handlebar",
            "Bigote con las puntas largas y curvadas hacia arriba.",
            "Larga",
            "Bigote"
        ),
        Haircut(
            "horseshoe",
            "Horseshoe",
            "Bigote que baja en líneas rectas por los lados de la boca, como herradura.",
            "Media",
            "Bigote"
        ),
        Haircut(
            "pencil",
            "Pencil",
            "Bigote muy delgado, como una línea sobre el labio.",
            "Muy corta",
            "Bigote"
        ),
        Haircut(
            "walrus",
            "Walrus",
            "Bigote grande y tupido que cae sobre la boca.",
            "Larga",
            "Bigote"
        ),
        Haircut(
            "fu_manchu",
            "Fu Manchu",
            "Bigote delgado con puntas largas que caen más abajo de la barbilla.",
            "Larga",
            "Bigote"
        ),
        Haircut(
            "english",
            "English",
            "Bigote delgado y largo hacia los lados, con puntas rectas.",
            "Media",
            "Bigote"
        )
    )

    /** R-17-b: nombres anteriores de un corte → su id (las citas guardadas siguen encontrando su ícono). */
    val aliases: Map<String, String> = mapOf()

    private val byId = all.associateBy { it.id }
    private val byKey = all.associateBy { key(it.name) } + aliases.map { (old, id) -> key(old) to byId.getValue(id) }

    /** R-17-b: sin acentos, sin mayúsculas y con un solo espacio entre palabras. */
    private fun key(name: String) = java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("\\s+"), " ")

    fun byId(id: String): Haircut? = byId[id]

    /** El servicio guarda el nombre del estilo; si coincide con un corte (o un nombre anterior, o su id), tiene ícono. */
    fun byName(name: String): Haircut? = byKey[key(name)] ?: byId[name.trim()]

    fun cutsOf(category: HaircutCategory): List<Haircut> = category.cutIds.mapNotNull(byId::get)

    /** R-18: categorías de barba (van después de los cortes). */
    val beardCategoryIds: Set<String> = linkedSetOf("completa", "corta", "bigote")

    private val beardWords = listOf("barba", "bigote", "beard", "perfilado")
    private val hairWords = listOf("corte", "cabello", "pelo", "fade", "hair", "cut")

    /** STY-1: lo que no es corte ni barba (mascarilla, tinte, cejas…) no lleva estilos, salvo que diga «corte». */
    private val noStyleWords = listOf(
        "mascarilla", "facial", "tinte", "color", "ceja", "afeitado", "diseño", "linea", "línea",
        "exfolia", "masaje", "lavado", "tratamiento", "keratina", "decolora", "mechas", "depila",
        "limpieza", "hidrata", "manicure", "pedicure", "mask"
    )

    private fun isBeard(name: String) = beardWords.any { it in name }

    /** ST-2: con barba y corte en el nombre ("Corte y barba") es un combo: ve los dos. */
    private fun isCombo(name: String) = isBeard(name) && hairWords.any { it in name }

    /** R-18 / ST-2: un corte solo ve cortes; una barba solo barbas (bigote primero si lo dice); un combo, ambos. */
    fun categoriesFor(serviceName: String): List<HaircutCategory> {
        val name = serviceName.lowercase()
        if (hairWords.none { it in name } && noStyleWords.any { it in name }) return emptyList()
        val (beard, hair) = categories.partition { it.id in beardCategoryIds }
        if (isCombo(name)) return hair + beard
        if (!isBeard(name)) return hair
        return if ("bigote" in name) beard.sortedBy { if (it.id == "bigote") 0 else 1 } else beard
    }

    /** STY-1: el servicio deja elegir estilo (corte o barba); una mascarilla o un tinte no. */
    fun offersStyles(serviceName: String): Boolean = categoriesFor(serviceName).isNotEmpty()

    val beardIds: Set<String> = setOf(
        "full_beard",
        "short_boxed",
        "boxed_beard",
        "corporate_beard",
        "garibaldi",
        "verdi",
        "ducktail",
        "bandholz",
        "long_beard",
        "beard_fade",
        "hollywoodian",
        "light_stubble",
        "heavy_stubble",
        "designer_stubble",
        "goatee",
        "extended_goatee",
        "circle_beard",
        "van_dyke",
        "balbo",
        "anchor",
        "soul_patch",
        "chin_strap",
        "chin_curtain",
        "mutton_chops",
        "friendly_mutton",
        "chevron",
        "handlebar",
        "horseshoe",
        "pencil",
        "walrus",
        "fu_manchu",
        "english"
    )

    /** ST-1: los más pedidos, en orden; se ven primero al elegir los estilos de un servicio. */
    private val popularCuts = listOf(
        "low_fade",
        "mid_fade",
        "high_fade",
        "taper_fade",
        "skin_fade",
        "burst_fade",
        "classic_scissor",
        "crew_cut",
        "buzz_cut",
        "side_part",
        "french_crop",
        "textured_crop",
        "mexican_edgar",
        "takuache_cut",
        "modern_mullet",
        "pompadour"
    )
    private val popularBeards = listOf(
        "full_beard",
        "short_boxed",
        "designer_stubble",
        "goatee",
        "van_dyke",
        "beard_fade",
        "circle_beard",
        "corporate_beard"
    )

    fun featuredFor(serviceName: String): List<Haircut> {
        val name = serviceName.lowercase()
        val ids = when {
            isCombo(name) -> popularCuts + popularBeards
            isBeard(name) -> popularBeards
            else -> popularCuts
        }
        return ids.mapNotNull(byId::get)
    }
}

data class HaircutCategory(val id: String, val name: String, val cutIds: List<String>)

data class Haircut(val id: String, val name: String, val description: String, val length: String, val sides: String)
