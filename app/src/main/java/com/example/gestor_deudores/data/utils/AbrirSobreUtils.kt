package com.example.gestor_deudores.data.utils

import com.example.gestor_deudores.data.database.PedidoCostoLinea

/**
 * REPRESENTA UN SUB-ÍTEM DESGLOSADO DENTRO DE UN SOBRE DE LA RADIOGRAFÍA FINANCIERA.
 * sobre: "MATERIAL", "TRANSPORTE" o "INSUMOS"
 * nombre: Nombre real del material/insumo/servicio o "Sin detalle" / "Estimado"
 * centavos: Monto del sub-ítem en centavos enteros (Long)
 * sinDetalle: Indica si el sub-ítem es un fallback sin desglose almacenado
 */
data class SubItemRadiografia(
    val sobre: String,
    val nombre: String,
    val centavos: Long,
    val sinDetalle: Boolean = false
) {
    val montoUsd: Double
        get() = (centavos / 100.0).redondear2()
}

/**
 * DESGLOSA EL MONTO EN DÓLARES DE UN SOBRE EN SUS SUB-ÍTEMS EN CENTAVOS ENTEROS.
 * Usa repartirProporcional con las líneas del pedido para garantizar que la suma
 * de los sub-ítems sea exactamente igual a Math.round(sobreUsd * 100).
 */
fun abrirSobre(
    sobre: String,
    sobreUsd: Double,
    lineasDelPedido: List<PedidoCostoLinea>
): List<SubItemRadiografia> {
    val totalCentavos = Math.round(sobreUsd * 100.0)
    if (totalCentavos <= 0L) return emptyList()

    val lineasFiltradas = lineasDelPedido.filter { it.sobre == sobre && it.costoCentavos > 0L }
    val pesos = lineasFiltradas.map { it.costoCentavos }

    if (lineasFiltradas.isEmpty() || pesos.sum() <= 0L) {
        return listOf(
            SubItemRadiografia(
                sobre = sobre,
                nombre = "Sin detalle",
                centavos = totalCentavos,
                sinDetalle = true
            )
        )
    }

    val repartidos = repartirProporcional(totalCentavos, pesos)

    val resultado = mutableListOf<SubItemRadiografia>()
    lineasFiltradas.forEachIndexed { i, l ->
        val c = repartidos[i]
        if (c > 0L) {
            resultado.add(
                SubItemRadiografia(
                    sobre = sobre,
                    nombre = l.nombre,
                    centavos = c,
                    sinDetalle = (l.tipoDetalle == "SIN_DETALLE")
                )
            )
        }
    }

    return resultado
}

/**
 * CONSOLIDA LOS SUB-ÍTEMS ACUMULADOS DE UN SOBRE PARA MÚLTIPLES ABONOS DEL PERÍODO.
 * Agrupa por (sobre, nombre) y vuelve a aplicar repartirProporcional sobre totalSobreUsd
 * para que la suma final visible coincida exactamente con el total del sobre del Resumen.
 */
fun consolidarSubItems(
    sobre: String,
    totalSobreUsd: Double,
    todosSubItems: List<SubItemRadiografia>
): List<SubItemRadiografia> {
    val totalCentavos = Math.round(totalSobreUsd * 100.0)
    if (totalCentavos <= 0L) return emptyList()

    val subItemsSobre = todosSubItems.filter { it.sobre == sobre && it.centavos > 0L }
    if (subItemsSobre.isEmpty()) {
        return listOf(
            SubItemRadiografia(
                sobre = sobre,
                nombre = "Sin detalle",
                centavos = totalCentavos,
                sinDetalle = true
            )
        )
    }

    val agrupados = subItemsSobre.groupBy { it.nombre }
    val nombresAgrupados = agrupados.keys.toList()
    val pesosAgrupados = nombresAgrupados.map { nombre ->
        agrupados[nombre]!!.sumOf { it.centavos }
    }

    if (pesosAgrupados.sum() <= 0L) {
        return listOf(
            SubItemRadiografia(
                sobre = sobre,
                nombre = "Sin detalle",
                centavos = totalCentavos,
                sinDetalle = true
            )
        )
    }

    val repartidos = repartirProporcional(totalCentavos, pesosAgrupados)

    val resultado = mutableListOf<SubItemRadiografia>()
    nombresAgrupados.forEachIndexed { i, nombre ->
        val c = repartidos[i]
        if (c > 0L) {
            val itemsDelNombre = agrupados[nombre]!!
            val esSinDetalle = itemsDelNombre.all { it.sinDetalle }
            resultado.add(
                SubItemRadiografia(
                    sobre = sobre,
                    nombre = nombre,
                    centavos = c,
                    sinDetalle = esSinDetalle
                )
            )
        }
    }

    return resultado.sortedByDescending { it.centavos }
}
