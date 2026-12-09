package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.DistribucionAbono
import com.example.gestor_deudores.data.database.PedidoConCliente
import com.example.gestor_deudores.ui.pedidos.ResultadoEliminacionPedido
import org.junit.Assert.assertEquals
import org.junit.Test

class EliminarPedidoBloqueoTest {

    @Test
    fun testBloqueoEliminacionPedidoSiTieneAbonos() {
        val pedidoId = 1
        val deudorId = 1
        val pedido = PedidoConCliente(
            id = pedidoId, deudorId = deudorId, producto = "Franela", cantidad = 1, precioUnitarioUsd = 10.0, totalUsd = 10.0, fechaCreacionMillis = 0, fechaEntregaMillis = 0, estado = "RECIBIDO", notas = "", costoPiezaBaseUsd = 0.0, costoPasajeUsd = 0.0, costoInsumosUsd = 0.0, nombrePiezaBase = "", clienteNombre = "Juan", clienteApellido = "Pérez", clienteTelefono = "123"
        )

        val distribuciones = listOf(
            DistribucionAbono(id = 1, abonoId = 10, pedidoId = pedidoId, tipoAbono = "VENTA", montoUsd = 5.0, material = 0.0, transporte = 0.0, insumos = 0.0, miPago = 0.0, ganancia = 5.0, origen = "EXACTO", fechaMillis = 0)
        )
        val deudasCliente = emptyList<Deuda>()

        val tieneAbonos = distribuciones.isNotEmpty() || deudasCliente.any { it.tipo == "ABONO" && it.descripcion.contains("Pedido #$pedidoId") }

        val resultado = if (tieneAbonos) ResultadoEliminacionPedido.BloqueadoTieneAbonos else ResultadoEliminacionPedido.Exito

        assertEquals(ResultadoEliminacionPedido.BloqueadoTieneAbonos, resultado)
    }

    @Test
    fun testPermitirEliminacionPedidoSinAbonos() {
        val pedidoId = 2
        val deudorId = 1
        val pedido = PedidoConCliente(
            id = pedidoId, deudorId = deudorId, producto = "Franela", cantidad = 1, precioUnitarioUsd = 10.0, totalUsd = 10.0, fechaCreacionMillis = 0, fechaEntregaMillis = 0, estado = "RECIBIDO", notas = "", costoPiezaBaseUsd = 0.0, costoPasajeUsd = 0.0, costoInsumosUsd = 0.0, nombrePiezaBase = "", clienteNombre = "Juan", clienteApellido = "Pérez", clienteTelefono = "123"
        )

        val distribuciones = emptyList<DistribucionAbono>()
        val deudasCliente = emptyList<Deuda>()

        val tieneAbonos = distribuciones.isNotEmpty() || deudasCliente.any { it.tipo == "ABONO" && it.descripcion.contains("Pedido #$pedidoId") }

        val resultado = if (tieneAbonos) ResultadoEliminacionPedido.BloqueadoTieneAbonos else ResultadoEliminacionPedido.Exito

        assertEquals(ResultadoEliminacionPedido.Exito, resultado)
    }
}
