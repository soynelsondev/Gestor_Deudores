# 📑 DOCUMENTACIÓN TÉCNICA Y MANUAL DE USO DEL PROYECTO
## **Gestor Financiero y de Producción para Talleres y Comercios**

---

## 📌 1. PROPÓSITO DEL PROYECTO

**Gestor Financiero y de Producción** es una aplicación móvil nativa para Android diseñada específicamente para **talleres de estampado, sublimación, bordado, confección, cuadros, llaveros, impresión y comercios de producción personalizada**.

### ¿Qué problema resuelve?
1. **Separación de Dinero de Materia Prima vs. Ganancia Real**: En los negocios de producción personalizada, cuando un cliente paga un adelanto o abono, gran parte de ese dinero pertenece a las camisetas, tazas, madera, resina, telas, tintas o envíos. Si el emprendedor gasta ese dinero como ganancia, el taller se queda sin capital para reponer insumos. La app separa automáticamente cada cobro en **Sobres de Insumos** y calcula la **Ganancia Neta Real** y el dinero **Disponible para Retirar**.
2. **Control Multimoneda (USD y Bolívares VES)**: Permite registrar cuentas en Dólares ($) y Bolívares (Bs) a la tasa oficial del BCV, realizando conversiones en tiempo real sin mezclar monedas.
3. **Gestión de Cuentas Bancarias y Billeteras (Sistema Zubli)**: Mantiene el saldo corrido en tiempo real de cada banco, pago móvil o caja de efectivo, permitiendo realizar extractos en CSV, transferencias entre cuentas y ajustes contables transparentes.
4. **Desglose de Pedidos de Producción**: Controla el ciclo de vida de los pedidos por ítems individuales con sus variantes (tallas, colores), texto de estampado, notas y fotografías vinculadas por producto.
5. **Cuentas por Cobrar y Cobros en Cascada ("Mis Cobros")**: Elimina la duplicación de cobranzas imputando los abonos globales del cliente a sus compras pendientes en orden cronológico.

---

## 🏗️ 2. ARQUITECTURA DEL SISTEMA Y PATRÓN MVVM

El proyecto está construido siguiendo los principios de la **Android Modern App Architecture**:
* **Patrón de Arquitectura**: **MVVM (Model-View-ViewModel)** estricto.
  * **View (`ui/`)**: Compuesta exclusivamente por composables de **Jetpack Compose**. Es 100% declarativa, reactiva y libre de lógica de negocio o cálculos financieros.
  * **ViewModel (`ui/*ViewModel.kt`)**: Actúa como el cerebro. Administra el estado de la UI (`StateFlow`), maneja corrutinas (`viewModelScope`), aplica reglas financieras y se comunica con la capa de datos.
  * **Model / Data (`data/`)**: Capa de datos administrada mediante **Room Database (v34)** con entidades Kotlin, DAOs y migraciones atómicas.

### Stack Tecnológico
* **Lenguaje**: Kotlin 1.9+
* **UI Toolkit**: Jetpack Compose con Material Design 3
* **Base de Datos**: Room Persistence Library v34
* **Asincronía & Flujos**: Kotlin Coroutines & `StateFlow` / `Flow`
* **Navegación**: Jetpack Compose Navigation
* **Exportación de Datos**: Generador de reportes PDF (`PdfDocument`) y CSV

---

## 🗄️ 3. ESQUEMA DE BASE DE DATOS Y MIGRACIONES (Room v34)

La base de datos Room (`DeudaDataBase.kt`) gestiona las siguientes entidades principales:

### Entidades y Tablas Principales

| Entidad / Tabla | Propósito | Campos Clave |
| :--- | :--- | :--- |
| `Deudor` (`deudores`) | Perfil del cliente | `id`, `nombre`, `apellido`, `cedula`, `telefono` |
| `Deuda` (`Tabla_Deuda`) | Registro financiero de cargos y abonos | `id`, `idDeudor`, `montoInicial`, `montoRestante`, `tipo`, `descripcion`, `estado`, `fechaMillis` |
| `CuentaBancaria` (`cuentas_bancarias`) | Bancos, billeteras y cajas de efectivo | `id`, `nombre`, `tipo`, `moneda`, `saldoInicial`, `uso`, `metaUsd`, `datosDePago`, `activa` |
| `MovimientoCuenta` (`movimientos_cuenta`) | Historial de transacciones bancarias | `id`, `cuentaId`, `monto`, `montoUsd`, `concepto`, `tipo`, `referenciaPago`, `fechaMillis` |
| `Pedido` (`pedidos`) | Órdenes de trabajo del taller | `id`, `deudorId`, `producto`, `cantidad`, `precioUnitarioUsd`, `totalUsd`, `estado`, `notas`, `costoPiezaBaseUsd`, `costoPasajeUsd`, `costoInsumosUsd` |
| `PedidoCostoLinea` (`pedido_costo_lineas`) | **[NUEVO v34]** Desglose de insumos por pedido | `id`, `pedidoId` (FK CASCADE), `indiceArticulo`, `sobre`, `nombre`, `costoCentavos`, `tipoDetalle` |
| `DistribucionAbono` (`distribucion_abonos`) | Desglose de ingresos en sobres de insumos | `id`, `abonoId` (UNIQUE), `pedidoId`, `montoUsd`, `material`, `transporte`, `insumos`, `miPago`, `ganancia`, `origen` |
| `Gasto` (`gastos`) | Compras de insumos y gastos operativos | `id`, `categoriaGastoId`, `montoUsd`, `monedaOriginal`, `montoOriginal`, `descripcion`, `fechaMillis` |
| `Retiro` (`retiros`) | Retiros de ganancia del dueño | `id`, `montoUsd`, `nota`, `fechaMillis` |
| `PlantillaCotizacion` (`plantillas_cotizacion`) | Presupuestos y costos base | `id`, `nombrePlantilla`, `precioPaquetePieza`, `costoTransporte`, `costosAdicionalesJson`, `escalasPrecioJson` |

