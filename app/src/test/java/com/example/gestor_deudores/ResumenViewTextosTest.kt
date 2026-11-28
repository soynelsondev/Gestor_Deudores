package com.example.gestor_deudores

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class ResumenViewTextosTest {

    @Test
    fun testResumenViewNoContienePorcentajesFijosDeCalculo() {
        val path = "src/main/java/com/example/gestor_deudores/ui/Resumen/resumenView.kt"
        val file = File(path)

        if (file.exists()) {
            val content = file.readText()
            assertFalse("resumenView.kt no debe multiplicar por 0.40 para sub-ítems", content.contains("* 0.40"))
            assertFalse("resumenView.kt no debe multiplicar por 0.30 para sub-ítems", content.contains("* 0.30"))
            assertFalse("resumenView.kt no debe multiplicar por 0.15 para sub-ítems", content.contains("* 0.15"))
        }
    }
}
