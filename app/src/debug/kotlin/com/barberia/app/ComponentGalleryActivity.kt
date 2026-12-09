package com.barberia.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.barberia.core.designsystem.gallery.ComponentGallery

/**
 * R-3: pantalla escondida con todos los componentes en los 6 temas. Solo existe en debug y no tiene ícono:
 * `adb shell am start -n com.barberiashop.app.debug/com.barberia.app.ComponentGalleryActivity`.
 */
class ComponentGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ComponentGallery() }
    }
}