### Historial de Migraciones Atómicas de Room
1. **`MIGRATION_31_32`**: Convierte de forma segura el saldo anterior de las cuentas en `saldoInicial` sin alterar transacciones pasadas.
2. **`MIGRATION_32_33`**: Crea la nueva tabla `pedido_costo_lineas` con su clave foránea relacional hacia `pedidos` (`ON DELETE CASCADE`) e índice `index_pedido_costo_lineas_pedidoId`.
3. **`MIGRATION_33_34`**: Elimina registros duplicados en `distribucion_abonos` conservando la fila más antigua (`MIN(id)`) por cada `abonoId`, destruye el índice previo no único y crea el índice `UNIQUE INDEX` sobre `distribucion_abonos(abonoId)`. Configura `@Insert(onConflict = OnConflictStrategy.IGNORE)`.

---

## 🧩 4. MÓDULOS Y FUNCIONALIDADES PRINCIPALES

### 🟢 Módulo 1: Inicio / "Mis Cobros" (`homeView.kt`, `HomeViewModel.kt`)
* **Propósito**: Administrar clientes y cuentas por cobrar.
* **Cálculo de Cobro en Cascada**: Registra los pagos del cliente de forma global (`Abono / Pago Parcial`). El sistema calcula el saldo acumulado deudor restando todos los abonos a las deudas activas en orden cronológico.
* **Asociación de Pedido en Abonos Manuales**: `HomeViewModel.registrarAbono(deudor, monto, pedidoIdExplicit)` vincula automáticamente el abono registrado al pedido activo más antiguo o al pedido seleccionado explícitamente por el usuario, guardando la distribución atómica en `distribucion_abonos`.

### 📦 Módulo 2: Pedidos y Producción (`pedidoView.kt`, `PedidoViewModel.kt`)
* **Propósito**: Control de órdenes de trabajo para el taller.
* **Embudo de Estado**: Transición de pedidos entre `RECIBIDO` $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `LISTO` $\rightarrow$ `ENTREGADO` $\rightarrow$ `CANCELADO`.
* **Desglose Ítem por Ítem**: Descompone cada orden en artículos individuales (`listaArticulos`) con cantidad, precio unitario, variantes (tallas, colores), texto de estampado, notas y la propiedad `lineasCostoUnitarias: List<LineaCostoUnitaria>` que arrastra las líneas reales desglosadas de la plantilla.
* **Guardado Atómico de Pedido con Compuerta 0.006 (`PedidoDao.guardarPedidoCompleto`)**:
  - Para cada artículo, valida que la suma de sus líneas de costo no difiera en más de `0.006` del costo unitario guardado (`abs(sumaUnitarias - targetUnit) <= 0.006`).
  - Si un artículo pasa la compuerta, guarda sus líneas con `tipoDetalle = "EXACTO"`. Si no la pasa o es producto libre, guarda la línea de respaldo `"Sin detalle"` (`tipoDetalle = "SIN_DETALLE"`) y emite una advertencia en Logcat.
  - Aplica `repartirProporcional(totalCentavos, pesos)` en centavos enteros (`Long`) para que la suma final en `pedido_costo_lineas` iguale de forma perfecta y matemática al total del pedido.

