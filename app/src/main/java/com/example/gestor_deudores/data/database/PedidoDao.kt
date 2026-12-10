package com.example.gestor_deudores.data.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.gestor_deudores.data.utils.redondear2
import com.example.gestor_deudores.ui.pedidos.ArticuloPedido
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Dao
abstract class PedidoDao {
    @Insert
    abstract suspend fun agregarPedido(pedido: Pedido): Long

    @Update
    abstract suspend fun actualizarPedido(pedido: Pedido)

    @Delete
    abstract suspend fun eliminarPedido(pedido: Pedido)

    @Query("SELECT * FROM pedidos WHERE id = :id")
    abstract suspend fun obtenerPedidoPorId(id: Int): Pedido?

    @Query("SELECT * FROM pedidos WHERE id NOT IN (SELECT DISTINCT pedidoId FROM pedido_costo_lineas)")
    abstract suspend fun obtenerPedidosSinLineasSync(): List<Pedido>

    @Query("""
        SELECT p.id, p.deudorId, p.producto, p.cantidad, p.precioUnitarioUsd, p.totalUsd, 
               p.fechaCreacionMillis, p.fechaEntregaMillis, p.estado, p.notas,
               p.costoPiezaBaseUsd, p.costoPasajeUsd, p.costoInsumosUsd, p.nombrePiezaBase,
               p.costoEnvio, p.descuento, p.costoDiseno, p.tipoEntrega, p.direccionEntrega,
               p.urgente, p.estadoDiseno, p.esBorrador,
               d.nombre AS clienteNombre, d.apellido AS clienteApellido, d.telf AS clienteTelefono
        FROM pedidos p
        INNER JOIN deudores d ON p.deudorId = d.id
        ORDER BY p.fechaCreacionMillis DESC
    """)
    abstract fun obtenerPedidosConCliente(): Flow<List<PedidoConCliente>>

    @Insert
    abstract suspend fun agregarImagenPedido(imagen: PedidoImagen): Long

    @Query("SELECT * FROM pedido_imagenes WHERE pedidoId = :pedidoId ORDER BY fechaMillis ASC")
    abstract fun obtenerImagenesPorPedido(pedidoId: Int): Flow<List<PedidoImagen>>

    @Query("SELECT * FROM pedido_imagenes WHERE pedidoId = :pedidoId ORDER BY fechaMillis ASC")
    abstract suspend fun obtenerImagenesPorPedidoSync(pedidoId: Int): List<PedidoImagen>

    @Query("SELECT * FROM pedido_imagenes")
    abstract suspend fun obtenerTodasLasImagenesSync(): List<PedidoImagen>

    @Delete
    abstract suspend fun eliminarImagenPedido(imagen: PedidoImagen)

    @Query("UPDATE pedido_imagenes SET tipo = :nuevoTipo WHERE id = :imagenId")
    abstract suspend fun actualizarTipoImagen(imagenId: Int, nuevoTipo: String)

    @Query("UPDATE pedidos SET estadoDiseno = :nuevoEstado WHERE id = :pedidoId")
    abstract suspend fun actualizarEstadoDiseno(pedidoId: Int, nuevoEstado: String)

