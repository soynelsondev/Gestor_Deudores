package com.example.gestor_deudores.ui.Resumen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gestor_deudores.data.database.CuentaBancaria
import com.example.gestor_deudores.data.database.CuentaBancariaDao
import com.example.gestor_deudores.data.database.Deuda
import com.example.gestor_deudores.data.database.DeudaDao
import com.example.gestor_deudores.data.database.Deudor
import com.example.gestor_deudores.data.database.DeudorDao
import com.example.gestor_deudores.data.database.PedidoConCliente
import com.example.gestor_deudores.data.database.PedidoDao
import com.example.gestor_deudores.data.database.PlantillaCotizacion
import com.example.gestor_deudores.data.database.PlantillaDao
import com.example.gestor_deudores.data.database.DistribucionAbono
import com.example.gestor_deudores.data.database.DistribucionAbonoDao
import com.example.gestor_deudores.data.database.Gasto
import com.example.gestor_deudores.data.database.GastoConCategoria
import com.example.gestor_deudores.data.database.GastoDao
import com.example.gestor_deudores.data.database.Retiro
import com.example.gestor_deudores.data.database.CategoriaGasto
import com.example.gestor_deudores.data.database.MovimientoCuenta
import com.example.gestor_deudores.data.database.MovimientoCuentaDao
import com.example.gestor_deudores.data.utils.obtenerFechaMillisValida
import com.example.gestor_deudores.data.utils.redondear2
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

enum class PeriodoFiltro {
    HOY,
    ESTA_SEMANA,
    ESTE_MES,
    MES_ANTERIOR,
    ULTIMOS_3_MESES,
    TODO_EL_HISTORICO
}

data class FondoInsumoItem(
    val id: String,
    val nombre: String,
    val montoUsd: Double,
    val porcentajeDelTotal: Float,
    val icono: String,
    val colorHex: String
)

data class DesglosePagoItem(
    val concepto: String,
    val montoUsd: Double,
    val porcentaje: Float,
    val subItems: List<DesglosePagoItem> = emptyList() // NUEVO: Para el menú desplegable (Acordeón)
)

data class DesglosePagoIndividual(
    val idDeuda: Int, // -1 para Consolidado Total
    val clienteNombre: String,
    val montoTotalAbonoUsd: Double,
    val fechaStr: String,
    val desgloseItems: List<DesglosePagoItem>
)

data class AlertaFinanciera(
    val titulo: String,
    val mensaje: String,
    val nivel: String // "INFO", "WARNING", "DANGER"
)

data class ConfiguracionCostos(
    val pctTextil: Float = 32.5f,  // Ej: $3.90 en $12
    val pctPasaje: Float = 8.3f,   // Ej: $1.00 en $12
    val pctInsumos: Float = 15.0f, // Ej: $1.80 en $12
    val pctGanancia: Float = 44.2f  // Ej: $5.30 en $12
)

data class ResumenUiState(
    val cargando: Boolean = false,
    val periodoSeleccionado: PeriodoFiltro = PeriodoFiltro.ESTE_MES,
    val monedaVista: String = "USD", // "USD" o "VES"
    val tasaBcv: Double = 0.0,
    val ingresosCobradosUsd: Double = 0.0,
    val fondoReposicionUsd: Double = 0.0,
    val gananciaNetaUsd: Double = 0.0,
    val porCobrarUsd: Double = 0.0,
    val fondosInsumos: List<FondoInsumoItem> = emptyList(),
    val cuentasBancarias: List<CuentaBancaria> = emptyList(),
    val listaAbonosDesglose: List<DesglosePagoIndividual> = emptyList(),
    val abonoSeleccionadoIndex: Int = 0,
    val configuracionCostos: ConfiguracionCostos = ConfiguracionCostos(),
    val pedidosRecibidosCount: Int = 0,
    val pedidosProduccionCount: Int = 0,
    val pedidosListosCount: Int = 0,
    val pedidosEntregadosCount: Int = 0,
    val alertasFinancieras: List<AlertaFinanciera> = emptyList(),
    val topProductos: List<Pair<String, Int>> = emptyList(),
    
    // Métricas del Mes Anterior (para el Cuadro Contable del PDF)
    val ingresosCobradosMesAnterior: Double = 0.0,
    val gananciaNetaMesAnterior: Double = 0.0,
    val costoPasajesUsd: Double = 0.0,
    val costoInsumosUsd: Double = 0.0,
    val costoPasajesMesAnterior: Double = 0.0,
    val costoInsumosMesAnterior: Double = 0.0,
    
    // Perfil del Negocio (para el Encabezado Personalizado del PDF)
    val perfilNegocio: com.example.gestor_deudores.data.database.PerfilNegocio = com.example.gestor_deudores.data.database.PerfilNegocio(),
    
    // Métricas de Fase 2 (Sobres, Gastos del Taller, Ganancia Libre vs Neta, Retiros)
    val gananciaLibreUsd: Double = 0.0,
    val sinRepartirUsd: Double = 0.0,
    val gastosTallerUsd: Double = 0.0,
    val comprasInsumosUsd: Double = 0.0,
    val disponibleParaRetirarUsd: Double = 0.0,
    val listaGastos: List<GastoConCategoria> = emptyList(),
    val listaRetiros: List<Retiro> = emptyList(),
    val listaCategorias: List<CategoriaGasto> = emptyList(),

    // Métricas de Secciones 8, 9, 11 y 12 (Cuentas, Proyección, Antigüedad de Cartera y Puntualidad)
    val movimientosCuenta: List<MovimientoCuenta> = emptyList(),
    val proyeccionCobros: com.example.gestor_deudores.data.utils.ProyeccionCobrosPagos = com.example.gestor_deudores.data.utils.ProyeccionCobrosPagos(0.0, 0.0, 0.0, 0.0, emptyList(), emptyList()),
    val antiguedadCartera: com.example.gestor_deudores.data.utils.GrupoAntiguedadCartera = com.example.gestor_deudores.data.utils.GrupoAntiguedadCartera(0.0, 0, 0.0, 0, 0.0, 0, 0.0, 0, 100.0)
) {
    val abonoSeleccionado: DesglosePagoIndividual?
        get() = if (listaAbonosDesglose.isNotEmpty() && abonoSeleccionadoIndex in listaAbonosDesglose.indices) {
            listaAbonosDesglose[abonoSeleccionadoIndex]
        } else null
}

const val USAR_LINEAS_EN_RADIOGRAFIA = true

private data class DatosDbCombinados(
    val deudas: List<Deuda>,
    val deudores: List<Deudor>,
    val pedidos: List<PedidoConCliente>,
    val plantillas: List<PlantillaCotizacion>,
    val cuentas: List<CuentaBancaria>,
    val distribuciones: List<DistribucionAbono>,
    val gastos: List<GastoConCategoria>,
    val retiros: List<Retiro>,
    val categorias: List<CategoriaGasto>,
    val movimientos: List<MovimientoCuenta>,
    val lineasCosto: List<com.example.gestor_deudores.data.database.PedidoCostoLinea> = emptyList(),
    val perfil: com.example.gestor_deudores.data.database.PerfilNegocio?
)

