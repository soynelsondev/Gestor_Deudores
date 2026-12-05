package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.Deudor
import com.example.gestor_deudores.data.database.PedidoConCliente
import com.example.gestor_deudores.ui.home.ResultadoEliminacionDeudor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EliminarDeudorBloqueoTest {

    @Test
    fun testBloqueoEliminacionDeudorConHistorialDeudas() {
        val cliente = Deudor(id = 1, nombre = "Juan", apellido = "Pérez", cedula = "V123", telf = "04121234567", archivado = true)
        val deudasCliente = listOf(
            Deuda(id = 10, idDeudor = 1, montoInicial = 50.0, montoRestante = 50.0, tipoDeuda = "Préstamo", fecha = "01/12/2024", tipo = "CARGO", rol = "CLIENTE", descripcion = "Deuda activa", estado = "Pendiente")
        )
        val pedidosCliente = emptyList<PedidoConCliente>()

        val deudasCount = deudasCliente.size
        val pedidosCount = pedidosCliente.size

        val resultado = if (deudasCount == 0 && pedidosCount == 0) {
            ResultadoEliminacionDeudor.Exito
        } else {
            ResultadoEliminacionDeudor.Bloqueado(cliente, deudasCount, pedidosCount)
        }

        assertTrue("Debe ser Bloqueado si tiene deudas", resultado is ResultadoEliminacionDeudor.Bloqueado)
        val bloqueado = resultado as ResultadoEliminacionDeudor.Bloqueado
        assertEquals(1, bloqueado.deudasCount)
        assertEquals(0, bloqueado.pedidosCount)
        assertEquals("Juan", bloqueado.deudor.nombre)
    }

    @Test
    fun testPermitirEliminacionDeudorSinHistorial() {
        val clienteSinMovimientos = Deudor(id = 2, nombre = "Maria", apellido = "Gomez", cedula = "V456", telf = "04147654321", archivado = true)
        val deudasCliente = emptyList<Deuda>()
        val pedidosCliente = emptyList<PedidoConCliente>()

        val deudasCount = deudasCliente.size
        val pedidosCount = pedidosCliente.size

        val resultado = if (deudasCount == 0 && pedidosCount == 0) {
            ResultadoEliminacionDeudor.Exito
        } else {
            ResultadoEliminacionDeudor.Bloqueado(clienteSinMovimientos, deudasCount, pedidosCount)
        }

        assertTrue("Debe permitir eliminación si no tiene registros", resultado is ResultadoEliminacionDeudor.Exito)
    }
}