    // Guardado Atómico: Pedido + Deuda + Abono Inicial + DistribucionAbono + PedidoCostoLineas (Sección 5 y 6)
    @Transaction
    open suspend fun guardarPedidoCompleto(
        pedido: Pedido,
        deudaDao: DeudaDao,
        distribucionAbonoDao: DistribucionAbonoDao,
        pedidoCostoLineaDao: PedidoCostoLineaDao? = null,
        abonoInicial: Double,
        numCuotas: Int,
        frecuencia: String,
        listaArticulos: List<ArticuloPedido> = emptyList()
    ): Long {
        val pedidoId = agregarPedido(pedido)
        val formatoFecha = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val fechaCreacionStr = formatoFecha.format(Date(pedido.fechaCreacionMillis))

        val infoCuotasText = if (frecuencia == "AL_ENTREGAR") {
            " | Cancela saldo restante al retirar/entregar"
        } else {
            " | Paga en $numCuotas cuotas (${frecuencia.lowercase()})"
        }

        // 1. Insertamos el Cargo en la cuenta del cliente
        val cargoDeuda = Deuda(
            idDeudor = pedido.deudorId,
            montoInicial = pedido.totalUsd,
            montoRestante = pedido.totalUsd,
            tipoDeuda = pedido.producto,
            fecha = fechaCreacionStr,
            fechaMillis = pedido.fechaCreacionMillis,
            tipo = TipoMovimiento.CARGO,
            numCuotas = numCuotas,
            frecuencia = frecuencia,
            rol = "CLIENTE",
            descripcion = "Pedido #${pedidoId}: ${pedido.producto} (x${pedido.cantidad})$infoCuotasText",
            estado = EstadoDeuda.PENDIENTE,
            pedidoId = pedidoId.toInt()
        )
        deudaDao.agregarDeuda(cargoDeuda)

        // 2. Si dejó abono inicial, insertamos el recibo Y GUARDAMOS SU DESGLOSE (Sección 5)
        if (abonoInicial > 0.0) {
            val abonoDeuda = Deuda(
                idDeudor = pedido.deudorId,
                montoInicial = 0.0,
                montoRestante = -abonoInicial,
                tipoDeuda = "Abono Inicial",
                fecha = fechaCreacionStr,
                fechaMillis = pedido.fechaCreacionMillis,
                tipo = TipoMovimiento.ABONO,
                numCuotas = 1,
                frecuencia = "MENSUAL",
                rol = "PAGO",
                descripcion = "Adelanto entregado al encargar Pedido #${pedidoId}",
                estado = EstadoDeuda.ACTIVO,
                pedidoId = pedidoId.toInt()
            )
            val abonoId = deudaDao.agregarDeuda(abonoDeuda)

            val prop = if (pedido.totalUsd > 0.0) abonoInicial / pedido.totalUsd else 1.0
            val mat: Double
            val trans: Double
            val ins: Double
            val gan: Double
            val origenStr: String

            if (pedido.costoPiezaBaseUsd > 0.0 || pedido.costoInsumosUsd > 0.0) {
                mat = Math.round(pedido.costoPiezaBaseUsd * prop * 100.0) / 100.0
                trans = Math.round(pedido.costoPasajeUsd * prop * 100.0) / 100.0
                ins = Math.round(pedido.costoInsumosUsd * prop * 100.0) / 100.0
                gan = Math.round((abonoInicial - (mat + trans + ins)) * 100.0) / 100.0
                origenStr = "EXACTO"
            } else {
                mat = Math.round(abonoInicial * 0.50 * 100.0) / 100.0
                trans = Math.round(abonoInicial * 0.10 * 100.0) / 100.0
                ins = Math.round(abonoInicial * 0.10 * 100.0) / 100.0
                gan = Math.round((abonoInicial - (mat + trans + ins)) * 100.0) / 100.0
                origenStr = "ESTIMADO"
            }

            val distribucion = DistribucionAbono(
                abonoId = abonoId.toInt(),
                pedidoId = pedidoId.toInt(),
                tipoAbono = "VENTA_PEDIDO",
                montoUsd = abonoInicial,
                material = mat,
                transporte = trans,
                insumos = ins,
                miPago = 0.0,
                ganancia = gan,
                origen = origenStr,
                fechaMillis = pedido.fechaCreacionMillis
            )
            distribucionAbonoDao.agregarDistribucion(distribucion)
        }

        // 3. Guardado Atómico de Líneas en pedido_costo_lineas con Compuerta de Tolerancia 0.006 por artículo
        if (pedidoCostoLineaDao != null) {
            val sobres = listOf("MATERIAL", "TRANSPORTE", "INSUMOS")

            for (sobre in sobres) {
                val totalUsdSobre = when (sobre) {
                    "MATERIAL" -> pedido.costoPiezaBaseUsd
                    "TRANSPORTE" -> pedido.costoPasajeUsd
                    else -> pedido.costoInsumosUsd
                }
                val totalCentavosSobre = Math.round(totalUsdSobre * 100.0)

                if (totalCentavosSobre > 0L) {
                    data class CandidatoLinea(
                        val idxArticulo: Int,
                        val nombre: String,
                        val costoTotalSinRedondearUsd: Double,
                        val tipoDetalle: String
                    )

                    val candidatosSobre = mutableListOf<CandidatoLinea>()

                    if (listaArticulos.isNotEmpty()) {
                        listaArticulos.forEachIndexed { idxArt, art ->
                            val cantArt = art.obtenerCantidadTotal().coerceAtLeast(1)
                            val targetUnit = when (sobre) {
                                "MATERIAL" -> art.costoPiezaBaseUnitario
                                "TRANSPORTE" -> art.costoPasajeUnitario
                                else -> art.costoInsumosUnitario
                            }

                            val lineasArtSobre = art.lineasCostoUnitarias.filter { it.sobre == sobre }
                            val sumaUnitarias = lineasArtSobre.sumOf { it.costoUnitarioSinRedondearUsd }

                            val pasoCompuerta = lineasArtSobre.isNotEmpty() &&
                                    abs(sumaUnitarias.redondear2() - targetUnit) <= 0.006

                            if (pasoCompuerta) {
                                lineasArtSobre.forEach { l ->
                                    candidatosSobre.add(
                                        CandidatoLinea(
                                            idxArticulo = idxArt,
                                            nombre = l.nombre,
                                            costoTotalSinRedondearUsd = l.costoUnitarioSinRedondearUsd * cantArt,
                                            tipoDetalle = "EXACTO"
                                        )
                                    )
                                }
                            } else {
                                if (targetUnit > 0.0) {
                                    android.util.Log.w(
                                        "PedidoDao",
                                        "Artículo #$idxArt ($sobre) no pasó compuerta: sumaUnit=$sumaUnitarias vs target=$targetUnit. Se usará 'Sin detalle'."
                                    )
                                    candidatosSobre.add(
                                        CandidatoLinea(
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
                            pedidoId = pedidoId.toInt(),
                            indiceArticulo = 0,
                            sobre = sobre,
                            nombre = "Sin detalle",
                            costoCentavos = totalCentavosSobre,
                            tipoDetalle = "SIN_DETALLE"
                        )
                        pedidoCostoLineaDao.agregarLinea(lineaFallback)
                    } else {
                        val centavosRepartidos = com.example.gestor_deudores.data.utils.repartirProporcional(totalCentavosSobre, pesos)
                        val lineasGuardar = mutableListOf<PedidoCostoLinea>()
                        candidatosSobre.forEachIndexed { i, cand ->
                            val cCentavos = centavosRepartidos[i]
                            if (cCentavos > 0L) {
                                lineasGuardar.add(
                                    PedidoCostoLinea(
                                        pedidoId = pedidoId.toInt(),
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
        }

        return pedidoId
    }

    @Transaction
    open suspend fun anularPedido(
        pedidoId: Int,
        devolverMontoUsd: Double,
        notaCancelacion: String,
        deudaDao: DeudaDao,
        distribucionAbonoDao: DistribucionAbonoDao
    ): Boolean {
        val pedido = obtenerPedidoPorId(pedidoId) ?: return false
        if (pedido.estado == "CANCELADO") return false

        // 1. Pedido -> CANCELADO
        val nuevoEstado = "CANCELADO"
        val nuevaNota = pedido.notas + "\n--- CANCELADO: $notaCancelacion"
        actualizarPedido(pedido.copy(estado = nuevoEstado, notas = nuevaNota))

        // 2. Identificar cargo y abonos (por ID o heurística)
        val deudasCliente = deudaDao.obtenerDeudasPorDeudorSync(pedido.deudorId)
        val deudasDelPedido = mutableListOf<Deuda>()
        
        val cargo = deudasCliente.find { it.pedidoId == pedidoId } ?: deudasCliente.find {
            it.tipo == TipoMovimiento.CARGO && (
                it.descripcion.contains("Pedido #${pedidoId}") || 
                it.tipoDeuda.contains("Pedido #${pedidoId}") || 
                (abs(it.montoInicial - pedido.totalUsd) < 0.005 && it.fechaMillis == pedido.fechaCreacionMillis)
            )
        }
        if (cargo != null) deudasDelPedido.add(cargo)

        val distribucionesPedido = distribucionAbonoDao.obtenerPorPedidoSync(pedidoId)
        val idsAbonosAsociados = distribucionesPedido.map { it.abonoId }.toSet()
        val abonos = deudasCliente.filter { 
            it.tipo == TipoMovimiento.ABONO && (it.pedidoId == pedidoId || idsAbonosAsociados.contains(it.id))
        }
        deudasDelPedido.addAll(abonos)

        // Marcar todos como ANULADA
        for (d in deudasDelPedido) {
            deudaDao.actualizarDeuda(d.copy(estado = EstadoDeuda.ANULADA))
        }

        // 3. Crear Devolución si corresponde
        if (devolverMontoUsd > 0.0) {
            val formatoFecha = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val fechaStr = formatoFecha.format(Date())
            
            val devolucionDeuda = Deuda(
                idDeudor = pedido.deudorId,
                montoInicial = devolverMontoUsd,
                montoRestante = 0.0,
                tipoDeuda = "Devolución Abono",
                fecha = fechaStr,
                fechaMillis = System.currentTimeMillis(),
                tipo = TipoMovimiento.DEVOLUCION,
                numCuotas = 1,
                frecuencia = "MENSUAL",
                rol = "PAGO",
                descripcion = "Devolución por anulación de Pedido #${pedidoId}",
                estado = EstadoDeuda.ACTIVO,
                pedidoId = pedidoId
            )
            val idDevolucion = deudaDao.agregarDeuda(devolucionDeuda).toInt()

            var totalMat = 0.0
            var totalTrans = 0.0
            var totalIns = 0.0
            var totalMiPago = 0.0
            var totalGan = 0.0
            var totalMontoUsd = 0.0
            
            for (dist in distribucionesPedido) {
                totalMat += dist.material
                totalTrans += dist.transporte
                totalIns += dist.insumos
                totalMiPago += dist.miPago
                totalGan += dist.ganancia
                totalMontoUsd += dist.montoUsd
            }
            
            if (totalMontoUsd <= 0.0) {
                val prop = if (pedido.totalUsd > 0.0) devolverMontoUsd / pedido.totalUsd else 1.0
                totalMat = (pedido.costoPiezaBaseUsd * prop).redondear2()
                totalTrans = (pedido.costoPasajeUsd * prop).redondear2()
                totalIns = (pedido.costoInsumosUsd * prop).redondear2()
                totalGan = (devolverMontoUsd - (totalMat + totalTrans + totalIns)).coerceAtLeast(0.0).redondear2()
            } else {
                val factor = devolverMontoUsd / totalMontoUsd
                totalMat = (totalMat * factor).redondear2()
                totalTrans = (totalTrans * factor).redondear2()
                totalIns = (totalIns * factor).redondear2()
                totalMiPago = (totalMiPago * factor).redondear2()
                totalGan = (devolverMontoUsd - (totalMat + totalTrans + totalIns + totalMiPago)).coerceAtLeast(0.0).redondear2()
            }
            
            val reversoDist = DistribucionAbono(
                abonoId = idDevolucion,
                pedidoId = pedidoId,
                tipoAbono = TipoMovimiento.DEVOLUCION,
                montoUsd = -devolverMontoUsd,
                material = -totalMat,
                transporte = -totalTrans,
                insumos = -totalIns,
                miPago = -totalMiPago,
                ganancia = -totalGan,
                origen = "REVERSO",
                fechaMillis = System.currentTimeMillis()
            )
            distribucionAbonoDao.agregarDistribucion(reversoDist)
        }

        return true
    }
}
