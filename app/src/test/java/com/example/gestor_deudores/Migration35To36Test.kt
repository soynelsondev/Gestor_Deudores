package com.example.gestor_deudores

import org.junit.Assert.assertEquals
import org.junit.Test

class Migration35To36Test {

    @Test
    fun testRellenoOrigenCuentaLogica() {
        val deudasPreMigracion = listOf(
            mapOf("id" to 1, "tipo" to "CARGO", "pedidoId" to 100),
            mapOf("id" to 2, "tipo" to "CARGO", "pedidoId" to null),
            mapOf("id" to 3, "tipo" to "ABONO", "pedidoId" to 100)
        )

        val resultados = mutableMapOf<Int, String>()

        for (deuda in deudasPreMigracion) {
            val deudaId = deuda["id"] as Int
            val tipo = deuda["tipo"] as String
            val pedidoId = deuda["pedidoId"] as Int?

            // El alter table inicializa todos en SIN_CLASIFICAR
            var origenCuenta = "SIN_CLASIFICAR"

            // Logica del UPDATE heurístico
            if (tipo == "CARGO" && pedidoId != null) {
                origenCuenta = "PEDIDO"
            }

            resultados[deudaId] = origenCuenta
        }

        assertEquals("Debe asignarse PEDIDO por tener pedidoId", "PEDIDO", resultados[1])
        assertEquals("Debe quedar en SIN_CLASIFICAR por ser huérfano", "SIN_CLASIFICAR", resultados[2])
        assertEquals("Debe quedar en SIN_CLASIFICAR por ser ABONO", "SIN_CLASIFICAR", resultados[3])
    }
}
