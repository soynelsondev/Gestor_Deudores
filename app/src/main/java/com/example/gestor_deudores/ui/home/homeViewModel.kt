package com.example.gestor_deudores.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.DeudaDao
import com.example.gestor_deudores.data.database.Deudor
import com.example.gestor_deudores.data.database.DeudorDao
import com.example.gestor_deudores.data.utils.EstadoCobro
import com.example.gestor_deudores.data.utils.calcularEstadoCobro
import android.content.Context
import com.example.gestor_deudores.data.api.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.gestor_deudores.data.database.DistribucionAbono
import com.example.gestor_deudores.data.database.PerfilNegocio
import com.example.gestor_deudores.data.database.PerfilNegocioDao
import com.example.gestor_deudores.data.utils.redondear2
import kotlinx.coroutines.flow.first

data class DeudorDetalle(
    val deudor: Deudor,
    val deuda: Deuda,
    val montoRestante: Double,
    val estadoCobro: EstadoCobro
)

enum class Pestaña{
    PENDIENTES,
    HISTORIAL,
    ARCHIVADOS
}

sealed class ResultadoEliminacionDeudor {
    object Exito : ResultadoEliminacionDeudor()
    data class Bloqueado(
        val deudor: Deudor,
        val deudasCount: Int,
        val pedidosCount: Int
    ) : ResultadoEliminacionDeudor()
}

data class FilaCargaRapida(
    val nombre: String,
    val apellido: String = "",
    val cedula: String = "",
    val telf: String = "",
    val montoPendienteUsd: Double,
    val fechaOriginalStr: String = ""
)

data class DuplicadoCoincidencia(
    val filaInput: FilaCargaRapida,
    val deudorExistente: Deudor
)

sealed class ResultadoCargaRapida {
    data class Exito(val creadosCount: Int, val asociadosCount: Int) : ResultadoCargaRapida()
    data class DuplicadosDetectados(val coincidencias: List<DuplicadoCoincidencia>) : ResultadoCargaRapida()
    data class Error(val mensaje: String) : ResultadoCargaRapida()
}