### 📊 Módulo 3: Resumen Financiero y Radiografía de Abonos (`ResumenViewModel.kt`, `resumenView.kt`)
* **Radiografía de Abonos Recibidos (100% Genérica para CUALQUIER Producto Personalizado)**:
  * **Propósito**: Desglosar cada abono recibido en sus componentes reales de costo de materia prima, servicios y ganancia neta libre.
  * **Sobres Visuales**:
    1. **`Material base`**: Muestra la materia prima real del producto (ej. Franela Algodón $3.90, Taza $1.25, Madera Pino, Resina Epóxica, Llavero, etc.).
    2. **`Servicios & Logística`**: Muestra servicios de producción y fletes (ej. Impresión Metro DTF $1.50, Flete/Transporte $0.67, Bordado Externo, Delivery).
    3. **`Costos Adicionales de Producción`**: Muestra insumos secundarios y desgaste (ej. Empaque $0.07, Papel sublimación, Cinta térmica, Diseño, Operatividad/Luz).
    4. **`Ganancia Neta Libre`**: Calcula el remanente limpio libre de costos de materia prima.
  * **Desglose Dinámico de Múltiples Pedidos**: En la tarjeta del abono individual de un cliente, `ResumenViewModel` consulta todos los pedidos activos del cliente (`pedidos.filter { it.deudorId == abono.idDeudor }`), unifica sus líneas de `pedido_costo_lineas` y muestra todos sus insumos reales combinados en la misma pantalla.
  * **Insignias y Diálogos Informativos Interactivos**:
    - **Insignia `[Sin detalle]`**: Indica que el pedido se registró sin desglose individual de insumos. Al tocarla, abre un modal `AlertDialog` informativo.
    - **Insignia `[Estimado]`**: Indica que el cobro no provino de un pedido con plantilla y utilizó los porcentajes de costos base estimados. Al tocarla, abre el modal informativo.
  * **Auto-Recuperación de Pedidos Anteriores (`recuperarLineasPedidosExistentes`)**:
    - Al iniciar `ResumenViewModel` (bloque `init`), se ejecuta una corrutina en `Dispatchers.IO` que analiza los pedidos anteriores sin líneas en la BD.
    - Si el artículo tiene `plantillaId` o coincide en nombre con una plantilla de la BD (`plantillas.find { p.nombrePlantilla.contains(art.producto) }`), regenera sus líneas con `desglosarLineasPlantilla`, valida la compuerta de 0.006 y guarda las líneas con `tipoDetalle = "RECUPERADO"`.

---

## 🔍 5. DIAGNÓSTICO Y SOLUCIÓN DE CASOS DE USO REALES

### Caso Probado: Pedido creado desde Pedidos y Pagado desde "Mis Cobros"
* **Escenario**:
  - Se creó un pedido para el producto "Franela Stamp / DTF" desde el módulo **Pedidos** vinculado a una plantilla del **Cotizador** ($6.14 costo de producción = $3.90 franela + $1.50 DTF + $0.67 transporte + $0.07 empaque; $12.00 precio de venta; **+$5.86 / +$5.87 de ganancia libre real**).
  - Posteriormente, desde **Mis Cobros**, se registró el cobro completo de $12.00.
* **¿Por qué anteriormente mostró $5.30 de ganancia y cayó en modo "Estimado"?**:
  - Al saldar totalmente la deuda del pedido ($12.00), el estado de la deuda en la base de datos cambió a `"Cancelado"`.
  - La búsqueda del pedido original en `ResumenViewModel` se realizaba filtrando únicamente por `cargosActivos` (`estado != "Cancelado"`). Al quedar cancelado el cargo, la consulta devolvía `null`, el sistema no encontraba la fotografía del pedido y caía al modo de respaldo **`ESTIMADO`**, aplicando los porcentajes por defecto (32.5% material, 8.3% pasaje, 15.0% insumos, **44.2% ganancia = $5.30 de ganancia**).
  - Además, el sistema no aprovechaba el enlace relacional `pedidoId` de `distribucion_abonos` ni reutilizaba las distribuciones previas guardadas con `origen == "EXACTO"`.
* **Solución Definitiva Aplicada**:
  1. **Búsqueda Global en `todosLosCargos`**: Se ajustó `ResumenViewModel` para consultar `todosLosCargos` (`deudas.filter { it.tipo == "CARGO" }`) independientemente de si la deuda fue saldada o está en estado `"Cancelado"`.
  2. **Priorización por `pedidoId` de Distribución**: Si la distribución guardada cuenta con `pedidoId`, se consulta directamente el pedido por ID.
  3. **Respeto a Distribuciones Guardadas**: Si la distribución en `distribucion_abonos` tiene `origen == "EXACTO"`, se reutilizan sus montos exactos de material, transporte, insumos y ganancia.
  4. **Modo `EXACTO` Garantizado**: La Radiografía procesa la venta en modo `EXACTO`, mostrando la Ganancia Neta Libre de **$5.87 exactos** y desglosando los $6.14 en sus insumos reales (Franela $3.90, DTF $1.50, Transporte $0.67, Empaque $0.07) para **CUALQUIER tipo de producto personalizado**.

---

