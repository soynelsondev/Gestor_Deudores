package com.example.gestor_deudores

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ResumenViewInsigniasTest {

    @Test
    fun testResumenViewContieneInsigniasDeAyuda() {
        val path = "src/main/java/com/example/gestor_deudores/ui/Resumen/resumenView.kt"
        val file = File(path)

        if (file.exists()) {
            val content = file.readText()
            assertTrue("resumenView.kt debe hacer referencia a etiqueta_sin_detalle", content.contains("etiqueta_sin_detalle"))
            assertTrue("resumenView.kt debe hacer referencia a etiqueta_estimado", content.contains("etiqueta_estimado"))
            assertTrue("resumenView.kt debe incluir el dialogo explicativo de Sin detalle", content.contains("mostrarInfoDialogoSinDetalle"))
            assertTrue("resumenView.kt debe incluir el dialogo explicativo de Estimado", content.contains("mostrarInfoDialogoEstimado"))
        }
    }
}
