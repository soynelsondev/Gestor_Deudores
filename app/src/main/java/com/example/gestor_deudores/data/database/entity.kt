package com.example.gestor_deudores.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "deudores")
data class Deudor(
    @PrimaryKey(autoGenerate = true)
    var id: Int = 0,
    val nombre: String,
    val apellido: String,
    val cedula: String,
    val telf: String,
    var archivado: Boolean = false
)

@Entity(
    tableName = "Tabla_Deuda",
    foreignKeys = [
        ForeignKey(
            entity = Deudor::class,
            parentColumns = ["id"],
            childColumns = ["idDeudor"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["idDeudor"]),
        Index(value = ["pedidoId"])
    ]
)
data class Deuda(
    @PrimaryKey(autoGenerate = true)
    var id: Int = 0,
    val idDeudor: Int,
    val montoInicial: Double,
    val montoRestante: Double,
    val tipoDeuda: String,
    val fecha: String,
    val rol: String,
    val descripcion: String,
    val estado: String,
    var tipo: String = TipoMovimiento.CARGO,
    var numCuotas: Int = 1,
    var frecuencia: String = "MENSUAL",
    var fechaMillis: Long = 0L,
    var pedidoId: Int? = null,
    var origenCuenta: String = OrigenCuenta.SIN_CLASIFICAR
)

object OrigenCuenta {
    const val PEDIDO = "PEDIDO"
    const val CARTERA_ANTERIOR = "CARTERA_ANTERIOR"
    const val OTRO = "OTRO"
    const val SIN_CLASIFICAR = "SIN_CLASIFICAR"
}

object TipoMovimiento {
    const val CARGO = "CARGO"
    const val ABONO = "ABONO"
    const val DEVOLUCION = "DEVOLUCION"
}

object EstadoDeuda {
    const val PENDIENTE = "Pendiente" // Representa una deuda vigente
    const val ACTIVO = "Activo"       // Representa un abono vigente
    const val EN_MORA = "En Mora"
    const val ANULADA = "Anulado"     // Estado único para cuando se anula un pedido/deuda (nuevo)
    const val CANCELADA_ANTIGUA = "Cancelado" // Retrocompatibilidad (se trata como anulada)
}

// Filtro SQL centralizado para ignorar deudas o abonos anulados
const val FILTRO_ESTADO_VIGENTE = "estado NOT IN ('${EstadoDeuda.CANCELADA_ANTIGUA}','${EstadoDeuda.ANULADA}')"
