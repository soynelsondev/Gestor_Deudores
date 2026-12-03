package com.example.gestor_deudores.data.utils

import android.util.Log
import com.example.gestor_deudores.data.database.DeudaDataBase
import com.example.gestor_deudores.data.database.PedidoCostoLinea
import com.example.gestor_deudores.ui.pedidos.ArticuloPedido
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlin.math.abs

/**
 * RECUPERACIÓN DE LÍNEAS DE PEDIDOS EXISTENTES CON COMPUERTA 0.006.
 * Procesa todos los pedidos anteriores almacenados en la base de datos que no tengan líneas
 * en pedido_costo_lineas. Para cada artículo con plantillaId o coincidencia por nombre,
 * regenera sus líneas desglosadas y valida que coincidan con la fotografía original del pedido
 * con tolerancia <= 0.006.
 * Si pasa la compuerta, guarda las líneas con tipoDetalle = "RECUPERADO".
 * Si no pasa la compuerta (precios modificados o plantilla borrada), asigna la línea "Sin detalle" con tipoDetalle = "SIN_DETALLE".
 *
 * @return Pair(pedidosRecuperadosCount, pedidosTotalesProcesadosCount)
 */
suspend fun recuperarLineasPedidosExistentes(db: DeudaDataBase): Pair<Int, Int> {
    return recuperarLineasPedidosExistentes(db.pedidoDao(), db.plantillaDao(), db.pedidoCostoLineaDao())
}