## 🧮 6. LIBRERÍAS FINANCIERAS PURAS Y MATEMÁTICA EN CENTAVOS (`Long`)

1. **`RepartoProporcionalUtils.kt`**:
   `fun repartirProporcional(totalCentavos: Long, pesos: List<Long>): List<Long>`
   Algoritmo puro del mayor resto (Hamilton / Hare-Niemeyer) que opera exclusivamente en enteros (`Long`). Previene división por cero y garantiza que `resultado.sum() == totalCentavos`.

2. **`LineasCostoPlantilla.kt`**:
   `fun desglosarLineasPlantilla(plantilla: PlantillaCotizacion, tasaBcv: Double, cantidadPedido: Int): List<LineaCostoUnitaria>`
   Replica exactamente la matemática de `calcularCostosPlantilla` (divisores de paquetes, insumos dinámicos en JSON, conversión multimoneda VES/USD y costo operativo), devolviendo las líneas unitarias sin alterar el cotizador.

3. **`AbrirSobreUtils.kt`**:
   - `fun abrirSobre(sobre: String, sobreUsd: Double, lineasDelPedido: List<PedidoCostoLinea>): List<SubItemRadiografia>`
   - `fun consolidarSubItems(sobre: String, totalSobreUsd: Double, todosSubItems: List<SubItemRadiografia>): List<SubItemRadiografia>`
   Agrupan y consolidan los sobres en centavos exactos para abonos individuales y para la vista Consolidada General.

---

## 🧪 7. SUITE DE PRUEBAS UNITARIAS VERIFICADAS (57 PASADAS)

El proyecto cuenta con 57 pruebas unitarias ejecutadas exitosamente con `./gradlew testDebugUnitTest`:

* **`RepartoProporcionalUtilsTest`** (10 pruebas): Reparto proporcional, residuos impares, listas vacías, totales cero, pesos con cero, 200 iteraciones aleatorias y validación de excepciones.
* **`LineasCostoPlantillaTest`** (3 pruebas): Equivalencia de desgloses con plantillas tradicionales, insumos dinámicos y conversión a Bolívares.
* **`Migration32To33Test` y `Migration33To34Test`** (2 pruebas): Integridad de la tabla `pedido_costo_lineas` y deduplicación SQL conservando `MIN(id)` con índice `UNIQUE INDEX`.
* **`ArticuloPedidoJsonTest`** (2 pruebas): Serialización/deserialización JSON de `ArticuloPedido` y lectura retroactiva de pedidos legacy.
* **`GuardarPedidoCompuertaTest`** (3 pruebas): Compuerta 0.006, generación de `"Sin detalle"` en fallas y reparto en pedidos multi-artículo.
* **`AbrirSobreUtilsTest`** (4 pruebas): Apertura de sobres, fallback a `"Sin detalle"` y consolidación de período.
* **`ResumenViewModelLineasTest` y `ResumenViewModelMultiPedidoTest`** (2 pruebas): Bandera `USAR_LINEAS_EN_RADIOGRAFIA` y consolidación multi-pedido para clientes con múltiples compras.
* **`ResumenViewTextosTest` y `ResumenViewInsigniasTest`** (2 pruebas): Ausencia de multiplicaciones rígidas (0.40/0.30/0.15) e integración de insignias de ayuda.
* **`VinculoVinculacionToleranciaTest`** (2 pruebas): Vínculo con tolerancia `< 0.005` ante imprecisiones de punto flotante.
* **`ResumenVinculoCanceladoTest`** (1 prueba): Vinculación de abonos a deudas canceladas/pagadas verificando la ganancia neta exacta de $5.87.
* **`HomeViewModelAbonoExplicitTest` y `AutoRecuperacionTest`** (2 pruebas): Asignación explícita/implícita de abonos y recuperación inteligente por nombre de plantilla.
* **`RadiografiaDebugExporterTest` y `DiagnosticoVinculosTest`** (Pruebas instrumentadas en `androidTest`): Exportación baseline JSON y auditoría de marcas de calidad de vínculos.

---

## 📖 8. GUÍA DE MANTENIMIENTO PARA EL PRÓXIMO CHAT / DESARROLLADOR

1. **Estado Actual**:
   - Tareas T0.1 a T4.1 de la Radiografía v3 totalmente completadas y verificadas.
   - Vinculación de pedidos pagados/cancelados corregida y validada.
   - Base de datos en **Room v34**.
   - Suite de pruebas pasando al 100% (`57 passed, 0 skipped, 0 failed`).
2. **Recomendación para Continuar**:
   - En el próximo chat, se puede continuar directamente con las tareas de pulido final o características adicionales sobre la base de esta documentación.
   - Todo cambio financiero debe seguir manejándose en centavos enteros (`Long`) con `repartirProporcional` y compuerta de tolerancia (<= 0.006).
