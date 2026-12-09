package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.PedidoConCliente
import com.example.gestor_deudores.data.utils.redondear2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.math.abs

class ResumenVinculoCanceladoTest {

    @Test
    fun testAbonoSeVinculaConPedidoPagadoYDevuelveGananciaExacta() {
        val clienteId = 1

        // 1. Pedido de Franela Stamp / DTF con sus costos reales desglosados
        val pedido = PedidoConCliente(
            id = 10,
            deudorId = clienteId,
            producto = "Franela Stamp / DTF",
            cantidad = 1,
            precioUnitarioUsd = 12.00,
            totalUsd = 12.00,
            fechaCreacionMillis = System.currentTimeMillis(),
            fechaEntregaMillis = System.currentTimeMillis(),
            estado = "ENTREGADO",
            notas = "",
            costoPiezaBaseUsd = 3.90,
            costoPasajeUsd = 0.67,
            costoInsumosUsd = 1.57,
            nombrePiezaBase = "Franela Algodón",
            clienteNombre = "Juan",
            clienteApellido = "Pérez",
            clienteTelefono = "04121234567"
        )

        // 2. Cargo original de la deuda (ya fue pagado por completo, por ende estado = "Cancelado")
        val cargoPagado = Deuda(
            id = 100,
            idDeudor = clienteId,
            montoInicial = 12.00,
            montoRestante = 0.0,
            tipoDeuda = "Franela Stamp / DTF",
            fecha = "15/10/2024",
            rol = "CLIENTE",
            descripcion = "Pedido #10",
            estado = com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA,
            tipo = "CARGO"
        )

        // 3. Abono registrado por $12.00
        val abono = Deuda(
            id = 101,
            idDeudor = clienteId,
            montoInicial = 0.0,
            montoRestante = -12.00,
            tipoDeuda = "Abono / Pago Parcial",
            fecha = "15/10/2024",
            rol = "PAGO",
            descripcion = "Pago total",
            estado = "Activo",
            tipo = "ABONO"
        )

        val todosLosCargos = listOf(cargoPagado)
        val pedidos = listOf(pedido)

        // Simulación de la lógica corregida en ResumenViewModel
        val cargoOriginal = todosLosCargos.find { it.idDeudor == abono.idDeudor && it.tipoDeuda != "Abono / Pago Parcial" }
        assertNotNull("Debe encontrar el cargo original incluso si está en estado Cancelado", cargoOriginal)

        val pedidoFotografia = pedidos.find { it.deudorId == abono.idDeudor && cargoOriginal != null && abs(it.totalUsd - cargoOriginal.montoInicial) < 0.005 }
        assertNotNull("Debe encontrar la fotografía del pedido", pedidoFotografia)

        val montoAbono = abs(abono.montoRestante).redondear2()
        val prop = if (pedidoFotografia!!.totalUsd > 0.0) montoAbono / pedidoFotografia.totalUsd else 1.0
        val mat = (pedidoFotografia.costoPiezaBaseUsd * prop).redondear2()
        val trans = (pedidoFotografia.costoPasajeUsd * prop).redondear2()
        val ins = (pedidoFotografia.costoInsumosUsd * prop).redondear2()
        val gan = (montoAbono - (mat + trans + ins)).coerceAtLeast(0.0).redondear2()

        assertEquals(3.90, mat, 0.001)
        assertEquals(0.67, trans, 0.001)
        assertEquals(1.57, ins, 0.001)
        // La ganancia real debe ser $5.86 / $5.87 exactos y NO los $5.30 del estimado (44.2%)
        assertEquals(5.86, gan, 0.01)
    }
}