suspend fun recuperarLineasPedidosExistentes(
    pedidoDao: com.example.gestor_deudores.data.database.PedidoDao,
    plantillaDao: com.example.gestor_deudores.data.database.PlantillaDao,
    pedidoCostoLineaDao: com.example.gestor_deudores.data.database.PedidoCostoLineaDao
): Pair<Int, Int> {
    val gson = Gson()
    val pedidosSinLineas = pedidoDao.obtenerPedidosSinLineasSync()
    if (pedidosSinLineas.isEmpty()) return Pair(0, 0)

    var pedidosRecuperadosCount = 0
    var pedidosTotalesProcesadosCount = 0

    val sobres = listOf("MATERIAL", "TRANSPORTE", "INSUMOS")

    for (pedido in pedidosSinLineas) {
        pedidosTotalesProcesadosCount++

        val listaArticulos: List<ArticuloPedido> = try {
            if (pedido.notas.contains("[ARTICULOS_JSON]") && pedido.notas.contains("[/ARTICULOS_JSON]")) {
                val json = pedido.notas.substringAfter("[ARTICULOS_JSON]").substringBefore("[/ARTICULOS_JSON]")
                val type = object : TypeToken<List<ArticuloPedido>>() {}.type
                gson.fromJson(json, type) ?: emptyList()
            } else emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        var tuvoAlMenosUnRecuperado = false

        for (sobre in sobres) {
            val totalUsdSobre = when (sobre) {
                "MATERIAL" -> pedido.costoPiezaBaseUsd
                "TRANSPORTE" -> pedido.costoPasajeUsd
                else -> pedido.costoInsumosUsd
            }
            val totalCentavosSobre = Math.round(totalUsdSobre * 100.0)

            if (totalCentavosSobre > 0L) {
                data class CandidatoRecuperado(
                    val idxArticulo: Int,
                    val nombre: String,
                    val costoTotalSinRedondearUsd: Double,
                    val tipoDetalle: String
                )

                val candidatosSobre = mutableListOf<CandidatoRecuperado>()

                if (listaArticulos.isNotEmpty()) {
                    val plantillasTodas = plantillaDao.obtenerTodasLasPlantillasSync()

                    for ((idxArt, art) in listaArticulos.withIndex()) {
                        val cantArt = art.obtenerCantidadTotal().coerceAtLeast(1)
                        val targetUnit = when (sobre) {
                            "MATERIAL" -> art.costoPiezaBaseUnitario
                            "TRANSPORTE" -> art.costoPasajeUnitario
                            else -> art.costoInsumosUnitario
                        }

                        val pId = art.plantillaId
                        val prodNombre = art.producto.trim()
                        val piezaNombre = art.nombrePiezaBase.trim()

                        val plantilla = if (pId != null) {
                            plantillaDao.obtenerPlantillaPorId(pId)
                        } else if (prodNombre.isNotBlank() || piezaNombre.isNotBlank()) {
                            plantillasTodas.find { p ->
                                (prodNombre.isNotBlank() && (p.nombrePlantilla.contains(prodNombre, ignoreCase = true) || prodNombre.contains(p.nombrePlantilla, ignoreCase = true))) ||
                                (piezaNombre.isNotBlank() && (p.nombrePlantilla.contains(piezaNombre, ignoreCase = true) || piezaNombre.contains(p.nombrePlantilla, ignoreCase = true)))
                            }
                        } else null

                        val lineasArtSobre = if (art.lineasCostoUnitarias.isNotEmpty()) {
                            art.lineasCostoUnitarias.filter { it.sobre == sobre }
                        } else if (plantilla != null) {
                            desglosarLineasPlantilla(plantilla, 1.0, cantArt).filter { it.sobre == sobre }
                        } else emptyList()

                        val sumaUnitarias = lineasArtSobre.sumOf { it.costoUnitarioSinRedondearUsd }
                        val pasoCompuerta = lineasArtSobre.isNotEmpty() &&
                                abs(sumaUnitarias.redondear2() - targetUnit) <= 0.006

                        if (pasoCompuerta) {
                            tuvoAlMenosUnRecuperado = true
                            lineasArtSobre.forEach { l ->
                                candidatosSobre.add(
                                    CandidatoRecuperado(
                                        idxArticulo = idxArt,
                                        nombre = l.nombre,
                                        costoTotalSinRedondearUsd = l.costoUnitarioSinRedondearUsd * cantArt,
                                        tipoDetalle = "RECUPERADO"
                                    )
                                )
                            }
                        } else {
                            if (targetUnit > 0.0) {
                                Log.w(
                                    "RecuperacionPedidos",
                                    "Pedido #${pedido.id} Artículo #$idxArt ($sobre) no pasó compuerta: suma=$sumaUnitarias vs target=$targetUnit"
                                )
                                candidatosSobre.add(
                                    CandidatoRecuperado(
                                        idxArticulo = idxArt,
                                        nombre = "Sin detalle",
                                        costoTotalSinRedondearUsd = targetUnit * cantArt,
                                        tipoDetalle = "SIN_DETALLE"
                                    )
                                )
                            }
                        }
                    }
                }

                val pesos = candidatosSobre.map { Math.round(it.costoTotalSinRedondearUsd * 100.0).coerceAtLeast(0L) }
                if (candidatosSobre.isEmpty() || pesos.sum() == 0L) {
                    val lineaFallback = PedidoCostoLinea(
                        pedidoId = pedido.id,
                        indiceArticulo = 0,
                        sobre = sobre,
                        nombre = "Sin detalle",
                        costoCentavos = totalCentavosSobre,
                        tipoDetalle = "SIN_DETALLE"
                    )
                    pedidoCostoLineaDao.agregarLinea(lineaFallback)
                } else {
                    val centavosRepartidos = repartirProporcional(totalCentavosSobre, pesos)
                    val lineasGuardar = mutableListOf<PedidoCostoLinea>()
                    candidatosSobre.forEachIndexed { i, cand ->
                        val cCentavos = centavosRepartidos[i]
                        if (cCentavos > 0L) {
                            lineasGuardar.add(
                                PedidoCostoLinea(
                                    pedidoId = pedido.id,
                                    indiceArticulo = cand.idxArticulo,
                                    sobre = sobre,
                                    nombre = cand.nombre,
                                    costoCentavos = cCentavos,
                                    tipoDetalle = cand.tipoDetalle
                                )
                            )
                        }
                    }
                    if (lineasGuardar.isNotEmpty()) {
                        pedidoCostoLineaDao.agregarLineas(lineasGuardar)
                    }
                }
            }
        }

        if (tuvoAlMenosUnRecuperado) {
            pedidosRecuperadosCount++
        }
    }

    return Pair(pedidosRecuperadosCount, pedidosTotalesProcesadosCount)
}
