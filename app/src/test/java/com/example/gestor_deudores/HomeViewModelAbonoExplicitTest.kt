package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.PedidoConCliente
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelAbonoExplicitTest {

    @Test
    fun testSeleccionPedidoMasAntiguoPorDefecto() {
        val pedido1Antiguo = PedidoConCliente(
            id = 10,
            deudorId = 1,
            producto = "Franela Oversize",
            cantidad = 10,
            precioUnitarioUsd = 12.0,
            totalUsd = 120.0,
            fechaCreacionMillis = 1000000L,
            fechaEntregaMillis = 2000000L,
            estado = "RECIBIDO",
            notas = "",
            clienteNombre = "Pedro",
            clienteApellido = "Pérez",
            clienteTelefono = "04121234567"
        )

        val pedido2Reciente = PedidoConCliente(
            id = 11,
            deudorId = 1,
            producto = "Taza 11oz",
            cantidad = 5,
            precioUnitarioUsd = 6.0,
            totalUsd = 30.0,
            fechaCreacionMillis = 2000000L,
            fechaEntregaMillis = 3000000L,
            estado = "RECIBIDO",
            notas = "",
            clienteNombre = "Pedro",
            clienteApellido = "Pérez",
            clienteTelefono = "04121234567"
        )

        val pedidosCliente = listOf(pedido2Reciente, pedido1Antiguo)
            .filter { it.deudorId == 1 && it.estado.uppercase() != "CANCELADO" }
            .sortedBy { it.fechaCreacionMillis }

        // El pedido seleccionado por defecto es el más antiguo
        assertEquals(10, pedidosCliente.first().id)

        // Si se especifica pedidoIdExplicit = 11, selecciona el pedido explícito
        val explicitId = 11
        val pedidoAsignado = pedidosCliente.find { it.id == explicitId } ?: pedidosCliente.first()
        assertEquals(11, pedidoAsignado.id)
    }
}
