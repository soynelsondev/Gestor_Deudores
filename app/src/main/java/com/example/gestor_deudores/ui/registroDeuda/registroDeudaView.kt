@file:kotlin.OptIn(ExperimentalMaterial3Api::class)
package com.example.gestor_deudores.ui.registroDeuda

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gestor_deudores.ui.Registro.AvatarUsuario
import com.example.gestor_deudores.ui.Registro.RegistroDeudorViewModel
import com.example.gestor_deudores.ui.Registro.btnAceptar
import com.example.gestor_deudores.ui.Registro.datos_personales
import com.example.gestor_deudores.ui.Registro.toolbar
import com.example.gestor_deudores.ui.theme.estados
import com.example.gestor_deudores.ui.theme.fondo
import com.example.gestor_deudores.ui.theme.fondo2
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
fun Principal(viewModel: RDeudaViewModel, onNavegarAtras: () -> Unit) {
    val estado by viewModel.uiEstado.collectAsState()

    LaunchedEffect(estado.guardadoExitoso) {
        if (estado.guardadoExitoso) {
            delay(1500)
            viewModel.reiniciarEstadoGuardado()
            onNavegarAtras() // Cerramos la pantalla y volvemos
        }
    }

    // 1. Un solo Box principal para poder superponer la animación de éxito
    Box(modifier = Modifier.fillMaxSize()) {

        // 2. Tu diseño normal con la barra superior
        Scaffold(topBar = { toolbar2("DETALLES DE LA VENTA") }) { innerPadding ->

            // --- LA SOLUCIÓN: LazyColumn en lugar de Column ---
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(fondo)
            ) {
                // Primer elemento: La tarjeta gigante con todos los campos
                item {
                    datos_prestamo(viewModel)
                }

                // Segundo elemento: El botón de guardar y un espacio al final
                item {
                    Button(
                        onClick = { viewModel.GuardarDeuda() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp)
                            .padding(horizontal = 35.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = estados)
                    ) {
                        Text("REGISTRAR VENTA", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(80.dp)) // <-- AUMENTADO MUCHO EL ESPACIO PARA QUE EL SCROLL LLEGUE MÁS ABAJO Y NO TAPE EL TECLADO
                }
            }
        }

        // 3. LA ANIMACIÓN MÁGICA (Se muestra por encima solo cuando es exitoso)
        AnimatedVisibility(
            visible = estado.guardadoExitoso,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .background(estados, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Éxito",
                    tint = Color.White,
                    modifier = Modifier.size(80.dp)
                )
            }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun toolbar2(titulo: String = "DETALLES DE LA VENTA"){
    CenterAlignedTopAppBar( // <-- CAMBIADO PARA CENTRAR EL TÍTULO
        title = { Text(titulo, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp) },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = estados)
    )

}


@Composable
fun datos_prestamo(viewModel: RDeudaViewModel) {

    val estado by viewModel.uiEstado.collectAsState()
    // Variables para controlar el popup del calendario
    var mostrarCalendario by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long): Boolean {
            // Solo permite fechas menores o iguales al día de hoy
            return utcTimeMillis <= System.currentTimeMillis()
        }
    })

    if (mostrarCalendario) {
        DatePickerDialog(
            onDismissRequest = { mostrarCalendario = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            // Convertir los milisegundos UTC (que entrega Compose DatePicker) a la zona local
                            val localOffset = java.util.TimeZone.getDefault().getOffset(millis)
                            val localMillis = millis - localOffset
                            
                            val formateador = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                            val fechaLista = formateador.format(Date(localMillis))
                            viewModel.onFechaChange(fechaLista)
                        }
                        mostrarCalendario = false
                    },
                    // ¡TRUCO!: El botón "Aceptar" se bloquea hasta que el usuario toque un día
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text("Aceptar", color = estados)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarCalendario = false }) {
                    Text("Cancelar", color = Color.Gray)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }


    Card(
        modifier = Modifier.fillMaxWidth()
            .padding(16.dp, vertical = 25.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(6.dp),
        colors = CardDefaults.cardColors(fondo)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {


            Text(
                text = "DETALLES DE LA VENTA",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = estados,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            // 1. TOTAL DE LA VENTA ($ a la izquierda)
            textReutilizable(
                textoActual = estado.monto,
                textoFondo = "Total de la venta",
                textoPrefijo = "$ ",
                tipoTeclado = KeyboardType.Decimal,
                alEscribir = { entrada ->
                    // 1. Quitamos los puntos existentes para trabajar con el número puro
                    val textoLimpio = entrada.replace(".", "")

                    // 2. Verificamos que máximo exista una coma y que lo demás sean números
                    if (textoLimpio.count { it == ',' } <= 1 && textoLimpio.replace(",", "").all { it.isDigit() }) {

                        // 3. Separamos los enteros de los decimales
                        val partes = textoLimpio.split(",")
                        val parteEntera = partes[0]
                        val parteDecimal = if (partes.size > 1) "," + partes[1] else ""

                        // 4. Agrupamos la parte entera de 3 en 3 (de atrás para adelante)
                        val enterosFormateados = parteEntera
                            .reversed()
                            .chunked(3)
                            .joinToString(".")
                            .reversed()

                        // 5. Unimos todo y lo enviamos al estado
                        val resultadoFinal = enterosFormateados + parteDecimal
                        viewModel.onMontoChange(resultadoFinal)
                    }
                }
            )

            // 2. ABONO INICIAL / ADELANTO (Solo visible en modo creación)
            if (estado.idDeudaActual == 0) {
                textReutilizable(
                    textoActual = estado.abonoInicial,
                    textoFondo = "Abono / Adelanto (Opcional)",
                    textoPrefijo = "$ ",
                    tipoTeclado = KeyboardType.Decimal,
                    alEscribir = { entrada ->
                        val textoLimpio = entrada.replace(".", "")
                        if (textoLimpio.count { it == ',' } <= 1 && textoLimpio.replace(",", "").all { it.isDigit() }) {
                            val partes = textoLimpio.split(",")
                            val parteEntera = partes[0]
                            val parteDecimal = if (partes.size > 1) "," + partes[1] else ""
                            val enterosFormateados = parteEntera.reversed().chunked(3).joinToString(".").reversed()
                            viewModel.onAbonoChange(enterosFormateados + parteDecimal)
                        }
                    }
                )
            }

            // 3. NÚMERO DE CUOTAS (Solo visible en modo creación)
            if (estado.idDeudaActual == 0) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth(0.5f)) {
                        textReutilizable(
                            textoActual = estado.cuotas,
                            textoFondo = "N° Cuotas",
                            tipoTeclado = KeyboardType.Number,
                            alEscribir = { viewModel.onCuotasChange(it) }
                        )
                    }
                }
            }



            val sugerencias by viewModel.sugerenciasProductos.collectAsState()
            var expandido by remember { mutableStateOf(false) }

            ExposedDropdownMenuBox(
                expanded = expandido,
                onExpandedChange = { expandido = !expandido },
                modifier = Modifier.fillMaxWidth()
            ) {
                textReutilizable(
                    textoActual = estado.tipoDeuda,
                    textoFondo = "Producto o pedido",
                    iconoDerecho = if (expandido) Icons.Default.ArrowDropDown else Icons.Default.ArrowDropDown,
                    onIconoDerechoClick = { expandido = !expandido },
                    alEscribir = { viewModel.onTipoDeudaChange(it) },
                    modifier = Modifier.menuAnchor()
                )
                
                // Mostrar sugerencias filtradas por lo que ha escrito
                val sugerenciasFiltradas = sugerencias.filter { 
                    it.contains(estado.tipoDeuda, ignoreCase = true) && it != estado.tipoDeuda 
                }

                if (sugerenciasFiltradas.isNotEmpty()) {
                    ExposedDropdownMenu(
                        expanded = expandido,
                        onDismissRequest = { expandido = false }
                    ) {
                        sugerenciasFiltradas.forEach { sugerencia ->
                            DropdownMenuItem(
                                text = { Text(text = sugerencia) },
                                onClick = {
                                    viewModel.onTipoDeudaChange(sugerencia)
                                    expandido = false
                                }
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth(0.65f)) { // <-- CAJA REDUCIDA PARA EVITAR UNIFORMIDAD
                    textReutilizable(
                        textoActual = estado.fecha,
                        textoFondo = "Fecha",
                        iconoDerecho = Icons.Default.DateRange,
                        readOnly = true, // <-- PROTEGE EL INPUT DE ESCRITURA MANUAL Y LETRAS
                        onIconoDerechoClick = { mostrarCalendario = true },
                        alEscribir = {}
                    )
                }
            }

            // 4. DESCRIPCIÓN
            textReutilizable(
                textoActual = estado.descripcion,
                textoFondo = "Descripción",
                iconoDerecho = Icons.Default.Info,
                alEscribir = { viewModel.onDescripcionChange(it) }
            )

            // FRECUENCIA CON LA QUE VAN A CANCELAR
            Text(
                text = "FRECUENCIA DE PAGO",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = estados,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp, top = 12.dp)
            )

            val opcionesFrecuencia = listOf("SEMANAL", "QUINCENAL", "MENSUAL")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .height(45.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fondo2),
                verticalAlignment = Alignment.CenterVertically
            ){
                opcionesFrecuencia.forEach { opcion ->
                    val seleccionado = estado.frecuenciaPago == opcion

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(if (seleccionado) estados else Color.Transparent)
                            .clickable { viewModel.onFrecuenciaChange(opcion) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = opcion,
                            color = if (seleccionado) Color.White else estados,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }


        }

    }

}




@Composable
fun textReutilizable(
    textoActual: String,
    textoFondo: String,
    modifier: Modifier = Modifier,
    tipoTeclado: KeyboardType = KeyboardType.Text,
    textoPrefijo: String? = null,
    iconoIzquierdo: ImageVector? = null, // El logo normal de la izquierda
    iconoDerecho: ImageVector? = null,   // NUEVO: El logo de la derecha (Calendario/Notas)
    readOnly: Boolean = false, // <-- NUEVO PARÁMETRO PARA CONTROLAR LA EDICIÓN
    onIconoDerechoClick: (() -> Unit)? = null, // NUEVO: Acción al tocar el icono derecho
    alEscribir: (String) -> Unit
) {
    OutlinedTextField(
        value = textoActual,
        onValueChange = alEscribir,
        readOnly = readOnly, // <-- SE ASIGNA AL OUTLINEDTEXTFIELD
        placeholder = {
            Text(text = textoFondo, fontSize = 18.sp)
        },
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
        keyboardOptions = KeyboardOptions(keyboardType = tipoTeclado),

        prefix = if (textoPrefijo != null) {
            { Text(text = textoPrefijo, fontSize = 18.sp, color = Color(0xFF005b52)) }
        } else null,

        // MAGIA DEL LOGO IZQUIERDO (Ej. Signo de Dólar)
        leadingIcon = if (iconoIzquierdo != null) {
            { Icon(imageVector = iconoIzquierdo, contentDescription = null, tint = estados) }
        } else null,

        // MAGIA DEL LOGO DERECHO (Ej. Calendario)
        trailingIcon = if (iconoDerecho != null) {
            {
                // Envolvemos el icono en un IconButton para que reaccione al toque
                IconButton(onClick = { onIconoDerechoClick?.invoke() }) {
                    Icon(imageVector = iconoDerecho, contentDescription = null, tint = estados)
                }
            }
        } else null,

        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 7.dp, vertical = 7.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = estados,
            unfocusedBorderColor = fondo2,
            unfocusedTextColor = Color.Black,
            unfocusedContainerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent
        )
    )
}

@Composable
fun btnDeuda(
    alPresionar: () -> Unit
) {

    Button(
        onClick = alPresionar, modifier = Modifier.fillMaxWidth()
            .height(70.dp).padding(horizontal = 35.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = estados)
    )
    {
        Text(
            "REGISTRAR DEUDA ", color = Color.White, fontSize = 25.sp
        )
    }
}