class HomeViewModel(
    private val dao: DeudorDao,
    private val dao2: DeudaDao,
    private val perfilDao: PerfilNegocioDao,
    private val pedidoDao: com.example.gestor_deudores.data.database.PedidoDao? = null,
    private val distribucionAbonoDao: com.example.gestor_deudores.data.database.DistribucionAbonoDao? = null
) : ViewModel() {

    val listaDeudores = dao.obtenerDeudores().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val perfilNegocio = perfilDao.obtenerPerfil().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PerfilNegocio()
    )

    fun guardarPerfilNegocio(nuevoPerfil: PerfilNegocio) {
        viewModelScope.launch {
            perfilDao.guardarPerfil(nuevoPerfil)
        }
    }

    private val _textoBusqueda = MutableStateFlow("")
    val textoBusqueda = _textoBusqueda.asStateFlow()
    private val _pestañaActual = MutableStateFlow(Pestaña.PENDIENTES)
    val pestañaActual = _pestañaActual.asStateFlow()

    // --- ESTADOS Y LÓGICA DE TASA BCV Y MONEDA DE VISTA ---
    private val _precioDolarBCV = MutableStateFlow(0.0)
    val precioDolarBCV = _precioDolarBCV.asStateFlow()
    
    // Alias para la tasa global
    val tasaBcvActual = _precioDolarBCV.asStateFlow()

    private val _monedaVista = MutableStateFlow("USD") // "USD" o "VES"
    val monedaVista = _monedaVista.asStateFlow()

    private val _fechaTasaBCV = MutableStateFlow("Pendiente")
    val fechaTasaBCV = _fechaTasaBCV.asStateFlow()

    private val _cargandoTasa = MutableStateFlow(false)
    val cargandoTasa = _cargandoTasa.asStateFlow()

    private val _errorTasa = MutableStateFlow<String?>(null)
    val errorTasa = _errorTasa.asStateFlow()

    fun iniciarTasaBCV(contexto: Context) {
        val prefs = contexto.getSharedPreferences("TasasZubli", Context.MODE_PRIVATE)
        val ultimoDolarStr = prefs.getString("ultimoDolar", "0.0") ?: "0.0"
        _precioDolarBCV.value = ultimoDolarStr.toDoubleOrNull() ?: 0.0
        _monedaVista.value = prefs.getString("monedaVista", "USD") ?: "USD"
        _fechaTasaBCV.value = prefs.getString("ultimaFecha", "Sin actualizar") ?: "Sin actualizar"

        actualizarTasaBCV(contexto)
    }

    fun cambiarMonedaVista(nuevaMoneda: String, contexto: Context) {
        _monedaVista.value = nuevaMoneda
        val prefs = contexto.getSharedPreferences("TasasZubli", Context.MODE_PRIVATE)
        prefs.edit().putString("monedaVista", nuevaMoneda).apply()
    }

    fun actualizarTasaBCV(contexto: Context) {
        viewModelScope.launch {
            _cargandoTasa.value = true
            _errorTasa.value = null
            try {
                val dolar = RetrofitClient.apiService.obtenerDolarOficial()
                val tasaPromedio = dolar.promedio
                _precioDolarBCV.value = tasaPromedio

                val formato = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
                val fechaActual = formato.format(Date())
                _fechaTasaBCV.value = fechaActual

                val prefs = contexto.getSharedPreferences("TasasZubli", Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("ultimoDolar", tasaPromedio.toString())
                    .putString("ultimaFecha", fechaActual)
                    .apply()
            } catch (e: Exception) {
                _errorTasa.value = "Sin internet: Usando última tasa guardada"
            } finally {
                _cargandoTasa.value = false
            }
        }
    }

    fun actualizarBuscador(nuevoTexto: String){
        _textoBusqueda.value   = nuevoTexto
    }
    // Archivar en lugar de borrar
    fun archivarDeudor(deudor: Deudor) {
        viewModelScope.launch {
            val deudorArchivado = deudor.copy(archivado = true)
            dao.actualizarDeudor(deudorArchivado)
        }
    }

    // Restaurar deudor
    fun restaurarDeudor(deudor: Deudor) {
        viewModelScope.launch {
            val deudorRestaurado = deudor.copy(archivado = false)
            dao.actualizarDeudor(deudorRestaurado)
        }
    }

    // Si de verdad quieres borrar (solo en Archivados) - Valida que no tenga deudas ni pedidos
    fun intentarEliminarDeudorDefinitivamente(
        deudor: Deudor,
        onResultado: (ResultadoEliminacionDeudor) -> Unit = {}
    ) {
        viewModelScope.launch {
            val deudasCliente = dao2.obtenerDeudasPorDeudorSync(deudor.id)
            val pedidosCliente = pedidoDao?.obtenerPedidosConCliente()?.first()?.filter { it.deudorId == deudor.id } ?: emptyList()

            if (deudasCliente.isEmpty() && pedidosCliente.isEmpty()) {
                dao2.eliminarDeudasDeUsuario(deudor.id)
                dao.eliminarDeudorSeguro(deudor.id)
                onResultado(ResultadoEliminacionDeudor.Exito)
            } else {
                onResultado(
                    ResultadoEliminacionDeudor.Bloqueado(
                        deudor = deudor,
                        deudasCount = deudasCliente.size,
                        pedidosCount = pedidosCliente.size
                    )
                )
            }
        }
    }

    fun eliminarDeudorDefinitivamente(deudor: Deudor) {
        intentarEliminarDeudorDefinitivamente(deudor)
    }

    fun borrarTodosLosDatos() {
        viewModelScope.launch {
            val todosLosDeudores = dao.obtenerDeudores().first()
            todosLosDeudores.forEach { deudor ->
                dao2.eliminarDeudasDeUsuario(deudor.id)
            }
            pedidoDao?.obtenerPedidosSinLineasSync()?.forEach { pedido ->
                pedidoDao.eliminarPedido(pedido)
            }
            todosLosDeudores.forEach { deudor ->
                dao.eliminarDeudor(deudor)
            }
        }
    }

    fun procesarCargaRapida(
        filas: List<FilaCargaRapida>,
        permitirAsociarExistente: Boolean = false,
        onResultado: (ResultadoCargaRapida) -> Unit
    ) {
        viewModelScope.launch {
            if (filas.isEmpty()) {
                onResultado(ResultadoCargaRapida.Error("La lista de clientes está vacía"))
                return@launch
            }

            val deudoresActuales = dao.obtenerDeudores().first()
            val coincidencias = mutableListOf<DuplicadoCoincidencia>()

            if (!permitirAsociarExistente) {
                for (fila in filas) {
                    val coincide = deudoresActuales.find { d ->
                        (d.telf.isNotBlank() && d.telf == fila.telf) ||
                        (d.cedula.isNotBlank() && d.cedula == fila.cedula) ||
                        ("${d.nombre} ${d.apellido}".lowercase().trim() == "${fila.nombre} ${fila.apellido}".lowercase().trim())
                    }
                    if (coincide != null) {
                        coincidencias.add(DuplicadoCoincidencia(fila, coincide))
                    }
                }

                if (coincidencias.isNotEmpty()) {
                    onResultado(ResultadoCargaRapida.DuplicadosDetectados(coincidencias))
                    return@launch
                }
            }

            var creados = 0
            var asociados = 0

            val formatoFecha = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val fechaHoyStr = formatoFecha.format(Date())

            for (fila in filas) {
                val deudorExistente = deudoresActuales.find { d ->
                    (d.telf.isNotBlank() && d.telf == fila.telf) ||
                    (d.cedula.isNotBlank() && d.cedula == fila.cedula) ||
                    ("${d.nombre} ${d.apellido}".lowercase().trim() == "${fila.nombre} ${fila.apellido}".lowercase().trim())
                }

                val deudorIdTarget: Int
                if (deudorExistente != null && permitirAsociarExistente) {
                    deudorIdTarget = deudorExistente.id
                    asociados++
                } else {
                    val nuevoDeudor = Deudor(
                        nombre = fila.nombre.ifBlank { "Cliente" },
                        apellido = fila.apellido,
                        cedula = fila.cedula,
                        telf = fila.telf,
                        archivado = false
                    )
                    deudorIdTarget = dao.agregarDeudor(nuevoDeudor).toInt()
                    creados++
                }

                val fechaUso = fila.fechaOriginalStr.ifBlank { fechaHoyStr }
                val fechaMillisUso = try {
                    formatoFecha.parse(fechaUso)?.time ?: System.currentTimeMillis()
                } catch (e: Exception) {
                    System.currentTimeMillis()
                }

                val nuevaDeudaAnterior = Deuda(
                    idDeudor = deudorIdTarget,
                    montoInicial = fila.montoPendienteUsd,
                    montoRestante = fila.montoPendienteUsd,
                    tipoDeuda = "Cuenta Anterior / Cuaderno",
                    fecha = fechaUso,
                    fechaMillis = fechaMillisUso,
                    tipo = com.example.gestor_deudores.data.database.TipoMovimiento.CARGO,
                    numCuotas = 1,
                    frecuencia = "MENSUAL",
                    rol = "CLIENTE",
                    descripcion = "Carga inicial rápida desde libreta/cuaderno",
                    estado = com.example.gestor_deudores.data.database.EstadoDeuda.PENDIENTE,
                    origenCuenta = com.example.gestor_deudores.data.database.OrigenCuenta.CARTERA_ANTERIOR
                )
                dao2.agregarDeuda(nuevaDeudaAnterior)
            }

            onResultado(ResultadoCargaRapida.Exito(creados, asociados))
        }
    }
    
    // --- NUEVO: Obtener el historial completo de UNA sola persona ---
    fun obtenerHistorialDeudor(idDeudor: Int) = dao2.obtenerDeudasPorDeudor(idDeudor)


    // buscadore de deudores
    val deudorFiltrados = combine(
        listaDeudores,
        _textoBusqueda,
        _pestañaActual,
        dao2.obtenerTodasLasDeudas()
    ){ listaDeDeudores: List<Deudor>, texto: String, pestaña: Pestaña, listaDeDeudas: List<Deuda> -> // <-- ¡LA SOLUCIÓN ESTÁ AQUÍ!

        // 1. Primero filtramos por el buscador de texto y por el estado de archivado
        val filtradosPorTextoYArchivo = listaDeDeudores.filter { deudor ->
            // Filtro de archivado
            val coincideArchivo = if (pestaña == Pestaña.ARCHIVADOS) {
                deudor.archivado // Si estamos en archivados, solo mostramos los archivados
            } else {
                !deudor.archivado // Si no, mostramos solo los activos
            }
            
            // Filtro de texto
            val coincideTexto = if (texto.isBlank()) true else {
                deudor.nombre.contains(texto, ignoreCase = true) ||
                deudor.apellido.contains(texto, ignoreCase = true)
            }
            
            coincideArchivo && coincideTexto
        }

        // 2. Preparamos una lista vacía para guardar nuestras cajas
        val listaListaParaLaUI = mutableListOf<DeudorDetalle>()

        // 3. Revisamos deudor por deudor para armar su paquete
        for (deudor in filtradosPorTextoYArchivo) {

            // Buscamos sus deudas y calculamos el total
            val deudasDeEstaPersona = listaDeDeudas.filter { it.idDeudor == deudor.id }

            // Tomamos la deuda más reciente para mostrar en la tarjeta
            val deudaPrincipal = deudasDeEstaPersona.lastOrNull { it.rol != "PAGO" } 
                ?: deudasDeEstaPersona.lastOrNull()
            
            // Si no tiene deuda (ej. recién creado), le creamos una ficticia para que igual se muestre
            val deudaParaMostrar = deudaPrincipal ?: Deuda(idDeudor = deudor.id, montoInicial = 0.0, montoRestante = 0.0, tipoDeuda = "Sin registro", fecha = "", rol = "CLIENTE", descripcion = "", estado = "")

            // Calculamos matemáticamente las cuotas y vencimientos usando nuestro nuevo archivo CobroUtils
            val estadoCobro = calcularEstadoCobro(deudasDeEstaPersona)

            val perteneceAPestaña = when (pestaña) {
                Pestaña.PENDIENTES -> estadoCobro.saldo > 0.0
                Pestaña.HISTORIAL -> estadoCobro.saldo <= 0.0
                Pestaña.ARCHIVADOS -> true // En archivados ya filtramos antes
            }

            // Si pertenece a la pestaña seleccionada, armamos la caja y la guardamos en la lista
            if (perteneceAPestaña) {
                listaListaParaLaUI.add(
                    DeudorDetalle(
                        deudor = deudor,
                        deuda = deudaParaMostrar,
                        montoRestante = estadoCobro.saldo,
                        estadoCobro = estadoCobro // <-- Agregamos el cálculo
                    )
                )
            }
        }

        // --- ORDEN DE PRIORIDAD (La magia de la urgencia) ---
        // 1. Vencidos arriba
        // 2. Si no están vencidos, ordenamos por fecha de próximo vencimiento
        val listaOrdenada = listaListaParaLaUI.sortedWith(compareByDescending<DeudorDetalle> { 
            it.estadoCobro.vencida 
        }.thenBy { 
            it.estadoCobro.proximoVencimientoMillis ?: Long.MAX_VALUE 
        })

        // 4. Entregamos la lista final llena de cajas
        listaOrdenada

    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )


    fun cambiarPestaña(nuevaPestaña: Pestaña){
        _pestañaActual.value = nuevaPestaña
    }

    fun registrarAbono(
        deudor: Deudor,
        montoAbono: Double,
        tipoAbonoExplicit: String? = null,
        pedidoIdExplicit: Int? = null
    ) {
        viewModelScope.launch {
            val fechaActual = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

            val pedidosCliente = if (pedidoDao != null) {
                pedidoDao.obtenerPedidosConCliente().first()
                    .filter { it.deudorId == deudor.id && it.estado.uppercase() != "CANCELADO" }
                    .sortedBy { it.fechaCreacionMillis }
            } else emptyList()

            val tipoFinal = tipoAbonoExplicit ?: if (pedidosCliente.isNotEmpty()) "VENTA_PEDIDO" else "COBRO_MANUAL"

            val pedidoAsignado = if (tipoFinal == "VENTA_PEDIDO") {
                if (pedidoIdExplicit != null) {
                    pedidosCliente.find { it.id == pedidoIdExplicit }
                } else if (pedidosCliente.isNotEmpty()) {
                    pedidosCliente.first()
                } else null
            } else null

            val nuevoAbono = Deuda(
                idDeudor = deudor.id,
                montoInicial = 0.0,
                montoRestante = -montoAbono,
                tipoDeuda = "Abono / Pago Parcial",
                fecha = fechaActual,
                fechaMillis = System.currentTimeMillis(),
                tipo = com.example.gestor_deudores.data.database.TipoMovimiento.ABONO,
                descripcion = "Abono registrado desde la pantalla principal",
                rol = "PAGO",
                estado = com.example.gestor_deudores.data.database.EstadoDeuda.ACTIVO,
                pedidoId = pedidoAsignado?.id
            )

            val abonoId = dao2.agregarDeuda(nuevoAbono).toInt()

            if (distribucionAbonoDao != null) {
                if (tipoFinal == "VENTA_PEDIDO" && pedidoAsignado != null) {
                    val prop = if (pedidoAsignado.totalUsd > 0.0) montoAbono / pedidoAsignado.totalUsd else 1.0
                    val mat = (pedidoAsignado.costoPiezaBaseUsd * prop).redondear2()
                    val trans = (pedidoAsignado.costoPasajeUsd * prop).redondear2()
                    val ins = (pedidoAsignado.costoInsumosUsd * prop).redondear2()
                    val gan = (montoAbono - (mat + trans + ins)).coerceAtLeast(0.0).redondear2()

                    val distribucion = DistribucionAbono(
                        abonoId = abonoId,
                        pedidoId = pedidoAsignado.id,
                        tipoAbono = "VENTA_PEDIDO",
                        montoUsd = montoAbono,
                        material = mat,
                        transporte = trans,
                        insumos = ins,
                        miPago = 0.0,
                        ganancia = gan,
                        origen = "EXACTO",
                        fechaMillis = System.currentTimeMillis()
                    )
                    distribucionAbonoDao.agregarDistribucion(distribucion)
                } else if (tipoFinal == "NO_AFECTA") {
                    val distribucion = DistribucionAbono(
                        abonoId = abonoId,
                        pedidoId = null,
                        tipoAbono = "NO_AFECTA",
                        montoUsd = montoAbono,
                        material = 0.0,
                        transporte = 0.0,
                        insumos = 0.0,
                        miPago = 0.0,
                        ganancia = 0.0,
                        origen = "EXACTO",
                        fechaMillis = System.currentTimeMillis()
                    )
                    distribucionAbonoDao.agregarDistribucion(distribucion)
                } else {
                    val distribucion = DistribucionAbono(
                        abonoId = abonoId,
                        pedidoId = null,
                        tipoAbono = "COBRO_MANUAL",
                        montoUsd = montoAbono,
                        material = 0.0,
                        transporte = 0.0,
                        insumos = 0.0,
                        miPago = 0.0,
                        ganancia = 0.0,
                        origen = "SIN_REPARTO",
                        fechaMillis = System.currentTimeMillis()
                    )
                    distribucionAbonoDao.agregarDistribucion(distribucion)
                }
            }
        }
    }

}

