package com.example.cotiza3d.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cotiza3d.data.DataRepository
import com.example.cotiza3d.data.model.MaterialItem
import com.example.cotiza3d.data.model.WorkshopConfig
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: DataRepository,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialConfig = repository.getWorkshopConfig()
    val materials by repository.materialsFlow.collectAsState(initial = repository.getMaterials())

    var businessName by remember { mutableStateOf(initialConfig.businessName) }
    var phone by remember { mutableStateOf(initialConfig.phone) }
    var email by remember { mutableStateOf(initialConfig.email) }
    var address by remember { mutableStateOf(initialConfig.address) }
    var currencySymbol by remember { mutableStateOf(initialConfig.currencySymbol) }

    var electricityKwhPrice by remember { mutableDoubleStateOf(initialConfig.electricityKwhPrice) }
    var printerWattage by remember { mutableDoubleStateOf(initialConfig.printerWattage) }
    var machineDepreciationPerHour by remember { mutableDoubleStateOf(initialConfig.machineDepreciationPerHour) }
    var hourlyLaborRate by remember { mutableDoubleStateOf(initialConfig.hourlyLaborRate) }
    var orderPreparationFee by remember { mutableDoubleStateOf(initialConfig.orderPreparationFee) }
    var minimumQuoteFee by remember { mutableDoubleStateOf(initialConfig.minimumQuoteFee) }
    var defaultDesignHourlyRate by remember { mutableDoubleStateOf(initialConfig.defaultDesignHourlyRate) }
    var applyMarginToDesign by remember { mutableStateOf(initialConfig.applyMarginToDesign) }
    var defaultProfitMargin by remember { mutableDoubleStateOf(initialConfig.defaultProfitMarginPercent) }
    var paymentInstructions by remember { mutableStateOf(initialConfig.paymentInstructions) }
    var warrantyTerms by remember { mutableStateOf(initialConfig.warrantyTerms) }
    var tursoUrl by remember { mutableStateOf(initialConfig.tursoDatabaseUrl) }
    var tursoToken by remember { mutableStateOf(initialConfig.tursoAuthToken) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddMaterialDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Configuración del Taller",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val updatedConfig = initialConfig.copy(
                                businessName = businessName,
                                phone = phone,
                                email = email,
                                address = address,
                                currencySymbol = currencySymbol,
                                electricityKwhPrice = electricityKwhPrice,
                                printerWattage = printerWattage,
                                machineDepreciationPerHour = machineDepreciationPerHour,
                                hourlyLaborRate = hourlyLaborRate,
                                orderPreparationFee = orderPreparationFee,
                                minimumQuoteFee = minimumQuoteFee,
                                defaultDesignHourlyRate = defaultDesignHourlyRate,
                                applyMarginToDesign = applyMarginToDesign,
                                defaultProfitMarginPercent = defaultProfitMargin,
                                paymentInstructions = paymentInstructions,
                                warrantyTerms = warrantyTerms,
                                tursoDatabaseUrl = tursoUrl,
                                tursoAuthToken = tursoToken
                            )
                            repository.saveWorkshopConfig(updatedConfig)
                            scope.launch {
                                snackbarHostState.showSnackbar("Configuración guardada correctamente")
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = "Guardar")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Datos de Identidad del Taller
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Marca y Comprobantes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = businessName,
                            onValueChange = { businessName = it },
                            label = { Text("Nombre del Taller / Negocio") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Teléfono de Contacto") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = currencySymbol,
                                onValueChange = { currencySymbol = it },
                                label = { Text("Moneda") },
                                modifier = Modifier.weight(0.5f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Correo Electrónico") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = paymentInstructions,
                            onValueChange = { paymentInstructions = it },
                            label = { Text("Instrucciones de Pago (SPEI / Transferencia)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = warrantyTerms,
                            onValueChange = { warrantyTerms = it },
                            label = { Text("Términos de Cotización y Garantía") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Sincronización en la Nube con Turso (libSQL)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sincronización Celular ↔ PC (Turso)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = tursoUrl,
                            onValueChange = { tursoUrl = it },
                            label = { Text("Turso Database URL") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tursoToken,
                            onValueChange = { tursoToken = it },
                            label = { Text("Turso Auth Token") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        var isTestingSync by remember { mutableStateOf(false) }
                        Button(
                            onClick = {
                                val updatedConfig = initialConfig.copy(
                                    tursoDatabaseUrl = tursoUrl,
                                    tursoAuthToken = tursoToken
                                )
                                repository.saveWorkshopConfig(updatedConfig)
                                scope.launch {
                                    isTestingSync = true
                                    val result = repository.syncWithTurso()
                                    snackbarHostState.showSnackbar(result.message)
                                    isTestingSync = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isTestingSync) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Conectando y Sincronizando...")
                            } else {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Probar Conexión y Sincronizar Ahora")
                            }
                        }
                    }
                }
            }

            // 2. Parámetros de Costo de Máquina y Energía
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.PrecisionManufacturing, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tarifas de Máquina y Electricidad", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = electricityKwhPrice.toString(),
                                onValueChange = { electricityKwhPrice = it.toDoubleOrNull() ?: 0.15 },
                                label = { Text("Costo kWh ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = printerWattage.toString(),
                                onValueChange = { printerWattage = it.toDoubleOrNull() ?: 150.0 },
                                label = { Text("Consumo (Watts)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = machineDepreciationPerHour.toString(),
                                onValueChange = { machineDepreciationPerHour = it.toDoubleOrNull() ?: 0.5 },
                                label = { Text("Desgaste/Hora ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = defaultProfitMargin.toString(),
                                onValueChange = { defaultProfitMargin = it.toDoubleOrNull() ?: 50.0 },
                                label = { Text("% Margen Defecto") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Tarifas de Taller, Mano de Obra y Mínimos", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hourlyLaborRate.toInt().toString(),
                                onValueChange = { hourlyLaborRate = it.toDoubleOrNull() ?: 100.0 },
                                label = { Text("Mano Obra ($/h)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = orderPreparationFee.toInt().toString(),
                                onValueChange = { orderPreparationFee = it.toDoubleOrNull() ?: 30.0 },
                                label = { Text("Preparación Pedido ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = minimumQuoteFee.toInt().toString(),
                                onValueChange = { minimumQuoteFee = it.toDoubleOrNull() ?: 150.0 },
                                label = { Text("Cargo Mínimo Cotización ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = defaultDesignHourlyRate.toInt().toString(),
                                onValueChange = { defaultDesignHourlyRate = it.toDoubleOrNull() ?: 150.0 },
                                label = { Text("Tarifa Diseño 3D ($/h)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = applyMarginToDesign,
                                onCheckedChange = { applyMarginToDesign = it }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Aplicar margen de ganancia también al Diseño 3D", fontSize = 12.sp)
                        }
                    }
                }
            }

            // 3. Catálogo de Bobinas y Materiales
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Catálogo de Filamentos (${materials.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showAddMaterialDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nuevo Rollo")
                    }
                }
            }

            items(materials) { mat ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "${mat.brand} ${mat.type} (${mat.color})", fontWeight = FontWeight.Bold)
                            Text(
                                text = "Bobina ${mat.spoolWeightGrams.toInt()}g: $${mat.spoolPrice}  ->  $${String.format(Locale.US, "%.4f", mat.costPerGram)}/g",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { repository.deleteMaterial(mat.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }

    if (showAddMaterialDialog) {
        var brand by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("PLA") }
        var color by remember { mutableStateOf("Negro") }
        var price by remember { mutableStateOf("25.0") }
        var weight by remember { mutableStateOf("1000") }

        AlertDialog(
            onDismissRequest = { showAddMaterialDialog = false },
            title = { Text("Registrar Nuevo Filamento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Marca (ej. Sunlu, eSun)") })
                    OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Tipo (PLA, PETG, ABS, TPU)") })
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Color") })
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Precio por Bobina ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it },
                        label = { Text("Peso en Gramos") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newMat = MaterialItem(
                            brand = if (brand.isNotBlank()) brand else "Genérico",
                            type = type,
                            color = color,
                            spoolPrice = price.toDoubleOrNull() ?: 20.0,
                            spoolWeightGrams = weight.toDoubleOrNull() ?: 1000.0
                        )
                        repository.saveMaterial(newMat)
                        showAddMaterialDialog = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMaterialDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
