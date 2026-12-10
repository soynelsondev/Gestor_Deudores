@file:OptIn(ExperimentalMaterial3Api::class)
package com.example.gestor_deudores.ui.home



import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gestor_deudores.data.database.EstadoDeuda
import com.example.gestor_deudores.data.database.TipoMovimiento
import com.example.gestor_deudores.ui.home.HomeViewModel
import com.example.gestor_deudores.ui.theme.fondo
import com.example.gestor_deudores.ui.theme.fondo2
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HistorialDeudorView(idDeudor: Int, viewModel: HomeViewModel, onVolver: () -> Unit) {
    // Ejecutamos la consulta y la convertimos en un estado reactivo
    val listaHistorial by viewModel.obtenerHistorialDeudor(idDeudor).collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("HISTORIAL DE PAGOS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = fondo2)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(fondo)
                .padding(16.dp)
        ) {
            items(listaHistorial) { registro ->
                val esAbono = registro.tipo == TipoMovimiento.ABONO
                val esDevolucion = registro.tipo == TipoMovimiento.DEVOLUCION
                val esAnulada = registro.estado == EstadoDeuda.ANULADA || registro.estado == EstadoDeuda.CANCELADA_ANTIGUA

                val colorMonto = when {
                    esAnulada -> Color.Gray
                    esAbono -> Color(0xFF388E3C)
                    esDevolucion -> Color.Red
                    else -> Color.Black
                }

                val formatoUSD = NumberFormat.getCurrencyInstance(Locale("en", "US"))
                // La devolución se guarda con montoInicial positivo, el abono con montoRestante negativo. Mostramos valor absoluto.
                val valorAbsolutoMonto = if (esDevolucion) registro.montoInicial else Math.abs(registro.montoRestante)
                val montoMostrado = formatoUSD.format(valorAbsolutoMonto)

                val prefijoMonto = when {
                    esDevolucion -> "-"
                    esAbono -> "-"
                    else -> "+"
                }

                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(2.dp),
                    colors = CardDefaults.cardColors(containerColor = if (esAnulada) Color(0xFFF5F5F5) else Color.White)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = registro.tipoDeuda.uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (esAnulada) Color.Gray else fondo2,
                                    fontSize = 14.sp,
                                    textDecoration = if (esAnulada) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (esAnulada) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(Color.Red.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("ANULADA", color = Color.Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = registro.fecha, color = Color.Gray, fontSize = 12.sp)
                            if (registro.descripcion.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = registro.descripcion, color = Color.DarkGray, fontSize = 12.sp)
                            }
                        }

                        Text(
                            text = "$prefijoMonto$montoMostrado",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colorMonto,
                            textDecoration = if (esAnulada) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }
        }
    }
}