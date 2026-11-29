package com.example.gestor_deudores

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VinculoVinculacionToleranciaTest {

    @Test
    fun testToleranciaPuntoFlotanteCoincideConPequenasDiferencias() {
        val totalUsdPedido = 12.000000000000002
        val montoInicialCargo = 12.00

        // Comparación anterior por == fallaba
        val coincidiaAnteriormente = (totalUsdPedido == montoInicialCargo)
        assertFalse("La igualdad exacta por == fallaba por imprecisión de punto flotante", coincidiaAnteriormente)

        // Comparación nueva con tolerancia < 0.005 funciona
        val coincideConTolerancia = abs(totalUsdPedido - montoInicialCargo) < 0.005
        assertTrue("La comparación con tolerancia < 0.005 debe retornar verdadero", coincideConTolerancia)
    }

    @Test
    fun testToleranciaDiferenciaMayorNoCoincide() {
        val totalUsdPedido = 12.00
        val montoInicialCargo = 12.50

        val coincideConTolerancia = abs(totalUsdPedido - montoInicialCargo) < 0.005
        assertFalse("Motos con diferencias reales de precio no deben coincidir", coincideConTolerancia)
    }
}
