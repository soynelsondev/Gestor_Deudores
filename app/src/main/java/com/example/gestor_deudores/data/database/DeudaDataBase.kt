package com.example.gestor_deudores.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Deudor::class, Deuda::class, Pedido::class, PlantillaCotizacion::class,
        CuentaBancaria::class, PerfilNegocio::class, InsumoBiblioteca::class,
        HistorialPrecioInsumo::class, PlantillaAtributo::class, PlantillaAtributoOpcion::class,
        PedidoItemAtributo::class, PedidoImagen::class, DistribucionAbono::class,
        CategoriaGasto::class, Gasto::class, Retiro::class, MovimientoCuenta::class,
        CierreCaja::class, PedidoCostoLinea::class
    ],
    version = 36,
    exportSchema = true
)
abstract class DeudaDataBase : RoomDatabase() {

    abstract fun deudorDao(): DeudorDao
    abstract fun deudaDao(): DeudaDao
    abstract fun pedidoDao(): PedidoDao
    abstract fun plantillaDao(): PlantillaDao
    abstract fun cuentaBancariaDao(): CuentaBancariaDao
    abstract fun perfilNegocioDao(): PerfilNegocioDao
    abstract fun insumoBibliotecaDao(): InsumoBibliotecaDao
    abstract fun historialPrecioInsumoDao(): HistorialPrecioInsumoDao
    abstract fun distribucionAbonoDao(): DistribucionAbonoDao
    abstract fun gastoDao(): GastoDao
    abstract fun movimientoCuentaDao(): MovimientoCuentaDao
    abstract fun cierreCajaDao(): CierreCajaDao
    abstract fun pedidoCostoLineaDao(): PedidoCostoLineaDao

