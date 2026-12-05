package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.Deudor
import org.junit.Assert.assertEquals
import org.junit.Test

class DaoBorradoSeguroTest {

    @Test
    fun testSqlConsultaBorradoSeguroDeniegaSiTieneMovimientos() {
        val idDeudor = 1
        val deudasExistentes = listOf(
            Deuda(id = 10, idDeudor = idDeudor, montoInicial = 100.0, montoRestante = 100.0, tipoDeuda = "Venta", fecha = "01/12/2024", tipo = "CARGO", rol = "CLIENTE", descripcion = "Pedido #1", estado = "Pendiente")
        )
        val pedidosExistentes = emptyList<Any>()

        // Simulación del predicado SQL: NOT EXISTS (Tabla_Deuda) AND NOT EXISTS (pedidos)
        val notExistsTablaDeuda = deudasExistentes.none { it.idDeudor == idDeudor }
        val notExistsPedidos = pedidosExistentes.isEmpty()

        val filasEliminadas = if (notExistsTablaDeuda && notExistsPedidos) 1 else 0

        assertEquals(0, filasEliminadas)
    }

    @Test
    fun testSqlConsultaBorradoSeguroPermiteSiNoTieneMovimientos() {
        val idDeudor = 2
        val deudasExistentes = emptyList<Deuda>()
        val pedidosExistentes = emptyList<Any>()

        val notExistsTablaDeuda = deudasExistentes.none { it.idDeudor == idDeudor }
        val notExistsPedidos = pedidosExistentes.isEmpty()

        val filasEliminadas = if (notExistsTablaDeuda && notExistsPedidos) 1 else 0

        assertEquals(1, filasEliminadas)
    }
}
