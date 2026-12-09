package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.DistribucionAbono
import com.example.gestor_deudores.data.database.Pedido
import com.example.gestor_deudores.data.utils.redondear2
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

class EscenariosTarea01Test {

    @Test
    fun testEscenarioA_Pedido12PagadoCompleto() {
        val clienteId = 1

        val pedido = Pedido(
            id = 1,
            deudorId = clienteId,
            producto = "Franela DTF",
            cantidad = 1,
            precioUnitarioUsd = 12.0,
            totalUsd = 12.0,
            fechaCreacionMillis = System.currentTimeMillis(),
            fechaEntregaMillis = System.currentTimeMillis(),
            estado = "RECIBIDO",
            notas = "",
            costoPiezaBaseUsd = 4.0,
            costoPasajeUsd = 1.0,
            costoInsumosUsd = 1.0,
            nombrePiezaBase = "Franela Base"
        )

        val cargo = Deuda(
            id = 10,
            idDeudor = clienteId,
            montoInicial = 12.0,
            montoRestante = 12.0,
            tipoDeuda = "Franela DTF",
            fecha = "01/12/2024",
            fechaMillis = System.currentTimeMillis(),
            tipo = "CARGO",
            rol = "CLIENTE",
            descripcion = "Pedido #1",
            estado = "Pendiente"
        )

        // Pago completo de $12 desde registrarAbono
        val abono = Deuda(
            id = 11,
            idDeudor = clienteId,
            montoInicial = 0.0,
            montoRestante = -12.0,
            tipoDeuda = "Abono / Pago Parcial",
            fecha = "01/12/2024",
            fechaMillis = System.currentTimeMillis(),
            tipo = "ABONO",
            rol = "PAGO",
            descripcion = "Abono registrado desde la pantalla principal",
            estado = "Activo"
        )

        val distribucion = DistribucionAbono(
            id = 100,
            abonoId = 11,
            pedidoId = 1,
            tipoAbono = "VENTA_PEDIDO",
            montoUsd = 12.0,
            material = 4.0,
            transporte = 1.0,
            insumos = 1.0,
            miPago = 0.0,
            ganancia = 6.0,
            origen = "EXACTO",
            fechaMillis = System.currentTimeMillis()
        )

        // Verificaciones del estado de las filas
        assertEquals("Pendiente", cargo.estado)
        assertEquals("Activo", abono.estado)

        // Saldo calculado
        val deudas = listOf(cargo, abono)
        val deudasActivas = deudas.filter { it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA && it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.ANULADA }
        val saldo = deudasActivas.sumOf { it.montoRestante }.redondear2()
        assertEquals(0.0, saldo, 0.001)

        // Pestaña en la que aparece: saldo <= 0 -> HISTORIAL
        val pestana = if (saldo > 0.0) "PENDIENTES" else "HISTORIAL"
        assertEquals("HISTORIAL", pestana)
    }

    @Test
    fun testEscenarioB_ClienteNuevoFormularioDeudaYAbono() {
        val clienteId = 2
        val now = System.currentTimeMillis()

        // Formulario de deuda por $50
        val cargo = Deuda(
            id = 20,
            idDeudor = clienteId,
            montoInicial = 50.0,
            montoRestante = 50.0,
            tipoDeuda = "Préstamo",
            fecha = "01/12/2024",
            fechaMillis = now,
            tipo = "CARGO",
            rol = "CLIENTE",
            descripcion = "Deuda directa",
            estado = "Pendiente"
        )

        // Abono de $20 vía registrarAbono (sin pedido)
        val abono = Deuda(
            id = 21,
            idDeudor = clienteId,
            montoInicial = 0.0,
            montoRestante = -20.0,
            tipoDeuda = "Abono / Pago Parcial",
            fecha = "01/12/2024",
            fechaMillis = now,
            tipo = "ABONO",
            rol = "PAGO",
            descripcion = "Abono sin pedido",
            estado = "Activo"
        )

        // No hay fila en distribucion_abonos porque no hay pedidos
        val distribuciones = emptyList<DistribucionAbono>()

        // Ingresos cobrados en el periodo (todos los abonos en el rango)
        val abonosEnPeriodo = listOf(abono)
        val ingresosCobrados = abonosEnPeriodo.sumOf { abs(it.montoRestante) }.redondear2()
        assertEquals(20.0, ingresosCobrados, 0.001)

        // Radiografía: al no tener pedido ni distribucion, se calcula como ESTIMADO
        val distExistente = distribuciones.find { it.abonoId == abono.id }
        val origen = distExistente?.origen ?: "ESTIMADO"
        assertEquals("ESTIMADO", origen)
    }