    companion object {
        @Volatile
        private var INSTANCE: DeudaDataBase? = null

        private fun addColumnIfNotExists(db: SupportSQLiteDatabase, tableName: String, columnName: String, columnSql: String) {
            val cursor = db.query("PRAGMA table_info(`$tableName`)")
            var exists = false
            try {
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex != -1 && cursor.getString(nameIndex) == columnName) {
                        exists = true
                        break
                    }
                }
            } finally {
                cursor.close()
            }
            if (!exists) {
                db.execSQL("ALTER TABLE `$tableName` ADD COLUMN $columnSql")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "deudores", "archivado", "`archivado` INTEGER NOT NULL DEFAULT 0")
                addColumnIfNotExists(db, "Tabla_Deuda", "tipo", "`tipo` TEXT NOT NULL DEFAULT 'CARGO'")
                addColumnIfNotExists(db, "Tabla_Deuda", "numCuotas", "`numCuotas` INTEGER NOT NULL DEFAULT 1")
                addColumnIfNotExists(db, "Tabla_Deuda", "frecuencia", "`frecuencia` TEXT NOT NULL DEFAULT 'MENSUAL'")
                addColumnIfNotExists(db, "Tabla_Deuda", "fechaMillis", "`fechaMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE Tabla_Deuda SET tipo = 'ABONO' WHERE rol = 'PAGO' OR montoRestante < 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pedidos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `deudorId` INTEGER NOT NULL,
                        `producto` TEXT NOT NULL,
                        `cantidad` INTEGER NOT NULL,
                        `precioUnitarioUsd` REAL NOT NULL,
                        `totalUsd` REAL NOT NULL,
                        `fechaCreacionMillis` INTEGER NOT NULL,
                        `fechaEntregaMillis` INTEGER NOT NULL,
                        `estado` TEXT NOT NULL,
                        `notas` TEXT NOT NULL,
                        FOREIGN KEY(`deudorId`) REFERENCES `deudores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pedidos_deudorId` ON `pedidos` (`deudorId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `plantillas_cotizacion` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nombrePlantilla` TEXT NOT NULL,
                        `precioPaquetePieza` REAL NOT NULL,
                        `monedaPaquetePieza` TEXT NOT NULL,
                        `cantidadPaquetePieza` INTEGER NOT NULL,
                        `precioPaqueteEmpaque` REAL NOT NULL,
                        `monedaPaqueteEmpaque` TEXT NOT NULL,
                        `cantidadPaqueteEmpaque` INTEGER NOT NULL,
                        `precioTotalDtf` REAL NOT NULL,
                        `monedaDtf` TEXT NOT NULL,
                        `rendimientoDtf` INTEGER NOT NULL,
                        `costoTransporte` REAL NOT NULL,
                        `monedaTransporte` TEXT NOT NULL,
                        `costoDiseno` REAL NOT NULL,
                        `monedaDiseno` TEXT NOT NULL,
                        `porcentajeOperativo` REAL NOT NULL,
                        `porcentajeGananciaDetal` REAL NOT NULL,
                        `porcentajeGananciaMayor` REAL NOT NULL
                    )
                """)
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "plantillas_cotizacion", "rendimientoTransporte", "`rendimientoTransporte` INTEGER NOT NULL DEFAULT 1")
                addColumnIfNotExists(db, "plantillas_cotizacion", "rendimientoDiseno", "`rendimientoDiseno` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "plantillas_cotizacion", "precioPaquetePapel", "`precioPaquetePapel` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "plantillas_cotizacion", "monedaPaquetePapel", "`monedaPaquetePapel` TEXT NOT NULL DEFAULT 'USD'")
                addColumnIfNotExists(db, "plantillas_cotizacion", "cantidadPaquetePapel", "`cantidadPaquetePapel` INTEGER NOT NULL DEFAULT 100")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "plantillas_cotizacion", "costoExtra", "`costoExtra` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "plantillas_cotizacion", "monedaExtra", "`monedaExtra` TEXT NOT NULL DEFAULT 'USD'")
                addColumnIfNotExists(db, "plantillas_cotizacion", "rendimientoExtra", "`rendimientoExtra` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cuentas_bancarias` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `tipo` TEXT NOT NULL,
                        `moneda` TEXT NOT NULL,
                        `saldoActual` REAL NOT NULL
                    )
                """)
                db.execSQL("INSERT INTO `cuentas_bancarias` (`nombre`, `tipo`, `moneda`, `saldoActual`) VALUES ('Efectivo Caja Chica', 'EFECTIVO', 'USD', 0.0)")
                db.execSQL("INSERT INTO `cuentas_bancarias` (`nombre`, `tipo`, `moneda`, `saldoActual`) VALUES ('Zelle / Dólares Digitales', 'BILLETERA', 'USD', 0.0)")
                db.execSQL("INSERT INTO `cuentas_bancarias` (`nombre`, `tipo`, `moneda`, `saldoActual`) VALUES ('Pago Móvil / Banco', 'BANCO', 'VES', 0.0)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "pedidos", "costoPiezaBaseUsd", "`costoPiezaBaseUsd` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "costoPasajeUsd", "`costoPasajeUsd` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "costoInsumosUsd", "`costoInsumosUsd` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "nombrePiezaBase", "`nombrePiezaBase` TEXT NOT NULL DEFAULT 'Insumo Base'")
            }
        }

        private fun recrearTablaPlantillasSegura(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `plantillas_cotizacion_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `nombrePlantilla` TEXT NOT NULL,
                    `precioPaquetePieza` REAL NOT NULL DEFAULT 0.0,
                    `monedaPaquetePieza` TEXT NOT NULL DEFAULT 'USD',
                    `cantidadPaquetePieza` INTEGER NOT NULL DEFAULT 1,
                    `precioPaqueteEmpaque` REAL NOT NULL DEFAULT 0.0,
                    `monedaPaqueteEmpaque` TEXT NOT NULL DEFAULT 'USD',
                    `cantidadPaqueteEmpaque` INTEGER NOT NULL DEFAULT 1,
                    `precioPaquetePapel` REAL NOT NULL DEFAULT 0.0,
                    `monedaPaquetePapel` TEXT NOT NULL DEFAULT 'USD',
                    `cantidadPaquetePapel` INTEGER NOT NULL DEFAULT 100,
                    `precioTotalDtf` REAL NOT NULL DEFAULT 0.0,
                    `monedaDtf` TEXT NOT NULL DEFAULT 'USD',
                    `rendimientoDtf` INTEGER NOT NULL DEFAULT 1,
                    `costoTransporte` REAL NOT NULL DEFAULT 0.0,
                    `monedaTransporte` TEXT NOT NULL DEFAULT 'USD',
                    `rendimientoTransporte` INTEGER NOT NULL DEFAULT 1,
                    `costoDiseno` REAL NOT NULL DEFAULT 0.0,
                    `monedaDiseno` TEXT NOT NULL DEFAULT 'USD',
                    `rendimientoDiseno` INTEGER NOT NULL DEFAULT 1,
                    `costoExtra` REAL NOT NULL DEFAULT 0.0,
                    `monedaExtra` TEXT NOT NULL DEFAULT 'USD',
                    `rendimientoExtra` INTEGER NOT NULL DEFAULT 1,
                    `porcentajeOperativo` REAL NOT NULL DEFAULT 10.0,
                    `porcentajeGanancia` REAL NOT NULL DEFAULT 40.0,
                    `porcentajeGananciaMayor` REAL NOT NULL DEFAULT 25.0,
                    `esPlantillaMayor` INTEGER NOT NULL DEFAULT 0,
                    `minimoUnidadesMayor` INTEGER NOT NULL DEFAULT 6,
                    `costosAdicionalesJson` TEXT NOT NULL DEFAULT '[]',
                    `minutosPorPieza` REAL NOT NULL DEFAULT 0.0,
                    `tarifaPorHoraUsd` REAL NOT NULL DEFAULT 0.0,
                    `comisionPorcentaje` REAL NOT NULL DEFAULT 0.0,
                    `escalasPrecioJson` TEXT NOT NULL DEFAULT '[]',
                    `modoCosteo` TEXT NOT NULL DEFAULT 'RAPIDO'
                )
            """)

            try {
                val cursor = db.query("PRAGMA table_info(`plantillas_cotizacion`)")
                val columnasExistentes = mutableSetOf<String>()
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx != -1) {
                        columnasExistentes.add(cursor.getString(nameIdx))
                    }
                }
                cursor.close()

                if (columnasExistentes.isNotEmpty()) {
                    val colGanancia = if (columnasExistentes.contains("porcentajeGanancia")) "porcentajeGanancia" 
                                     else if (columnasExistentes.contains("porcentajeGananciaDetal")) "porcentajeGananciaDetal" 
                                     else "40.0"

                    val colsToCopy = listOf(
                        "id", "nombrePlantilla", "precioPaquetePieza", "monedaPaquetePieza", "cantidadPaquetePieza",
                        "precioPaqueteEmpaque", "monedaPaqueteEmpaque", "cantidadPaqueteEmpaque",
                        "precioPaquetePapel", "monedaPaquetePapel", "cantidadPaquetePapel",
                        "precioTotalDtf", "monedaDtf", "rendimientoDtf",
                        "costoTransporte", "monedaTransporte", "rendimientoTransporte",
                        "costoDiseno", "monedaDiseno", "rendimientoDiseno",
                        "costoExtra", "monedaExtra", "rendimientoExtra", "porcentajeOperativo",
                        "esPlantillaMayor", "minimoUnidadesMayor", "costosAdicionalesJson",
                        "minutosPorPieza", "tarifaPorHoraUsd", "comisionPorcentaje", "escalasPrecioJson", "modoCosteo", "porcentajeGananciaMayor"
                    ).filter { columnasExistentes.contains(it) }

                    val selectColsSql = (colsToCopy + "$colGanancia AS porcentajeGanancia").joinToString(", ")
                    val insertColsSql = (colsToCopy + "porcentajeGanancia").joinToString(", ")

                    db.execSQL("INSERT INTO `plantillas_cotizacion_new` ($insertColsSql) SELECT $selectColsSql FROM `plantillas_cotizacion`")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            db.execSQL("DROP TABLE IF EXISTS `plantillas_cotizacion`")
            db.execSQL("ALTER TABLE `plantillas_cotizacion_new` RENAME TO `plantillas_cotizacion`")
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "pedidos", "costosAdicionalesJson", "`costosAdicionalesJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "pedidos", "costosAdicionalesJson", "`costosAdicionalesJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        private fun recrearTablaPerfilSegura(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `perfil_negocio_new` (
                    `id` INTEGER PRIMARY KEY NOT NULL,
                    `nombreNegocio` TEXT NOT NULL DEFAULT 'Mi Taller de Personalización',
                    `rifCedula` TEXT NOT NULL DEFAULT '',
                    `telefonoContacto` TEXT NOT NULL DEFAULT '',
                    `eslogan` TEXT NOT NULL DEFAULT '',
                    `saludoCobro` TEXT NOT NULL DEFAULT '¡Hola! Te escribimos con mucho gusto de parte de nuestro taller.',
                    `cierreCobro` TEXT NOT NULL DEFAULT 'Por favor indícanos cuándo podrías realizar el pago. ¡Muchas gracias!',
                    `saludoListo` TEXT NOT NULL DEFAULT '¡Hola! Te tenemos excelentes noticias de parte de nuestro taller.',
                    `cierreListo` TEXT NOT NULL DEFAULT 'Puedes pasar retirando tu pedido en nuestro horario habitual. ¡Te esperamos!'
                )
            """)

            try {
                val cursor = db.query("PRAGMA table_info(`perfil_negocio`)")
                val columnas = mutableSetOf<String>()
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx != -1) {
                        columnas.add(cursor.getString(nameIdx))
                    }
                }
                cursor.close()

                if (columnas.isNotEmpty()) {
                    val colsToCopy = listOf(
                        "id", "nombreNegocio", "rifCedula", "telefonoContacto", "eslogan",
                        "saludoCobro", "cierreCobro", "saludoListo", "cierreListo"
                    ).filter { columnas.contains(it) }

                    if (colsToCopy.isNotEmpty()) {
                        val colsSql = colsToCopy.joinToString(", ")
                        db.execSQL("INSERT INTO `perfil_negocio_new` ($colsSql) SELECT $colsSql FROM `perfil_negocio`")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            db.execSQL("""
                INSERT OR IGNORE INTO `perfil_negocio_new` (`id`, `nombreNegocio`, `rifCedula`, `telefonoContacto`, `eslogan`, `saludoCobro`, `cierreCobro`, `saludoListo`, `cierreListo`)
                VALUES (1, 'Mi Taller de Personalización', '', '', '', '¡Hola! Te escribimos con mucho gusto de parte de nuestro taller.', 'Por favor indícanos cuándo podrías realizar el pago. ¡Muchas gracias!', '¡Hola! Te tenemos excelentes noticias de parte de nuestro taller.', 'Puedes pasar retirando tu pedido en nuestro horario habitual. ¡Te esperamos!')
            """)

            db.execSQL("DROP TABLE IF EXISTS `perfil_negocio`")
            db.execSQL("ALTER TABLE `perfil_negocio_new` RENAME TO `perfil_negocio`")
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPerfilSegura(db)
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPerfilSegura(db)
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPerfilSegura(db)
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `biblioteca_insumos` (
                        `id` TEXT NOT NULL,
                        `nombre` TEXT NOT NULL DEFAULT '',
                        `categoria` TEXT NOT NULL DEFAULT 'MATERIA_PRIMA',
                        `unidadLote` TEXT NOT NULL DEFAULT 'Piezas',
                        `precioLote` REAL NOT NULL DEFAULT 0.0,
                        `cantidadLote` INTEGER NOT NULL DEFAULT 1,
                        `moneda` TEXT NOT NULL DEFAULT 'USD',
                        `fechaActualizacion` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`id`)
                    )
                """)
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `historial_precios_insumo` (
                        `id` TEXT NOT NULL,
                        `insumoId` TEXT NOT NULL DEFAULT '',
                        `precioLote` REAL NOT NULL DEFAULT 0.0,
                        `cantidadLote` INTEGER NOT NULL DEFAULT 1,
                        `fecha` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`id`)
                    )
                """)
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                recrearTablaPlantillasSegura(db)
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `plantilla_atributos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `plantillaId` INTEGER NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `tipo` TEXT NOT NULL,
                        `obligatorio` INTEGER NOT NULL DEFAULT 0,
                        `orden` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`plantillaId`) REFERENCES `plantillas_cotizacion`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_plantilla_atributos_plantillaId` ON `plantilla_atributos` (`plantillaId`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `plantilla_atributo_opciones` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `atributoId` INTEGER NOT NULL,
                        `etiqueta` TEXT NOT NULL,
                        `ajustePrecio` REAL NOT NULL DEFAULT 0.0,
                        `orden` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`atributoId`) REFERENCES `plantilla_atributos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_plantilla_atributo_opciones_atributoId` ON `plantilla_atributo_opciones` (`atributoId`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pedido_item_atributos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pedidoId` INTEGER NOT NULL,
                        `nombreCampo` TEXT NOT NULL,
                        `valor` TEXT NOT NULL,
                        FOREIGN KEY(`pedidoId`) REFERENCES `pedidos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pedido_item_atributos_pedidoId` ON `pedido_item_atributos` (`pedidoId`)")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "pedidos", "costoEnvio", "`costoEnvio` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "descuento", "`descuento` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "costoDiseno", "`costoDiseno` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "pedidos", "tipoEntrega", "`tipoEntrega` TEXT NOT NULL DEFAULT 'RETIRO'")
                addColumnIfNotExists(db, "pedidos", "direccionEntrega", "`direccionEntrega` TEXT")
                addColumnIfNotExists(db, "pedidos", "urgente", "`urgente` INTEGER NOT NULL DEFAULT 0")
                addColumnIfNotExists(db, "pedidos", "estadoDiseno", "`estadoDiseno` TEXT NOT NULL DEFAULT 'PENDIENTE'")
                addColumnIfNotExists(db, "pedidos", "esBorrador", "`esBorrador` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pedido_imagenes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pedidoId` INTEGER NOT NULL,
                        `itemId` TEXT,
                        `ruta` TEXT NOT NULL,
                        `rutaMiniatura` TEXT NOT NULL DEFAULT '',
                        `tipo` TEXT NOT NULL DEFAULT 'DISENO',
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`pedidoId`) REFERENCES `pedidos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pedido_imagenes_pedidoId` ON `pedido_imagenes` (`pedidoId`)")
            }
        }

        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `distribucion_abonos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `abonoId` INTEGER NOT NULL,
                        `pedidoId` INTEGER,
                        `tipoAbono` TEXT NOT NULL DEFAULT 'VENTA_PEDIDO',
                        `montoUsd` REAL NOT NULL DEFAULT 0.0,
                        `material` REAL NOT NULL DEFAULT 0.0,
                        `transporte` REAL NOT NULL DEFAULT 0.0,
                        `insumos` REAL NOT NULL DEFAULT 0.0,
                        `miPago` REAL NOT NULL DEFAULT 0.0,
                        `ganancia` REAL NOT NULL DEFAULT 0.0,
                        `origen` TEXT NOT NULL DEFAULT 'EXACTO',
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`abonoId`) REFERENCES `Tabla_Deuda`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_distribucion_abonos_abonoId` ON `distribucion_abonos` (`abonoId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_distribucion_abonos_pedidoId` ON `distribucion_abonos` (`pedidoId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_distribucion_abonos_fechaMillis` ON `distribucion_abonos` (`fechaMillis`)")

                try {
                    val cursorAbonos = db.query("SELECT id, idDeudor, montoRestante, fecha, fechaMillis, descripcion FROM Tabla_Deuda WHERE tipo = 'ABONO'")
                    while (cursorAbonos.moveToNext()) {
                        val abonoId = cursorAbonos.getInt(0)
                        val idDeudor = cursorAbonos.getInt(1)
                        val montoRestante = cursorAbonos.getDouble(2)
                        val fechaMillis = cursorAbonos.getLong(4)
                        val montoUsd = Math.abs(montoRestante)

                        var pedidoId: Int? = null
                        var mat = 0.0
                        var trans = 0.0
                        var ins = 0.0
                        var gan = 0.0
                        var origen = "ESTIMADO"

                        val cursorPedido = db.query("SELECT id, totalUsd, costoPiezaBaseUsd, costoPasajeUsd, costoInsumosUsd FROM pedidos WHERE deudorId = $idDeudor AND totalUsd > 0 LIMIT 1")
                        if (cursorPedido.moveToFirst()) {
                            pedidoId = cursorPedido.getInt(0)
                            val totalPed = cursorPedido.getDouble(1)
                            val cMat = cursorPedido.getDouble(2)
                            val cTrans = cursorPedido.getDouble(3)
                            val cIns = cursorPedido.getDouble(4)

                            if (totalPed > 0.0 && (cMat > 0.0 || cIns > 0.0)) {
                                val prop = montoUsd / totalPed
                                mat = Math.round(cMat * prop * 100.0) / 100.0
                                trans = Math.round(cTrans * prop * 100.0) / 100.0
                                ins = Math.round(cIns * prop * 100.0) / 100.0
                                gan = Math.round((montoUsd - (mat + trans + ins)) * 100.0) / 100.0
                                origen = "EXACTO"
                            } else {
                                mat = Math.round(montoUsd * 0.50 * 100.0) / 100.0
                                trans = Math.round(montoUsd * 0.10 * 100.0) / 100.0
                                ins = Math.round(montoUsd * 0.10 * 100.0) / 100.0
                                gan = Math.round((montoUsd - (mat + trans + ins)) * 100.0) / 100.0
                                origen = "ESTIMADO"
                            }
                        } else {
                            mat = Math.round(montoUsd * 0.50 * 100.0) / 100.0
                            trans = Math.round(montoUsd * 0.10 * 100.0) / 100.0
                            ins = Math.round(montoUsd * 0.10 * 100.0) / 100.0
                            gan = Math.round((montoUsd - (mat + trans + ins)) * 100.0) / 100.0
                            origen = "ESTIMADO"
                        }
                        cursorPedido.close()

                        val pIdSql = if (pedidoId != null) "$pedidoId" else "NULL"
                        db.execSQL("""
                            INSERT INTO distribucion_abonos (abonoId, pedidoId, tipoAbono, montoUsd, material, transporte, insumos, miPago, ganancia, origen, fechaMillis)
                            VALUES ($abonoId, $pIdSql, 'VENTA_PEDIDO', $montoUsd, $mat, $trans, $ins, 0.0, $gan, '$origen', $fechaMillis)
                        """)
                    }
                    cursorAbonos.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `categoria_gastos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `tipo` TEXT NOT NULL DEFAULT 'COMPRA_INSUMO',
                        `sobreAsociado` TEXT,
                        `recurrente` INTEGER NOT NULL DEFAULT 0,
                        `activa` INTEGER NOT NULL DEFAULT 1
                    )
                """)

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `gastos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `categoriaId` INTEGER NOT NULL,
                        `descripcion` TEXT NOT NULL,
                        `montoUsd` REAL NOT NULL DEFAULT 0.0,
                        `moneda` TEXT NOT NULL DEFAULT 'USD',
                        `montoOriginal` REAL NOT NULL DEFAULT 0.0,
                        `tasa` REAL NOT NULL DEFAULT 0.0,
                        `cuentaId` INTEGER,
                        `proveedor` TEXT,
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`categoriaId`) REFERENCES `categoria_gastos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gastos_categoriaId` ON `gastos` (`categoriaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gastos_fechaMillis` ON `gastos` (`fechaMillis`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `retiros` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `montoUsd` REAL NOT NULL DEFAULT 0.0,
                        `moneda` TEXT NOT NULL DEFAULT 'USD',
                        `montoOriginal` REAL NOT NULL DEFAULT 0.0,
                        `tasa` REAL NOT NULL DEFAULT 0.0,
                        `cuentaId` INTEGER,
                        `nota` TEXT NOT NULL DEFAULT '',
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_retiros_fechaMillis` ON `retiros` (`fechaMillis`)")

                try {
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Material Base / Textil', 'COMPRA_INSUMO', 'MATERIAL', 0, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Pasajes y Fletes', 'COMPRA_INSUMO', 'TRANSPORTE', 0, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Tintas, Papel y Empaques', 'COMPRA_INSUMO', 'INSUMOS', 0, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Luz y Servicios', 'GASTO_TALLER', 'NONE', 1, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Alquiler de Taller', 'GASTO_TALLER', 'NONE', 1, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Internet y Teléfono', 'GASTO_TALLER', 'NONE', 1, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Mantenimiento de Equipos', 'GASTO_TALLER', 'NONE', 0, 1)")
                    db.execSQL("INSERT INTO categoria_gastos (nombre, tipo, sobreAsociado, recurrente, activa) VALUES ('Publicidad y Marketing', 'GASTO_TALLER', 'NONE', 0, 1)")
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "cuentas_bancarias", "saldoInicial", "`saldoInicial` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "cuentas_bancarias", "activa", "`activa` INTEGER NOT NULL DEFAULT 1")

                try {
                    db.execSQL("UPDATE cuentas_bancarias SET saldoInicial = saldoActual WHERE saldoInicial = 0.0")
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `movimientos_cuenta` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cuentaId` INTEGER NOT NULL,
                        `tipo` TEXT NOT NULL,
                        `monto` REAL NOT NULL DEFAULT 0.0,
                        `moneda` TEXT NOT NULL DEFAULT 'USD',
                        `tasa` REAL NOT NULL DEFAULT 0.0,
                        `referenciaId` INTEGER,
                        `nota` TEXT NOT NULL DEFAULT '',
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`cuentaId`) REFERENCES `cuentas_bancarias`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movimientos_cuenta_cuentaId` ON `movimientos_cuenta` (`cuentaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movimientos_cuenta_fechaMillis` ON `movimientos_cuenta` (`fechaMillis`)")
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cierres_caja` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cuentaId` INTEGER NOT NULL,
                        `saldoEsperado` REAL NOT NULL DEFAULT 0.0,
                        `saldoReal` REAL NOT NULL DEFAULT 0.0,
                        `diferencia` REAL NOT NULL DEFAULT 0.0,
                        `nota` TEXT NOT NULL DEFAULT '',
                        `fechaMillis` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`cuentaId`) REFERENCES `cuentas_bancarias`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cierres_caja_cuentaId` ON `cierres_caja` (`cuentaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cierres_caja_fechaMillis` ON `cierres_caja` (`fechaMillis`)")
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "plantillas_cotizacion", "tipoGanancia", "`tipoGanancia` TEXT NOT NULL DEFAULT 'SOBRE_COSTO'")
                addColumnIfNotExists(db, "plantillas_cotizacion", "gananciaFijaUsd", "`gananciaFijaUsd` REAL NOT NULL DEFAULT 0.0")
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "cuentas_bancarias", "institucion", "`institucion` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "alias", "`alias` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "uso", "`uso` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "metaUsd", "`metaUsd` REAL")
                addColumnIfNotExists(db, "cuentas_bancarias", "datosDePago", "`datosDePago` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "color", "`color` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "icono", "`icono` TEXT")
                addColumnIfNotExists(db, "cuentas_bancarias", "orden", "`orden` INTEGER NOT NULL DEFAULT 0")

                addColumnIfNotExists(db, "movimientos_cuenta", "montoUsd", "`montoUsd` REAL NOT NULL DEFAULT 0.0")
                addColumnIfNotExists(db, "movimientos_cuenta", "concepto", "`concepto` TEXT NOT NULL DEFAULT ''")
                addColumnIfNotExists(db, "movimientos_cuenta", "referenciaTipo", "`referenciaTipo` TEXT")
                addColumnIfNotExists(db, "movimientos_cuenta", "referenciaPago", "`referenciaPago` TEXT")
                addColumnIfNotExists(db, "movimientos_cuenta", "comprobanteRuta", "`comprobanteRuta` TEXT")

                try {
                    db.execSQL("UPDATE cuentas_bancarias SET saldoInicial = saldoActual WHERE saldoInicial = 0.0 AND saldoActual != 0.0")
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pedido_costo_lineas` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pedidoId` INTEGER NOT NULL,
                        `indiceArticulo` INTEGER NOT NULL DEFAULT 0,
                        `sobre` TEXT NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `costoCentavos` INTEGER NOT NULL,
                        `tipoDetalle` TEXT NOT NULL DEFAULT 'EXACTO',
                        FOREIGN KEY(`pedidoId`) REFERENCES `pedidos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pedido_costo_lineas_pedidoId` ON `pedido_costo_lineas` (`pedidoId`)")
            }
        }

        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    DELETE FROM distribucion_abonos 
                    WHERE id NOT IN (
                        SELECT MIN(id) 
                        FROM distribucion_abonos 
                        GROUP BY abonoId
                    )
                    """.trimIndent()
                )
                db.execSQL("DROP INDEX IF EXISTS `index_distribucion_abonos_abonoId`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_distribucion_abonos_abonoId` ON `distribucion_abonos` (`abonoId`)")
            }
        }

        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Agregar la columna pedidoId (nullable)
                db.execSQL("ALTER TABLE Tabla_Deuda ADD COLUMN pedidoId INTEGER DEFAULT NULL")
                
                // 2. Crear el índice
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_Tabla_Deuda_pedidoId` ON `Tabla_Deuda` (`pedidoId`)")

                // 3. Obtener la lista de pedidos en memoria
                val pedidos = mutableListOf<Map<String, Any?>>()
                db.query("SELECT id, deudorId, totalUsd FROM pedidos").use { cursor ->
                    val colId = cursor.getColumnIndexOrThrow("id")
                    val colDeudorId = cursor.getColumnIndexOrThrow("deudorId")
                    val colTotalUsd = cursor.getColumnIndexOrThrow("totalUsd")
                    while (cursor.moveToNext()) {
                        pedidos.add(
                            mapOf(
                                "id" to cursor.getInt(colId),
                                "deudorId" to cursor.getInt(colDeudorId),
                                "totalUsd" to cursor.getDouble(colTotalUsd)
                            )
                        )
                    }
                }

                // 4. Obtener distribucion_abonos en memoria
                val abonosToPedido = mutableMapOf<Int, Int>()
                db.query("SELECT abonoId, pedidoId FROM distribucion_abonos WHERE pedidoId IS NOT NULL").use { cursor ->
                    val colAbonoId = cursor.getColumnIndexOrThrow("abonoId")
                    val colPedidoId = cursor.getColumnIndexOrThrow("pedidoId")
                    while (cursor.moveToNext()) {
                        abonosToPedido[cursor.getInt(colAbonoId)] = cursor.getInt(colPedidoId)
                    }
                }

                // 5. Recorrer Tabla_Deuda y hacer updates
                var casosAmbiguos = 0
                db.query("SELECT id, idDeudor, tipo, descripcion, montoInicial FROM Tabla_Deuda").use { cursor ->
                    val colId = cursor.getColumnIndexOrThrow("id")
                    val colIdDeudor = cursor.getColumnIndexOrThrow("idDeudor")
                    val colTipo = cursor.getColumnIndexOrThrow("tipo")
                    val colDescripcion = cursor.getColumnIndexOrThrow("descripcion")
                    val colMontoInicial = cursor.getColumnIndexOrThrow("montoInicial")

                    while (cursor.moveToNext()) {
                        val deudaId = cursor.getInt(colId)
                        val idDeudor = cursor.getInt(colIdDeudor)
                        val tipo = cursor.getString(colTipo)
                        val desc = cursor.getString(colDescripcion) ?: ""
                        val montoInicial = cursor.getDouble(colMontoInicial)
                        
                        var pedidoIdAsignado: Int? = null

                        if (tipo == "CARGO") {
                            // Regla 1: Texto exacto "Pedido #N"
                            val regex = Regex("""Pedido #(\d+)""")
                            val match = regex.find(desc)
                            if (match != null) {
                                val extractedId = match.groupValues[1].toIntOrNull()
                                // Verificar si el pedido extraído pertenece al deudor actual
                                val isValid = pedidos.any { it["id"] as Int == extractedId && it["deudorId"] as Int == idDeudor }
                                if (isValid) {
                                    pedidoIdAsignado = extractedId
                                }
                            }

                            // Regla 2: Coincidencia única de idDeudor y monto = totalUsd
                            if (pedidoIdAsignado == null) {
                                val coincidencias = pedidos.filter { 
                                    it["deudorId"] as Int == idDeudor && Math.abs((it["totalUsd"] as Double) - montoInicial) < 0.005 
                                }
                                if (coincidencias.size == 1) {
                                    pedidoIdAsignado = coincidencias[0]["id"] as Int
                                } else if (coincidencias.size > 1) {
                                    casosAmbiguos++
                                }
                            }
                        } else if (tipo == "ABONO") {
                            pedidoIdAsignado = abonosToPedido[deudaId]
                        }

                        if (pedidoIdAsignado != null) {
                            db.execSQL("UPDATE Tabla_Deuda SET pedidoId = $pedidoIdAsignado WHERE id = $deudaId")
                        }
                    }
                }
                android.util.Log.d("MIGRATION_34_35", "Migración completada. Casos ambiguos dejados en NULL: $casosAmbiguos")
            }
        }

        val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Agregar columna origenCuenta a la Tabla_Deuda con el valor por defecto
                db.execSQL("ALTER TABLE Tabla_Deuda ADD COLUMN origenCuenta TEXT NOT NULL DEFAULT 'SIN_CLASIFICAR'")

                // 2. Rellenar heurísticamente:
                // Todo aquel cargo que tenga un pedido asignado pasa a ser de origen PEDIDO
                db.execSQL("UPDATE Tabla_Deuda SET origenCuenta = 'PEDIDO' WHERE tipo = 'CARGO' AND pedidoId IS NOT NULL")
            }
        }

        fun getDatabase(context: Context): DeudaDataBase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DeudaDataBase::class.java,
                    "control_deudas_db"
                )
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, 
                        MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, 
                        MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
                        MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
                        MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
                        MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25,
                        MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29,
                        MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33,
                        MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36
                    )
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
