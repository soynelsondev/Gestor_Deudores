package com.example.gestor_deudores

import com.example.gestor_deudores.data.utils.LineaCostoUnitaria
import com.example.gestor_deudores.ui.pedidos.ArticuloPedido
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticuloPedidoJsonTest {

    private val gson = Gson()

    @Test
    fun testSerializacionYDeserializacionConLineasCostoUnitarias() {
        val lineas = listOf(
            LineaCostoUnitaria(sobre = "MATERIAL", nombre = "Franela Oversize", costoUnitarioSinRedondearUsd = 3.90),
            LineaCostoUnitaria(sobre = "TRANSPORTE", nombre = "Pasaje Taller", costoUnitarioSinRedondearUsd = 1.00),
            LineaCostoUnitaria(sobre = "INSUMOS", nombre = "DTF / impresión", costoUnitarioSinRedondearUsd = 1.80)
        )

        val articulo = ArticuloPedido(
            producto = "Franela DTF",
            plantillaId = 1,
            cantidadTexto = "10",
            precioUnitarioTexto = "12.00",
            costoPiezaBaseUnitario = 3.90,
            nombrePiezaBase = "Franela Oversize",
            costoPasajeUnitario = 1.00,
            costoInsumosUnitario = 1.80,
            lineasCostoUnitarias = lineas
        )

        val listaArticulos = listOf(articulo)
        val json = gson.toJson(listaArticulos)

        assertNotNull(json)
        assertTrue(json.contains("lineasCostoUnitarias"))
        assertTrue(json.contains("Franela Oversize"))

        val type = object : TypeToken<List<ArticuloPedido>>() {}.type
        val listaDeserializada: List<ArticuloPedido> = gson.fromJson(json, type)

        assertEquals(1, listaDeserializada.size)
        val artLeido = listaDeserializada[0]
        assertEquals("Franela DTF", artLeido.producto)
        assertEquals(3, artLeido.lineasCostoUnitarias.size)
        assertEquals("MATERIAL", artLeido.lineasCostoUnitarias[0].sobre)
        assertEquals("Franela Oversize", artLeido.lineasCostoUnitarias[0].nombre)
        assertEquals(3.90, artLeido.lineasCostoUnitarias[0].costoUnitarioSinRedondearUsd, 0.001)
    }

    @Test
    fun testCompatibilidadBackwardConJsonLegacySinLineasCosto() {
        val jsonLegacy = """
            [
              {
                "id": "12345",
                "producto": "Camisa Sublimada",
                "plantillaId": 2,
                "cantidadTexto": "5",
                "precioUnitarioTexto": "10.00",
                "precioManualEditado": false,
                "detalle": "",
                "textoEstampar": "",
                "notaItem": "",
                "usarVariantes": false,
                "variantes": [],
                "fotosUris": [],
                "costoPiezaBaseUnitario": 3.00,
                "nombrePiezaBase": "Camisa",
                "costoPasajeUnitario": 0.50,
                "costoInsumosUnitario": 1.20
              }
            ]
        """.trimIndent()

        val type = object : TypeToken<List<ArticuloPedido>>() {}.type
        val listaDeserializada: List<ArticuloPedido> = gson.fromJson(jsonLegacy, type)

        assertEquals(1, listaDeserializada.size)
        val artLeido = listaDeserializada[0]
        assertEquals("Camisa Sublimada", artLeido.producto)
        assertEquals(3.00, artLeido.costoPiezaBaseUnitario, 0.001)
        assertNotNull(artLeido.lineasCostoUnitarias)
        assertTrue(artLeido.lineasCostoUnitarias.isEmpty())
    }
}