    @Test
    fun testEscenarioC_Pedido100Abono40CanceladoDevolverYConservar() {
        val clienteId = 3

        val pedidoOriginal = Pedido(
            id = 30,
            deudorId = clienteId,
            producto = "Chaqueta",
            cantidad = 1,
            precioUnitarioUsd = 100.0,
            totalUsd = 100.0,
            fechaCreacionMillis = System.currentTimeMillis(),
            fechaEntregaMillis = System.currentTimeMillis(),
            estado = "RECIBIDO",
            notas = "",
            costoPiezaBaseUsd = 40.0,
            costoPasajeUsd = 5.0,
            costoInsumosUsd = 5.0,
            nombrePiezaBase = "Base"
        )

        val cargoOriginal = Deuda(
            id = 300,
            idDeudor = clienteId,
            montoInicial = 100.0,
            montoRestante = 100.0,
            tipoDeuda = "Chaqueta",
            fecha = "01/12/2024",
            fechaMillis = System.currentTimeMillis(),
            tipo = "CARGO",
            rol = "CLIENTE",
            descripcion = "Pedido #30",
            estado = "Pendiente"
        )

        val abonoInicial = Deuda(
            id = 301,
            idDeudor = clienteId,
            montoInicial = 0.0,
            montoRestante = -40.0,
            tipoDeuda = "Abono Inicial",
            fecha = "01/12/2024",
            fechaMillis = System.currentTimeMillis(),
            tipo = "ABONO",
            rol = "PAGO",
            descripcion = "Adelanto entregado al encargar Pedido #30",
            estado = "Activo"
        )

        // Caso C.1: Cancelar con "devolver abono"
        val cargoCanceladoC1 = cargoOriginal.copy(estado = com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA)
        val reembolsoC1 = Deuda(
            id = 302,
            idDeudor = clienteId,
            montoInicial = 0.0,
            montoRestante = 0.0,
            tipoDeuda = "Devolución Abono",
            fecha = "01/12/2024",
            fechaMillis = System.currentTimeMillis(),
            tipo = "ABONO",
            rol = "PAGO",
            descripcion = "Devolución de abono por cancelación de Pedido #30",
            estado = com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA
        )

        val deudasC1 = listOf(cargoCanceladoC1, abonoInicial, reembolsoC1)
        val deudasActivasC1 = deudasC1.filter { it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA && it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.ANULADA }
        val saldoC1 = deudasActivasC1.sumOf { it.montoRestante }.redondear2()

        // El saldo queda en -40.0 USD (inconsistencia H2)
        assertEquals(-40.0, saldoC1, 0.001)

        val pestanaC1 = if (saldoC1 > 0.0) "PENDIENTES" else "HISTORIAL"
        assertEquals("HISTORIAL", pestanaC1)

        val cargosActivosC1 = deudasC1.filter { it.tipo == "CARGO" && it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA && it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.ANULADA }
        val abonosHistoricosC1 = deudasC1.filter { it.tipo == "ABONO" }
        val totalCargosC1 = cargosActivosC1.sumOf { it.montoInicial }
        val totalAbonosC1 = abonosHistoricosC1.sumOf { abs(it.montoRestante) }
        val porCobrarC1 = (totalCargosC1 - totalAbonosC1).coerceAtLeast(0.0)
        assertEquals(0.0, porCobrarC1, 0.001)

        // Caso C.2: Cancelar con "conservar abono"
        val deudasC2 = listOf(cargoCanceladoC1, abonoInicial)
        val deudasActivasC2 = deudasC2.filter { it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA && it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.ANULADA }
        val saldoC2 = deudasActivasC2.sumOf { it.montoRestante }.redondear2()

        assertEquals(-40.0, saldoC2, 0.001)
        val pestanaC2 = if (saldoC2 > 0.0) "PENDIENTES" else "HISTORIAL"
        assertEquals("HISTORIAL", pestanaC2)
    }
}