private data class FiltrosUiCombinados(
    val periodo: PeriodoFiltro,
    val moneda: String,
    val tasa: Double,
    val abonoIdx: Int,
    val configCostos: ConfiguracionCostos
)

class ResumenViewModel(
    private val deudaDao: DeudaDao,
    private val deudorDao: DeudorDao,
    private val pedidoDao: PedidoDao,
    private val plantillaDao: PlantillaDao,
    private val cuentaBancariaDao: CuentaBancariaDao,
    private val perfilDao: com.example.gestor_deudores.data.database.PerfilNegocioDao,
    private val distribucionAbonoDao: DistribucionAbonoDao,
    private val gastoDao: GastoDao,
    private val movimientoCuentaDao: MovimientoCuentaDao,
    private val pedidoCostoLineaDao: com.example.gestor_deudores.data.database.PedidoCostoLineaDao? = null
) : ViewModel() {

    // --- ACCIONES DE COMPRAS, GASTOS DEL TALLER Y RETIROS (FASE 2) ---
    fun agregarGasto(
        categoriaId: Int,
        descripcion: String,
        montoUsd: Double,
        moneda: String = "USD",
        montoOriginal: Double = 0.0,
        tasa: Double = 0.0,
        cuentaId: Int? = null,
        proveedor: String? = null
    ) {
        viewModelScope.launch {
            val nuevoGasto = Gasto(
                categoriaId = categoriaId,
                descripcion = descripcion.trim(),
                montoUsd = montoUsd.redondear2(),
                moneda = moneda,
                montoOriginal = montoOriginal,
                tasa = tasa,
                cuentaId = cuentaId,
                proveedor = proveedor?.trim()
            )
            gastoDao.agregarGasto(nuevoGasto)
        }
    }

    fun eliminarGasto(gasto: GastoConCategoria) {
        viewModelScope.launch {
            val g = Gasto(
                id = gasto.id,
                categoriaId = gasto.categoriaId,
                descripcion = gasto.descripcion,
                montoUsd = gasto.montoUsd,
                moneda = gasto.moneda,
                montoOriginal = gasto.montoOriginal,
                tasa = gasto.tasa,
                cuentaId = gasto.cuentaId,
                proveedor = gasto.proveedor,
                fechaMillis = gasto.fechaMillis
            )
            gastoDao.eliminarGasto(g)
        }
    }

    fun agregarRetiro(
        montoUsd: Double,
        moneda: String = "USD",
        montoOriginal: Double = 0.0,
        tasa: Double = 0.0,
        cuentaId: Int? = null,
        nota: String = ""
    ) {
        viewModelScope.launch {
            val nuevoRetiro = Retiro(
                montoUsd = montoUsd.redondear2(),
                moneda = moneda,
                montoOriginal = montoOriginal,
                tasa = tasa,
                cuentaId = cuentaId,
                nota = nota.trim()
            )
            gastoDao.agregarRetiro(nuevoRetiro)
        }
    }

    fun eliminarRetiro(retiro: Retiro) {
        viewModelScope.launch {
            gastoDao.eliminarRetiro(retiro)
        }
    }

    private val abonosEnProcesoGuardado = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (pedidoCostoLineaDao != null) {
                    com.example.gestor_deudores.data.utils.recuperarLineasPedidosExistentes(
                        pedidoDao = pedidoDao,
                        plantillaDao = plantillaDao,
                        pedidoCostoLineaDao = pedidoCostoLineaDao
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("ResumenViewModel", "Error al auto-recuperar líneas de pedidos existentes", e)
            }
        }
    }

    private val _periodoSeleccionado = MutableStateFlow(PeriodoFiltro.ESTE_MES)
    val periodoSeleccionado = _periodoSeleccionado.asStateFlow()

    private val _monedaVista = MutableStateFlow("USD")
    val monedaVista = _monedaVista.asStateFlow()

    private val _tasaBcv = MutableStateFlow(0.0)
    val tasaBcv = _tasaBcv.asStateFlow()

    private val _abonoSeleccionadoIndex = MutableStateFlow(0)
    val abonoSeleccionadoIndex = _abonoSeleccionadoIndex.asStateFlow()

    private val _configuracionCostos = MutableStateFlow(ConfiguracionCostos())
    val configuracionCostos = _configuracionCostos.asStateFlow()

    fun actualizarTasaBcv(tasa: Double) {
        _tasaBcv.value = tasa
    }

    fun cambiarPeriodo(nuevoPeriodo: PeriodoFiltro) {
        _periodoSeleccionado.value = nuevoPeriodo
        _abonoSeleccionadoIndex.value = 0
    }

    fun cambiarMonedaVista(nuevaMoneda: String) {
        _monedaVista.value = nuevaMoneda
    }

    fun seleccionarAbono(index: Int) {
        _abonoSeleccionadoIndex.value = index
    }

    fun guardarConfiguracionCostos(pctTextil: Float, pctPasaje: Float, pctInsumos: Float, pctGanancia: Float) {
        _configuracionCostos.value = ConfiguracionCostos(
            pctTextil = pctTextil.coerceIn(1f, 90f),
            pctPasaje = pctPasaje.coerceIn(0f, 50f),
            pctInsumos = pctInsumos.coerceIn(0f, 50f),
            pctGanancia = pctGanancia.coerceIn(1f, 90f)
        )
    }

    // --- ACCIONES DE GESTIÓN DE CUENTAS BANCARIAS / BILLETERAS ---
    fun agregarCuentaBancaria(
        nombre: String,
        tipo: String,
        moneda: String,
        saldoInicial: Double,
        institucion: String? = null,
        alias: String? = null,
        uso: String? = null,
        metaUsd: Double? = null,
        datosDePago: String? = null,
        color: String? = null,
        icono: String? = null
    ) {
        viewModelScope.launch {
            val saldoInitRed = saldoInicial.redondear2()
            val nuevaCuenta = CuentaBancaria(
                nombre = nombre.trim(),
                tipo = tipo,
                moneda = moneda,
                saldoActual = saldoInitRed,
                saldoInicial = saldoInitRed,
                institucion = institucion?.trim()?.ifBlank { null },
                alias = alias?.trim()?.ifBlank { null },
                uso = uso?.trim()?.ifBlank { null },
                metaUsd = metaUsd?.takeIf { it > 0.0 }?.redondear2(),
                datosDePago = datosDePago?.trim()?.ifBlank { null },
                color = color,
                icono = icono
            )
            val cuentaId = cuentaBancariaDao.agregarCuenta(nuevaCuenta).toInt()

            if (saldoInitRed != 0.0) {
                val movInicial = MovimientoCuenta(
                    cuentaId = cuentaId,
                    tipo = "SALDO_INICIAL",
                    monto = saldoInitRed,
                    moneda = moneda,
                    concepto = "Saldo inicial",
                    referenciaTipo = "SALDO_INICIAL"
                )
                movimientoCuentaDao.agregarMovimiento(movInicial)
            }
        }
    }

    fun editarCuentaBancaria(cuentaActualizada: CuentaBancaria) {
        viewModelScope.launch {
            cuentaBancariaDao.actualizarCuenta(cuentaActualizada)
        }
    }

    fun archivarCuentaBancaria(cuenta: CuentaBancaria) {
        viewModelScope.launch {
            cuentaBancariaDao.actualizarCuenta(cuenta.copy(activa = false))
        }
    }

    fun desarchivarCuentaBancaria(cuenta: CuentaBancaria) {
        viewModelScope.launch {
            cuentaBancariaDao.actualizarCuenta(cuenta.copy(activa = true))
        }
    }

    fun registrarIngresoCuenta(
        cuenta: CuentaBancaria,
        monto: Double,
        concepto: String,
        referenciaPago: String? = null,
        comprobanteRuta: String? = null
    ) {
        viewModelScope.launch {
            val montoRed = Math.abs(monto).redondear2()
            if (montoRed <= 0) return@launch

            val mov = MovimientoCuenta(
                cuentaId = cuenta.id,
                tipo = "ABONO",
                monto = montoRed,
                moneda = cuenta.moneda,
                concepto = concepto.trim().ifBlank { "Ingreso de dinero" },
                referenciaTipo = "ABONO",
                referenciaPago = referenciaPago?.trim()?.ifBlank { null },
                comprobanteRuta = comprobanteRuta
            )
            movimientoCuentaDao.agregarMovimiento(mov)

            val movsActuales = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuenta.id)
            val saldoCalculado = (cuenta.saldoInicial + movsActuales.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            cuentaBancariaDao.actualizarCuenta(cuenta.copy(saldoActual = saldoCalculado))
        }
    }

    fun registrarGastoCuenta(
        cuenta: CuentaBancaria,
        monto: Double,
        concepto: String,
        referenciaPago: String? = null,
        comprobanteRuta: String? = null
    ) {
        viewModelScope.launch {
            val montoRed = Math.abs(monto).redondear2()
            if (montoRed <= 0) return@launch

            val movsPrevios = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuenta.id)
            val saldoDisponible = (cuenta.saldoInicial + movsPrevios.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            if (montoRed > saldoDisponible) return@launch // Bloqueo de seguridad: Evita saldo negativo

            val mov = MovimientoCuenta(
                cuentaId = cuenta.id,
                tipo = "GASTO",
                monto = -montoRed,
                moneda = cuenta.moneda,
                concepto = concepto.trim().ifBlank { "Gasto / Salida de dinero" },
                referenciaTipo = "GASTO",
                referenciaPago = referenciaPago?.trim()?.ifBlank { null },
                comprobanteRuta = comprobanteRuta
            )
            movimientoCuentaDao.agregarMovimiento(mov)

            val movsActuales = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuenta.id)
            val saldoCalculado = (cuenta.saldoInicial + movsActuales.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            cuentaBancariaDao.actualizarCuenta(cuenta.copy(saldoActual = saldoCalculado))
        }
    }

    fun transferirEntreCuentas(
        cuentaOrigen: CuentaBancaria,
        cuentaDestino: CuentaBancaria,
        montoOrigen: Double,
        montoDestino: Double,
        tasaUsada: Double = 0.0,
        concepto: String = "",
        referenciaPago: String? = null
    ) {
        viewModelScope.launch {
            val montoOrigRed = Math.abs(montoOrigen).redondear2()
            val montoDestRed = Math.abs(montoDestino).redondear2()
            if (montoOrigRed <= 0 || montoDestRed <= 0) return@launch

            val movsOrigenPrevios = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuentaOrigen.id)
            val saldoOrigenDisponible = (cuentaOrigen.saldoInicial + movsOrigenPrevios.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            if (montoOrigRed > saldoOrigenDisponible) return@launch // Bloqueo de seguridad: Evita saldo negativo

            val conceptoOrigen = "Transferencia hacia ${cuentaDestino.nombre}" + if (concepto.isNotBlank()) " · ${concepto.trim()}" else ""
            val conceptoDestino = "Transferencia desde ${cuentaOrigen.nombre}" + if (concepto.isNotBlank()) " · ${concepto.trim()}" else ""

            val movSalida = MovimientoCuenta(
                cuentaId = cuentaOrigen.id,
                tipo = "TRANSFERENCIA_SALIDA",
                monto = -montoOrigRed,
                moneda = cuentaOrigen.moneda,
                tasa = tasaUsada,
                concepto = conceptoOrigen,
                referenciaTipo = "TRANSFERENCIA",
                referenciaId = cuentaDestino.id,
                referenciaPago = referenciaPago?.trim()?.ifBlank { null }
            )
            val movSalidaId = movimientoCuentaDao.agregarMovimiento(movSalida).toInt()

            val movEntrada = MovimientoCuenta(
                cuentaId = cuentaDestino.id,
                tipo = "TRANSFERENCIA_ENTRADA",
                monto = montoDestRed,
                moneda = cuentaDestino.moneda,
                tasa = tasaUsada,
                concepto = conceptoDestino,
                referenciaTipo = "TRANSFERENCIA",
                referenciaId = movSalidaId,
                referenciaPago = referenciaPago?.trim()?.ifBlank { null }
            )
            movimientoCuentaDao.agregarMovimiento(movEntrada)

            val movsOrigen = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuentaOrigen.id)
            val saldoOrigCalculado = (cuentaOrigen.saldoInicial + movsOrigen.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            cuentaBancariaDao.actualizarCuenta(cuentaOrigen.copy(saldoActual = saldoOrigCalculado))

            val movsDestino = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuentaDestino.id)
            val saldoDestCalculado = (cuentaDestino.saldoInicial + movsDestino.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            cuentaBancariaDao.actualizarCuenta(cuentaDestino.copy(saldoActual = saldoDestCalculado))
        }
    }

    fun ajustarSaldoCuenta(cuenta: CuentaBancaria, nuevoSaldo: Double, motivo: String) {
        viewModelScope.launch {
            val movsActuales = movimientoCuentaDao.obtenerMovimientosPorCuentaAscSync(cuenta.id)
            val saldoCalculado = (cuenta.saldoInicial + movsActuales.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            val nuevoSaldoRed = nuevoSaldo.redondear2()
            val dif = (nuevoSaldoRed - saldoCalculado).redondear2()

            if (dif != 0.0) {
                val mov = MovimientoCuenta(
                    cuentaId = cuenta.id,
                    tipo = "AJUSTE",
                    monto = dif,
                    moneda = cuenta.moneda,
                    concepto = "Ajuste: ${motivo.trim().ifBlank { "Reconciliación de saldo" }}",
                    referenciaTipo = "AJUSTE"
                )
                movimientoCuentaDao.agregarMovimiento(mov)
            }

            cuentaBancariaDao.actualizarCuenta(cuenta.copy(saldoActual = nuevoSaldoRed))
        }
    }

    fun eliminarCuentaBancaria(cuenta: CuentaBancaria) {
        viewModelScope.launch {
            cuentaBancariaDao.eliminarCuenta(cuenta)
        }
    }

    private val lineasCostoFlow: StateFlow<List<com.example.gestor_deudores.data.database.PedidoCostoLinea>> =
        pedidoCostoLineaDao?.obtenerTodas()?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    // Combined Flow 1: Base de datos
    private val datosDbFlow = combine(
        deudaDao.obtenerTodasLasDeudas(),
        deudorDao.obtenerDeudores(),
        pedidoDao.obtenerPedidosConCliente(),
        plantillaDao.obtenerTodasLasPlantillas(),
        cuentaBancariaDao.obtenerTodasLasCuentas(),
        distribucionAbonoDao.obtenerTodas(),
        gastoDao.obtenerTodosLosGastos(),
        gastoDao.obtenerTodosLosRetiros(),
        gastoDao.obtenerCategoriasActivas(),
        movimientoCuentaDao.obtenerTodosLosMovimientos(),
        lineasCostoFlow
    ) { flows ->
        @Suppress("UNCHECKED_CAST")
        DatosDbCombinados(
            deudas = flows[0] as List<Deuda>,
            deudores = flows[1] as List<Deudor>,
            pedidos = flows[2] as List<PedidoConCliente>,
            plantillas = flows[3] as List<PlantillaCotizacion>,
            cuentas = flows[4] as List<CuentaBancaria>,
            distribuciones = flows[5] as List<DistribucionAbono>,
            gastos = flows[6] as List<GastoConCategoria>,
            retiros = flows[7] as List<Retiro>,
            categorias = flows[8] as List<CategoriaGasto>,
            movimientos = flows[9] as List<MovimientoCuenta>,
            lineasCosto = flows[10] as List<com.example.gestor_deudores.data.database.PedidoCostoLinea>,
            perfil = null
        )
    }

    // Combined Flow 2: Filtros de UI
    private val filtrosUiFlow = combine(
        _periodoSeleccionado,
        _monedaVista,
        _tasaBcv,
        _abonoSeleccionadoIndex,
        _configuracionCostos
    ) { periodo, moneda, tasa, abonoIdx, config ->
        FiltrosUiCombinados(periodo, moneda, tasa, abonoIdx, config)
    }

    // Combined Flow Final: Cerebro de cálculo completo
    val uiState: StateFlow<ResumenUiState> = combine(
        datosDbFlow,
        filtrosUiFlow,
        perfilDao.obtenerPerfil()
    ) { dbData, filtros, perfil ->
        val deudas = dbData.deudas
        val deudores = dbData.deudores
        val pedidos = dbData.pedidos
        val plantillas = dbData.plantillas
        val cuentas = dbData.cuentas

        val periodo = filtros.periodo
        val moneda = filtros.moneda
        val tasa = filtros.tasa
        val abonoIdx = filtros.abonoIdx
        val config = filtros.configCostos

        val rangoMillis = calcularRangoMillis(periodo)
        val inicioMillis = rangoMillis.first
        val finMillis = rangoMillis.second

        // 1. Filtrado de deudas / abonos por fecha de período
        val deudasEnPeriodo = deudas.filter { deuda ->
            val fechaValida = obtenerFechaMillisValida(deuda)
            fechaValida in inicioMillis..finMillis
        }

        // 2. Cálculo de Ingresos Cobrados (Suma de abonos reales netos de devoluciones, excluyendo abonos personales NO_AFECTA)
        val abonosEnPeriodo = deudasEnPeriodo.filter { deuda ->
            if (deuda.tipo != com.example.gestor_deudores.data.database.TipoMovimiento.ABONO) return@filter false
            val dist = dbData.distribuciones.find { it.abonoId == deuda.id }
            dist?.tipoAbono != "NO_AFECTA"
        }
        val devolucionesEnPeriodo = deudasEnPeriodo.filter { it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION }
        
        val totalAbonosPuros = abonosEnPeriodo.sumOf { Math.abs(it.montoRestante) }.redondear2()
        val totalDevoluciones = devolucionesEnPeriodo.sumOf { it.montoInicial }.redondear2()
        val ingresosCobradosUsd = (totalAbonosPuros - totalDevoluciones).redondear2()

        // 3. Cálculo de Cuentas por Cobrar Pendientes en la calle
        val cargosActivos = deudas.filter { 
            it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.CARGO && 
            it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.CANCELADA_ANTIGUA && 
            it.estado != com.example.gestor_deudores.data.database.EstadoDeuda.ANULADA 
        }
        val todosLosCargos = deudas.filter { it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.CARGO }
        val totalCargosUsd = cargosActivos.sumOf { it.montoInicial }.redondear2()
        val totalAbonosHistoricosUsd = deudas.filter { it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.ABONO }.sumOf { Math.abs(it.montoRestante) }.redondear2()
        val totalDevolucionesHistoricasUsd = deudas.filter { it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION }.sumOf { Math.abs(it.montoInicial) }.redondear2()
        val abonoNetoHistorico = (totalAbonosHistoricosUsd - totalDevolucionesHistoricasUsd).redondear2()
        
        val porCobrarUsd = (totalCargosUsd - abonoNetoHistorico).coerceAtLeast(0.0).redondear2()

        // 4. Sumar Distribución de Abonos de distribucion_abonos o calcular fallback para abonos huérfanos sin distribución
        var asignadoMaterialUsd = 0.0
        var asignadoTransporteUsd = 0.0
        var asignadoInsumosUsd = 0.0
        var asignadoMiPagoUsd = 0.0
        var gananciaLibreUsd = 0.0
        var sinRepartirUsd = 0.0

        val todosLosMovimientosDineroEnPeriodo = mutableListOf<Deuda>()
        todosLosMovimientosDineroEnPeriodo.addAll(abonosEnPeriodo)
        todosLosMovimientosDineroEnPeriodo.addAll(devolucionesEnPeriodo)

        for (abono in todosLosMovimientosDineroEnPeriodo) {
            val esDevolucion = abono.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION
            val montoAbonoBase = if (esDevolucion) abono.montoInicial else Math.abs(abono.montoRestante)
            val montoAbono = if (esDevolucion) -montoAbonoBase else montoAbonoBase
            val distExistente = dbData.distribuciones.find { it.abonoId == abono.id }

            if (distExistente != null && (distExistente.origen == "SIN_REPARTO" || distExistente.tipoAbono == "COBRO_MANUAL")) {
                // Cobros manuales / cuentas anteriores sin reparto
                sinRepartirUsd += montoAbono
            } else if (distExistente != null && (distExistente.tipoAbono == "NO_AFECTA" || distExistente.tipoAbono == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION || distExistente.origen == "EXACTO" || distExistente.origen == "REVERSO")) {
                // Abonos especiales, editados manualmente, devoluciones o guardados exactos
                asignadoMaterialUsd += distExistente.material
                asignadoTransporteUsd += distExistente.transporte
                asignadoInsumosUsd += distExistente.insumos
                asignadoMiPagoUsd += distExistente.miPago
                gananciaLibreUsd += distExistente.ganancia
            } else {
                // Búsqueda del pedido: primero por pedidoId explícito en la distribución guardada, luego por coincidencia de cargo del cliente (incluyendo deudas pagadas)
                val pedidoFotografia = if (distExistente?.pedidoId != null) {
                    pedidos.find { it.id == distExistente.pedidoId }
                } else {
                    val cargoOriginal = todosLosCargos.find { it.idDeudor == abono.idDeudor && it.tipoDeuda != "Abono / Pago Parcial" }
                    pedidos.find { it.deudorId == abono.idDeudor && cargoOriginal != null && kotlin.math.abs(it.totalUsd - cargoOriginal.montoInicial) < 0.005 }
                        ?: pedidos.find { it.deudorId == abono.idDeudor && kotlin.math.abs(it.totalUsd - montoAbono) < 0.005 }
                }

                val mat: Double
                val trans: Double
                val ins: Double
                val gan: Double
                val origenStr: String

                if (pedidoFotografia != null && (pedidoFotografia.costoPiezaBaseUsd > 0.0 || pedidoFotografia.costoInsumosUsd > 0.0)) {
                    val prop = if (pedidoFotografia.totalUsd > 0.0) montoAbono / pedidoFotografia.totalUsd else 1.0
                    mat = (pedidoFotografia.costoPiezaBaseUsd * prop).redondear2()
                    trans = (pedidoFotografia.costoPasajeUsd * prop).redondear2()
                    ins = (pedidoFotografia.costoInsumosUsd * prop).redondear2()
                    gan = (montoAbono - (mat + trans + ins)).coerceAtLeast(0.0).redondear2()
                    origenStr = "EXACTO"
                } else {
                    mat = (montoAbono * (config.pctTextil / 100.0)).redondear2()
                    trans = (montoAbono * (config.pctPasaje / 100.0)).redondear2()
                    ins = (montoAbono * (config.pctInsumos / 100.0)).redondear2()
                    gan = (montoAbono - (mat + trans + ins)).coerceAtLeast(0.0).redondear2()
                    origenStr = "ESTIMADO"
                }

                asignadoMaterialUsd += mat
                asignadoTransporteUsd += trans
                asignadoInsumosUsd += ins
                gananciaLibreUsd += gan

                val abonoIdAuto = abono.id
                val pedidoIdAuto = pedidoFotografia?.id
                val fechaAuto = obtenerFechaMillisValida(abono)
                
                // Si es un abono suelto sin distribuir (que no sea devolución), le creamos su distribucion diferida
                if (!esDevolucion && distExistente == null && abonoIdAuto !in abonosEnProcesoGuardado) {
                    abonosEnProcesoGuardado.add(abonoIdAuto)
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val distAuto = DistribucionAbono(
                                abonoId = abonoIdAuto,
                                pedidoId = pedidoIdAuto,
                                tipoAbono = "VENTA_PEDIDO",
                                montoUsd = montoAbono,
                                material = mat,
                                transporte = trans,
                                insumos = ins,
                                miPago = 0.0,
                                ganancia = gan,
                                origen = origenStr,
                                fechaMillis = fechaAuto
                            )
                            distribucionAbonoDao.agregarDistribucion(distAuto)
                        } catch (e: Exception) {
                            // Ignorar si ya existe
                        } finally {
                            abonosEnProcesoGuardado.remove(abonoIdAuto)
                        }
                    }
                }
            }
        }

        asignadoMaterialUsd = asignadoMaterialUsd.redondear2()
        asignadoTransporteUsd = asignadoTransporteUsd.redondear2()
        asignadoInsumosUsd = asignadoInsumosUsd.redondear2()
        asignadoMiPagoUsd = asignadoMiPagoUsd.redondear2()
        gananciaLibreUsd = gananciaLibreUsd.redondear2()

        // Compras de insumos y Gastos del Taller del período
        val gastosEnPeriodo = dbData.gastos.filter { it.fechaMillis in inicioMillis..finMillis }
        val comprasMaterialUsd = gastosEnPeriodo.filter { it.sobreAsociado == "MATERIAL" }.sumOf { it.montoUsd }.redondear2()
        val comprasTransporteUsd = gastosEnPeriodo.filter { it.sobreAsociado == "TRANSPORTE" }.sumOf { it.montoUsd }.redondear2()
        val comprasInsumosUsd = gastosEnPeriodo.filter { it.sobreAsociado == "INSUMOS" }.sumOf { it.montoUsd }.redondear2()
        val comprasInsumosTotalUsd = (comprasMaterialUsd + comprasTransporteUsd + comprasInsumosUsd).redondear2()

        // Saldo disponible por sobre = asignado acumulado - compras del sobre (Sección 7)
        val disponibleMaterialUsd = (asignadoMaterialUsd - comprasMaterialUsd).redondear2()
        val disponibleTransporteUsd = (asignadoTransporteUsd - comprasTransporteUsd).redondear2()
        val disponibleInsumosUsd = (asignadoInsumosUsd - comprasInsumosUsd).redondear2()

        val gastosTallerUsd = gastosEnPeriodo.filter { it.categoriaTipo == "GASTO_TALLER" }.sumOf { it.montoUsd }.redondear2()
        val gananciaNetaUsd = (gananciaLibreUsd - gastosTallerUsd).coerceAtLeast(0.0).redondear2()

        // Retiros acumulados y Disponible para Retirar (Sección 9)
        val retirosEnPeriodo = dbData.retiros.filter { it.fechaMillis in inicioMillis..finMillis }
        val retirosAcumuladosUsd = retirosEnPeriodo.sumOf { it.montoUsd }.redondear2()
        val gananciaPendienteUsd = (gananciaNetaUsd - retirosAcumuladosUsd).coerceAtLeast(0.0).redondear2()

        val cajaUsd = cuentas.sumOf { cuenta ->
            val movsCuenta = dbData.movimientos.filter { it.cuentaId == cuenta.id }
            val saldoReal = (cuenta.saldoInicial + movsCuenta.filter { it.tipo != "SALDO_INICIAL" }.sumOf { it.monto }).redondear2()
            if (cuenta.moneda == "VES" && tasa > 0) saldoReal / tasa else saldoReal
        }.redondear2()
        val reservasUsd = (disponibleMaterialUsd.coerceAtLeast(0.0) + disponibleTransporteUsd.coerceAtLeast(0.0) + disponibleInsumosUsd.coerceAtLeast(0.0)).redondear2()
        val disponibleParaRetirarUsd = gananciaPendienteUsd.coerceAtMost((cajaUsd - reservasUsd).coerceAtLeast(0.0)).redondear2()

        val fondoReposicionTotalUsd = (disponibleMaterialUsd + disponibleTransporteUsd + disponibleInsumosUsd + asignadoMiPagoUsd).redondear2()

        // 5. Construcción del Carrusel de Sobres / Fondos de Insumos
        val totalFondos = if (ingresosCobradosUsd > 0) ingresosCobradosUsd else 1.0

        val fondoTextil = disponibleMaterialUsd
        val fondoPasajes = disponibleTransporteUsd
        val fondoTintasPapel = disponibleInsumosUsd
        val fondoGanancia = gananciaNetaUsd

        val fondosInsumosLista = mutableListOf(
            FondoInsumoItem(
                id = "textil",
                nombre = "Material Base (Sublimación, Rígidos, etc.)",
                montoUsd = fondoTextil,
                porcentajeDelTotal = (fondoTextil / totalFondos * 100).toFloat(),
                icono = "📦",
                colorHex = "#2196F3"
            ),
            FondoInsumoItem(
                id = "pasaje",
                nombre = "Pasajes & Transporte Logístico",
                montoUsd = fondoPasajes,
                porcentajeDelTotal = (fondoPasajes / totalFondos * 100).toFloat(),
                icono = "🚚",
                colorHex = "#4CAF50"
            ),
            FondoInsumoItem(
                id = "tintas",
                nombre = "Tintas, Papel & Insumos",
                montoUsd = fondoTintasPapel,
                porcentajeDelTotal = (fondoTintasPapel / totalFondos * 100).toFloat(),
                icono = "🖨️",
                colorHex = "#FF9800"
            ),
            FondoInsumoItem(
                id = "ganancia",
                nombre = "Ganancia Neta Libre",
                montoUsd = fondoGanancia,
                porcentajeDelTotal = (fondoGanancia / totalFondos * 100).toFloat(),
                icono = "💰",
                colorHex = "#9C27B0"
            )
        )

        if (sinRepartirUsd > 0.0) {
            fondosInsumosLista.add(
                FondoInsumoItem(
                    id = "sin_repartir",
                    nombre = "Sin repartir (cuentas anteriores)",
                    montoUsd = sinRepartirUsd,
                    porcentajeDelTotal = (sinRepartirUsd / totalFondos * 100).toFloat(),
                    icono = "📖",
                    colorHex = "#9E9E9E"
                )
            )
        }

        val fondosInsumos = fondosInsumosLista

        // 6. Radiografía de Abonos Recibidos (Opción 0: CONSOLIDADO TOTAL DE TODOS LOS CLIENTES)
        val listaAbonosDesglose = mutableListOf<DesglosePagoIndividual>()

        val subItemsAcumuladosMat = mutableListOf<com.example.gestor_deudores.data.utils.SubItemRadiografia>()
        val subItemsAcumuladosTrans = mutableListOf<com.example.gestor_deudores.data.utils.SubItemRadiografia>()
        val subItemsAcumuladosIns = mutableListOf<com.example.gestor_deudores.data.utils.SubItemRadiografia>()

        // Siguientes Opciones: Abonos y devoluciones individuales por cliente
        val listaMovimientos = mutableListOf<Deuda>()
        listaMovimientos.addAll(abonosEnPeriodo)
        listaMovimientos.addAll(devolucionesEnPeriodo)
        val abonosOrdenados = listaMovimientos.sortedByDescending { obtenerFechaMillisValida(it) }
        val abonosParaLista = abonosOrdenados.take(15)
        val listaAbonosIndividualesTmp = mutableListOf<DesglosePagoIndividual>()

        for (abono in abonosOrdenados) {
            val esDevolucion = abono.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION
            val cliente = deudores.find { it.id == abono.idDeudor }
            val baseName = if (cliente != null) "${cliente.nombre} ${cliente.apellido}" else "Cliente"
            val clienteNombre = if (esDevolucion) "❌ DEVOLUCIÓN: $baseName" else baseName
            val montoAbonoBase = if (esDevolucion) abono.montoInicial else Math.abs(abono.montoRestante)
            val montoAbono = (if (esDevolucion) -montoAbonoBase else montoAbonoBase).redondear2()

            val cargoOriginal = todosLosCargos.find { it.idDeudor == abono.idDeudor && it.tipoDeuda != "Abono / Pago Parcial" }
            val distExistente = dbData.distribuciones.find { it.abonoId == abono.id }
            val pedidoFotografia = if (distExistente?.pedidoId != null) {
                pedidos.find { it.id == distExistente.pedidoId }
            } else {
                pedidos.find { it.deudorId == abono.idDeudor && cargoOriginal != null && kotlin.math.abs(it.totalUsd - cargoOriginal.montoInicial) < 0.005 }
                    ?: pedidos.find { it.deudorId == abono.idDeudor && kotlin.math.abs(it.totalUsd - montoAbono) < 0.005 }
            }
            val pedidosCliente = pedidos.filter { it.deudorId == abono.idDeudor }

            val pTextil: Double
            val pPasaje: Double
            val pInsumo: Double
            val pGanancia: Double
            var nombreInsumoReal = "Insumo Base / Textil"

            if (distExistente != null && (distExistente.tipoAbono == "NO_AFECTA" || distExistente.tipoAbono == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION || distExistente.origen == "EXACTO" || distExistente.origen == "REVERSO")) {
                pTextil = distExistente.material
                pPasaje = distExistente.transporte
                pInsumo = distExistente.insumos
                pGanancia = distExistente.ganancia
                nombreInsumoReal = if (pedidoFotografia != null) {
                    "Pieza Base: ${pedidoFotografia.nombrePiezaBase}"
                } else if (pedidosCliente.size > 1) {
                    "Pieza Base: Múltiples Productos (${pedidosCliente.size})"
                } else {
                    "Pieza Base / Material"
                }
            } else if (pedidoFotografia != null && (pedidoFotografia.costoPiezaBaseUsd > 0 || pedidoFotografia.costoInsumosUsd > 0)) {
                val proporcion = if (pedidoFotografia.totalUsd > 0) montoAbono / pedidoFotografia.totalUsd else 1.0
                pTextil = (pedidoFotografia.costoPiezaBaseUsd * proporcion).redondear2()
                pPasaje = (pedidoFotografia.costoPasajeUsd * proporcion).redondear2()
                pInsumo = (pedidoFotografia.costoInsumosUsd * proporcion).redondear2()
                pGanancia = (montoAbono - (pTextil + pPasaje + pInsumo)).coerceAtLeast(0.0).redondear2()
                nombreInsumoReal = if (pedidosCliente.size > 1 && distExistente?.pedidoId == null) {
                    "Pieza Base: Múltiples Productos (${pedidosCliente.size})"
                } else {
                    "Pieza Base: ${pedidoFotografia.nombrePiezaBase}"
                }
            } else {
                pTextil = (montoAbono * (config.pctTextil / 100.0)).redondear2()
                pPasaje = (montoAbono * (config.pctPasaje / 100.0)).redondear2()
                pInsumo = (montoAbono * (config.pctInsumos / 100.0)).redondear2()
                pGanancia = (montoAbono - (pTextil + pPasaje + pInsumo)).coerceAtLeast(0.0).redondear2()
            }

            val lineasDelPedido = if (pedidoFotografia != null) {
                dbData.lineasCosto.filter { it.pedidoId == pedidoFotografia.id }
            } else if (pedidosCliente.isNotEmpty()) {
                val orderIdsCliente = pedidosCliente.map { it.id }
                dbData.lineasCosto.filter { it.pedidoId in orderIdsCliente }
            } else emptyList()

            val subItemsMat = com.example.gestor_deudores.data.utils.abrirSobre("MATERIAL", pTextil, lineasDelPedido)
            val subItemsTrans = com.example.gestor_deudores.data.utils.abrirSobre("TRANSPORTE", pPasaje, lineasDelPedido)
            val subItemsIns = com.example.gestor_deudores.data.utils.abrirSobre("INSUMOS", pInsumo, lineasDelPedido)

            subItemsAcumuladosMat.addAll(subItemsMat)
            subItemsAcumuladosTrans.addAll(subItemsTrans)
            subItemsAcumuladosIns.addAll(subItemsIns)

            if (abono in abonosParaLista) {
                val subItemsMatUi = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                    subItemsMat.map {
                        DesglosePagoItem(
                            concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                            montoUsd = it.montoUsd,
                            porcentaje = if (pTextil > 0) (it.montoUsd / pTextil * 100).toFloat() else 0f
                        )
                    }
                } else emptyList()

                val subItemsTransUi = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                    subItemsTrans.map {
                        DesglosePagoItem(
                            concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                            montoUsd = it.montoUsd,
                            porcentaje = if (pPasaje > 0) (it.montoUsd / pPasaje * 100).toFloat() else 0f
                        )
                    }
                } else emptyList()

                val subItemsInsUi = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                    subItemsIns.map {
                        DesglosePagoItem(
                            concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                            montoUsd = it.montoUsd,
                            porcentaje = if (pInsumo > 0) (it.montoUsd / pInsumo * 100).toFloat() else 0f
                        )
                    }
                } else {
                    if (pInsumo > 0) {
                        listOf(
                            DesglosePagoItem("Papel, Tintas y Empaque", (pInsumo * 0.40).redondear2(), 40f),
                            DesglosePagoItem("Impresión (DTF)", (pInsumo * 0.30).redondear2(), 30f),
                            DesglosePagoItem("Diseño & Extras", (pInsumo * 0.15).redondear2(), 15f),
                            DesglosePagoItem("Operatividad (Luz)", (pInsumo * 0.15).redondear2(), 15f)
                        )
                    } else emptyList()
                }

                listaAbonosIndividualesTmp.add(
                    DesglosePagoIndividual(
                        idDeuda = abono.id,
                        clienteNombre = clienteNombre,
                        montoTotalAbonoUsd = montoAbono,
                        fechaStr = abono.fecha,
                        desgloseItems = listOf(
                            DesglosePagoItem(nombreInsumoReal, pTextil, (pTextil / montoAbono * 100).toFloat(), subItemsMatUi),
                            DesglosePagoItem("Servicios & Logística", pPasaje, (pPasaje / montoAbono * 100).toFloat(), subItemsTransUi),
                            DesglosePagoItem("Costos Adicionales de Producción", pInsumo, (pInsumo / montoAbono * 100).toFloat(), subItemsInsUi),
                            DesglosePagoItem("Ganancia Neta Libre", pGanancia, (pGanancia / montoAbono * 100).toFloat())
                        )
                    )
                )
            }
        }

        // Opción 0: Consolidado de todos los abonos del período
        if (ingresosCobradosUsd > 0) {
            val subItemsConsolidadoMat = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                com.example.gestor_deudores.data.utils.consolidarSubItems("MATERIAL", asignadoMaterialUsd, subItemsAcumuladosMat).map {
                    DesglosePagoItem(
                        concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                        montoUsd = it.montoUsd,
                        porcentaje = if (asignadoMaterialUsd > 0) (it.montoUsd / asignadoMaterialUsd * 100).toFloat() else 0f
                    )
                }
            } else emptyList()

            val subItemsConsolidadoTrans = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                com.example.gestor_deudores.data.utils.consolidarSubItems("TRANSPORTE", asignadoTransporteUsd, subItemsAcumuladosTrans).map {
                    DesglosePagoItem(
                        concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                        montoUsd = it.montoUsd,
                        porcentaje = if (asignadoTransporteUsd > 0) (it.montoUsd / asignadoTransporteUsd * 100).toFloat() else 0f
                    )
                }
            } else emptyList()

            val subItemsConsolidadoIns = if (USAR_LINEAS_EN_RADIOGRAFIA) {
                com.example.gestor_deudores.data.utils.consolidarSubItems("INSUMOS", asignadoInsumosUsd, subItemsAcumuladosIns).map {
                    DesglosePagoItem(
                        concepto = it.nombre + if (it.sinDetalle) " (Sin detalle)" else "",
                        montoUsd = it.montoUsd,
                        porcentaje = if (asignadoInsumosUsd > 0) (it.montoUsd / asignadoInsumosUsd * 100).toFloat() else 0f
                    )
                }
            } else {
                if (asignadoInsumosUsd > 0) {
                    listOf(
                        DesglosePagoItem("Papel, Tintas y Empaque", (asignadoInsumosUsd * 0.40).redondear2(), 40f),
                        DesglosePagoItem("Impresión (DTF)", (asignadoInsumosUsd * 0.30).redondear2(), 30f),
                        DesglosePagoItem("Diseño & Extras", (asignadoInsumosUsd * 0.15).redondear2(), 15f),
                        DesglosePagoItem("Operatividad (Luz)", (asignadoInsumosUsd * 0.15).redondear2(), 15f)
                    )
                } else emptyList()
            }

            listaAbonosDesglose.add(
                DesglosePagoIndividual(
                    idDeuda = -1,
                    clienteNombre = "📊 TODOS LOS CLIENTES (${abonosEnPeriodo.size} pagos)",
                    montoTotalAbonoUsd = ingresosCobradosUsd,
                    fechaStr = "Consolidado Período",
                    desgloseItems = listOf(
                        DesglosePagoItem("Material Base (Sublimación/Rígidos)", asignadoMaterialUsd, (asignadoMaterialUsd / ingresosCobradosUsd * 100).toFloat(), subItemsConsolidadoMat),
                        DesglosePagoItem("Servicios & Logística", asignadoTransporteUsd, (asignadoTransporteUsd / ingresosCobradosUsd * 100).toFloat(), subItemsConsolidadoTrans),
                        DesglosePagoItem("Costos Adicionales de Producción", asignadoInsumosUsd, (asignadoInsumosUsd / ingresosCobradosUsd * 100).toFloat(), subItemsConsolidadoIns),
                        DesglosePagoItem("Ganancia Neta Libre", gananciaLibreUsd, (gananciaLibreUsd / ingresosCobradosUsd * 100).toFloat())
                    )
                )
            )
        }

        listaAbonosDesglose.addAll(listaAbonosIndividualesTmp)

        // 7. Estadísticas de Estado de Pedidos
        val pedidosEnPeriodo = pedidos.filter { it.fechaCreacionMillis in inicioMillis..finMillis }
        val recCount = pedidosEnPeriodo.count { it.estado.uppercase() == "RECIBIDO" }
        val prodCount = pedidosEnPeriodo.count { it.estado.uppercase() == "EN_PRODUCCION" }
        val lisCount = pedidosEnPeriodo.count { it.estado.uppercase() == "LISTO" }
        val entCount = pedidosEnPeriodo.count { it.estado.uppercase() == "ENTREGADO" }

        // Top Productos
        val topProds = pedidosEnPeriodo.groupBy { it.producto }
            .mapValues { entry -> entry.value.sumOf { it.cantidad } }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        // Análisis de Clientes (Auditoría para el Asesor y el PDF)
        // Agrupamos la deuda actual de cada cliente en la calle
        val deudaPorCliente = cargosActivos.groupBy { it.idDeudor }
            .mapValues { entry -> 
                val abonosCliente = deudas.filter { it.idDeudor == entry.key && it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.ABONO }.sumOf { Math.abs(it.montoRestante) }
                val devolucionesCliente = deudas.filter { it.idDeudor == entry.key && it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION }.sumOf { Math.abs(it.montoInicial) }
                entry.value.sumOf { it.montoInicial } - (abonosCliente - devolucionesCliente) 
            }
            .filterValues { it > 0.0 }
            
        val clienteMasDeudorEntry = deudaPorCliente.maxByOrNull { it.value }
        val clienteMasDeudor = deudores.find { it.id == clienteMasDeudorEntry?.key }
        
        // Agrupamos el pago (abonos) recibido por cliente en este período
        val pagosPorCliente = abonosEnPeriodo.groupBy { it.idDeudor }
            .mapValues { entry -> entry.value.sumOf { Math.abs(it.montoRestante) } }
            
        val clienteVipEntry = pagosPorCliente.maxByOrNull { it.value }
        val clienteVip = deudores.find { it.id == clienteVipEntry?.key }

        // Cálculo de Métricas del Mes Anterior (para Comparativa Intermensual)
        val (inicioMesAntMillis, finMesAntMillis) = calcularRangoMillis(PeriodoFiltro.MES_ANTERIOR)
        val abonosMesAnt = deudas.filter { 
            it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.ABONO && obtenerFechaMillisValida(it) in inicioMesAntMillis..finMesAntMillis 
        }
        val devMesAnt = deudas.filter { 
            it.tipo == com.example.gestor_deudores.data.database.TipoMovimiento.DEVOLUCION && obtenerFechaMillisValida(it) in inicioMesAntMillis..finMesAntMillis 
        }
        val ingresosMesAntUsd = abonosMesAnt.sumOf { Math.abs(it.montoRestante) } - devMesAnt.sumOf { Math.abs(it.montoInicial) }
        val pctGananciaActual = if (ingresosCobradosUsd > 0) (gananciaNetaUsd / ingresosCobradosUsd) else 0.40
        val gananciaMesAntUsd = ingresosMesAntUsd * pctGananciaActual
        val pasajesMesAntUsd = ingresosMesAntUsd * (config.pctPasaje / 100.0)
        val insumosMesAntUsd = ingresosMesAntUsd * ((config.pctTextil + config.pctInsumos) / 100.0)

        // 8. Alertas de Salud Financiera (Asesor Zubli Inteligente - Números Puros)
        val alertas = com.example.gestor_deudores.data.utils.AsesorZubliUtils.generarConsejos(
            ingresosCobradosUsd = ingresosCobradosUsd,
            gananciaNetaUsd = gananciaNetaUsd,
            porCobrarUsd = porCobrarUsd,
            costoPasajesUsd = fondoPasajes,
            costoInsumosUsd = fondoTintasPapel,
            topProductos = topProds,
            clienteMasDeudorNombre = clienteMasDeudor?.let { "${it.nombre} ${it.apellido}" },
            clienteMasDeudorMonto = clienteMasDeudorEntry?.value ?: 0.0,
            clienteVipNombre = clienteVip?.let { "${it.nombre} ${it.apellido}" },
            clienteVipMonto = clienteVipEntry?.value ?: 0.0,
            gananciaNetaMesAnterior = gananciaMesAntUsd,
            ingresosCobradosMesAnterior = ingresosMesAntUsd,
            costoPasajesMesAnterior = pasajesMesAntUsd,
            costoInsumosMesAnterior = insumosMesAntUsd
        )

        val proyeccionCobros = com.example.gestor_deudores.data.utils.calcularProyeccionCobros(deudas, deudores)
        val antiguedadCartera = com.example.gestor_deudores.data.utils.calcularAntiguedadCartera(deudas)

        ResumenUiState(
            cargando = false,
            periodoSeleccionado = periodo,
            monedaVista = moneda,
            tasaBcv = tasa,
            ingresosCobradosUsd = ingresosCobradosUsd,
            fondoReposicionUsd = fondoReposicionTotalUsd,
            gananciaNetaUsd = gananciaNetaUsd,
            gananciaLibreUsd = gananciaLibreUsd,
            sinRepartirUsd = sinRepartirUsd,
            gastosTallerUsd = gastosTallerUsd,
            comprasInsumosUsd = comprasInsumosTotalUsd,
            disponibleParaRetirarUsd = disponibleParaRetirarUsd,
            porCobrarUsd = porCobrarUsd,
            fondosInsumos = fondosInsumos,
            cuentasBancarias = cuentas,
            listaAbonosDesglose = listaAbonosDesglose,
            abonoSeleccionadoIndex = abonoIdx.coerceIn(0, (listaAbonosDesglose.size - 1).coerceAtLeast(0)),
            configuracionCostos = config,
            pedidosRecibidosCount = recCount,
            pedidosProduccionCount = prodCount,
            pedidosListosCount = lisCount,
            pedidosEntregadosCount = entCount,
            alertasFinancieras = alertas,
            topProductos = topProds,
            listaGastos = dbData.gastos,
            listaRetiros = dbData.retiros,
            listaCategorias = dbData.categorias,
            ingresosCobradosMesAnterior = ingresosMesAntUsd,
            gananciaNetaMesAnterior = gananciaMesAntUsd,
            costoPasajesUsd = fondoPasajes,
            costoInsumosUsd = fondoTintasPapel,
            costoPasajesMesAnterior = pasajesMesAntUsd,
            costoInsumosMesAnterior = insumosMesAntUsd,
            perfilNegocio = perfil ?: com.example.gestor_deudores.data.database.PerfilNegocio(),
            movimientosCuenta = dbData.movimientos,
            proyeccionCobros = proyeccionCobros,
            antiguedadCartera = antiguedadCartera
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ResumenUiState(cargando = true)
    )

    fun calcularRangoMillis(periodo: PeriodoFiltro): Pair<Long, Long> {
        val cal = Calendar.getInstance() // Zona horaria local del teléfono
        val finMillis = System.currentTimeMillis()

        return when (periodo) {
            PeriodoFiltro.HOY -> {
                cal.timeInMillis = finMillis
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, finMillis)
            }
            PeriodoFiltro.ESTA_SEMANA -> {
                // Ir al lunes de esta semana
                cal.timeInMillis = finMillis
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, finMillis)
            }
            PeriodoFiltro.ESTE_MES -> {
                cal.timeInMillis = finMillis
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, finMillis)
            }
            PeriodoFiltro.MES_ANTERIOR -> {
                cal.timeInMillis = finMillis
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val inicioAnterior = cal.timeInMillis

                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                Pair(inicioAnterior, cal.timeInMillis)
            }
            PeriodoFiltro.ULTIMOS_3_MESES -> {
                cal.timeInMillis = finMillis
                cal.add(Calendar.MONTH, -3)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                Pair(cal.timeInMillis, finMillis)
            }
            PeriodoFiltro.TODO_EL_HISTORICO -> {
                Pair(0L, Long.MAX_VALUE)
            }
        }
    }
}
