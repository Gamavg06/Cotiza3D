package com.example.cotiza3d.ui.quote

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.cotiza3d.domain.stl.StlFileManager
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cotiza3d.data.DataRepository
import com.example.cotiza3d.data.model.Client
import com.example.cotiza3d.data.model.MaterialItem
import com.example.cotiza3d.data.model.PrinterItem
import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.QuoteItem
import com.example.cotiza3d.domain.CostCalculator
import com.example.cotiza3d.ui.components.LiveBreakdownCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateQuoteScreen(
    quoteId: String?,
    repository: DataRepository,
    onBackClick: () -> Unit,
    onContinueToPhotosClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val config by repository.workshopConfigFlow.collectAsState(initial = repository.getWorkshopConfig())
    val materials by repository.materialsFlow.collectAsState(initial = repository.getMaterials())
    val printers by repository.printersFlow.collectAsState(initial = repository.getPrinters())

    val existingQuote = remember(quoteId) {
        quoteId?.let { repository.getQuoteById(it) }
    }

    var folio by remember { mutableStateOf(existingQuote?.folio ?: repository.getNextFolio()) }
    var projectName by remember { mutableStateOf(existingQuote?.projectName ?: "") }
    var clientName by remember { mutableStateOf(existingQuote?.client?.name ?: "") }
    var clientPhone by remember { mutableStateOf(existingQuote?.client?.phone ?: "") }
    var clientEmail by remember { mutableStateOf(existingQuote?.client?.email ?: "") }

    var profitMargin by remember {
        mutableDoubleStateOf(existingQuote?.profitMarginPercent ?: config.defaultProfitMarginPercent)
    }
    var advanceDeposit by remember {
        mutableDoubleStateOf(existingQuote?.advanceDeposit ?: 0.0)
    }
    var notes by remember { mutableStateOf(existingQuote?.notes ?: "") }

    var items by remember {
        mutableStateOf(
            existingQuote?.items ?: listOf(
                QuoteItem(
                    pieceName = "Pieza Principal",
                    quantity = 1,
                    materialName = materials.firstOrNull()?.displayName ?: "PLA+",
                    costPerGram = materials.firstOrNull()?.costPerGram ?: 0.022,
                    grams = 80.0,
                    printHours = 4.5,
                    failureMarginPercent = config.porcentajeDesperdicioDefecto
                )
            )
        )
    }

    // Objeto Quote en vivo para el cálculo continuo
    val liveQuote = remember(folio, projectName, clientName, clientPhone, clientEmail, items, profitMargin, advanceDeposit, notes) {
        Quote(
            id = existingQuote?.id ?: java.util.UUID.randomUUID().toString(),
            folio = folio,
            projectName = projectName.ifBlank { items.firstOrNull()?.pieceName ?: "Proyecto 3D" },
            client = Client(name = clientName, phone = clientPhone, email = clientEmail),
            items = items,
            profitMarginPercent = profitMargin,
            advanceDeposit = advanceDeposit,
            notes = notes
        )
    }

    val liveBreakdown = CostCalculator.calculateQuoteCost(liveQuote, config)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (existingQuote != null) "Editar Cotización" else "Nueva Cotización",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Folio: $folio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Button(
                    onClick = {
                        // Guardar la cotización actual
                        repository.saveQuote(liveQuote)
                        onContinueToPhotosClick(liveQuote.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Continuar a Fotos de la Pieza",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(imageVector = Icons.Default.ArrowForward, contentDescription = null)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Calculation Card
            item {
                LiveBreakdownCard(breakdown = liveBreakdown, config = config)
            }

            // 2. Sección Datos del Cliente
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Información del Proyecto y Cliente",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = projectName,
                            onValueChange = { projectName = it },
                            label = { Text("Nombre del Proyecto (ej. Gabinete XH-128)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = clientName,
                            onValueChange = { clientName = it },
                            label = { Text("Nombre del Cliente") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = clientPhone,
                                onValueChange = { clientPhone = it },
                                label = { Text("Teléfono / WhatsApp") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = clientEmail,
                                onValueChange = { clientEmail = it },
                                label = { Text("Correo (opcional)") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            // 3. Encabezado de Piezas e Ítems
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PrecisionManufacturing,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Piezas a Imprimir (${items.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val defaultMat = materials.firstOrNull()
                            items = items + QuoteItem(
                                pieceName = "Pieza #${items.size + 1}",
                                quantity = 1,
                                materialName = defaultMat?.displayName ?: "PLA+",
                                costPerGram = defaultMat?.costPerGram ?: 0.022,
                                grams = 50.0,
                                printHours = 3.0,
                                failureMarginPercent = config.porcentajeDesperdicioDefecto
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Agregar Pieza")
                    }
                }
            }

            // 4. Lista de Piezas
            itemsIndexed(items) { index, item ->
                QuoteItemEditorCard(
                    item = item,
                    itemNumber = index + 1,
                    printers = printers,
                    materials = materials,
                    canDelete = items.size > 1,
                    onUpdate = { updatedItem ->
                        val updatedList = items.toMutableList()
                        updatedList[index] = updatedItem
                        items = updatedList
                    },
                    onDelete = {
                        if (items.size > 1) {
                            val updatedList = items.toMutableList()
                            updatedList.removeAt(index)
                            items = updatedList
                        }
                    }
                )
            }

            // 5. Condiciones Financieras (Margen y Anticipo)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Parámetros Financieros & Cobro",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Margen de Utilidad
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Margen de Ganancia:")
                            Text(
                                text = "${profitMargin.toInt()}%",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = profitMargin.toFloat(),
                            onValueChange = { profitMargin = it.toDouble() },
                            valueRange = 10f..300f
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Anticipo
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = if (advanceDeposit == 0.0) "" else advanceDeposit.toString(),
                                onValueChange = { advanceDeposit = it.toDoubleOrNull() ?: 0.0 },
                                label = { Text("Anticipo (${config.currencySymbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )

                            // Botón rápido 50% de anticipo
                            Button(
                                onClick = {
                                    val total = liveBreakdown.totalSalePrice
                                    advanceDeposit = (total * 0.50)
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("50% Anticipo")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Notas adicionales
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notas para el comprobante (colores, acabados)") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteItemEditorCard(
    item: QuoteItem,
    itemNumber: Int,
    printers: List<PrinterItem>,
    materials: List<MaterialItem>,
    canDelete: Boolean,
    onUpdate: (QuoteItem) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isReadingStl by remember { mutableStateOf(false) }

    val matchedPrinter = printers.find { it.id == item.printerType || it.name == item.printerName }
    val currentPrinterSpeed = matchedPrinter?.speedGramsPerHour ?: when (item.printerType) {
        "fdm_fast" -> 32.0
        "fdm_large" -> 18.0
        "sla_resin" -> 20.0
        else -> 15.0
    }

    var showPrinterDialog by remember { mutableStateOf(false) }
    var printerSearchQuery by remember { mutableStateOf("") }

    var showMaterialDialog by remember { mutableStateOf(false) }
    var materialSearchQuery by remember { mutableStateOf("") }

    val stlFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isReadingStl = true
                try {
                    val result = StlFileManager.processStlUri(context, uri)
                    val estHours = Math.round((result.estimatedGrams / currentPrinterSpeed) * 100.0) / 100.0
                    onUpdate(
                        item.copy(
                            pieceName = result.pieceName,
                            grams = Math.round(result.estimatedGrams).toDouble(),
                            printHours = estHours,
                            photoUris = item.photoUris + result.renderedPhotoUri
                        )
                    )
                    val h = estHours.toInt()
                    val m = Math.round((estHours - h) * 60).toInt()
                    val timeFormatted = if (h > 0) "${h}h ${m}m" else "${m}m"
                    Toast.makeText(context, "¡STL cargado! ${result.dimensionsLabel} • Tiempo est: $timeFormatted", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Error al procesar STL: ${e.message}", Toast.LENGTH_SHORT).show()
                } finally {
                    isReadingStl = false
                }
            }
        }
    }

    // Diálogo Buscador de Impresoras
    if (showPrinterDialog) {
        val filteredPrinters = remember(printerSearchQuery, printers) {
            if (printerSearchQuery.isBlank()) printers
            else printers.filter {
                it.name.contains(printerSearchQuery, ignoreCase = true) ||
                it.type.contains(printerSearchQuery, ignoreCase = true) ||
                (it.isGeneric && "generica".contains(printerSearchQuery, ignoreCase = true))
            }
        }

        AlertDialog(
            onDismissRequest = { showPrinterDialog = false; printerSearchQuery = "" },
            title = {
                Text(
                    text = "Seleccionar Impresora 3D",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = printerSearchQuery,
                        onValueChange = { printerSearchQuery = it },
                        placeholder = { Text("Buscar modelo o tipo...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (printerSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { printerSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(filteredPrinters) { p ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val newEstimatedHours = if (item.grams > 0) {
                                            Math.round((item.grams / p.speedGramsPerHour) * 100.0) / 100.0
                                        } else item.printHours
                                        onUpdate(
                                            item.copy(
                                                printerType = p.id,
                                                printerName = p.name,
                                                printHours = newEstimatedHours
                                            )
                                        )
                                        showPrinterDialog = false
                                        printerSearchQuery = ""
                                    }
                                    .padding(vertical = 8.dp),
                                color = Color.Transparent
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (p.isGeneric) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.padding(end = 6.dp)
                                            ) {
                                                Text(
                                                    text = "GENÉRICA",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = p.name,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Tipo: ${p.type.uppercase()} • Velocidad: ${p.speedGramsPerHour.toInt()} g/h",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showPrinterDialog = false; printerSearchQuery = "" }) {
                    Text("Cerrar")
                }
            }
        )
    }

    // Diálogo Buscador de Materiales / Filamentos
    if (showMaterialDialog) {
        val filteredMaterials = remember(materialSearchQuery, materials) {
            if (materialSearchQuery.isBlank()) materials
            else materials.filter {
                it.displayName.contains(materialSearchQuery, ignoreCase = true) ||
                it.brand.contains(materialSearchQuery, ignoreCase = true) ||
                it.type.contains(materialSearchQuery, ignoreCase = true) ||
                it.color.contains(materialSearchQuery, ignoreCase = true) ||
                (it.isGeneric && "generico".contains(materialSearchQuery, ignoreCase = true))
            }
        }

        AlertDialog(
            onDismissRequest = { showMaterialDialog = false; materialSearchQuery = "" },
            title = {
                Text(
                    text = "Seleccionar Filamento / Resina",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = materialSearchQuery,
                        onValueChange = { materialSearchQuery = it },
                        placeholder = { Text("Buscar marca, tipo o color...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (materialSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { materialSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(filteredMaterials) { m ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUpdate(
                                            item.copy(
                                                materialId = m.id,
                                                materialName = "${m.brand} ${m.type} (${m.color})",
                                                costPerGram = m.costPerGram
                                            )
                                        )
                                        showMaterialDialog = false
                                        materialSearchQuery = ""
                                    }
                                    .padding(vertical = 8.dp),
                                color = Color.Transparent
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (m.isGeneric) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.padding(end = 6.dp)
                                            ) {
                                                Text(
                                                    text = "GENÉRICO",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${m.brand} ${m.type} (${m.color})",
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$${String.format(java.util.Locale.US, "%.2f", m.spoolPrice)} MXN/kg  ($${String.format(java.util.Locale.US, "%.3f", m.costPerGram)} MXN/g)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showMaterialDialog = false; materialSearchQuery = "" }) {
                    Text("Cerrar")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pieza #$itemNumber",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar pieza",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Botón de Cargar Archivo STL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { stlFileLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (isReadingStl) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generando 3D...", fontSize = 11.sp)
                    } else {
                        Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cargar .STL (Auto-render)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (item.photoUris.isNotEmpty()) {
                    Text(
                        text = "${item.photoUris.size} render(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Vista previa visual inmediata del render 3D / fotos
            if (item.photoUris.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(item.photoUris) { pIdx, uriStr ->
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        ) {
                            AsyncImage(
                                model = uriStr,
                                contentDescription = "Previsualización 3D de la pieza",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = {
                                    val updatedPhotos = item.photoUris.toMutableList().apply { removeAt(pIdx) }
                                    onUpdate(item.copy(photoUris = updatedPhotos))
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(20.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Quitar render",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nombre de la pieza y Cantidad
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = item.pieceName,
                    onValueChange = { onUpdate(item.copy(pieceName = it)) },
                    label = { Text("Nombre de la pieza / Modelo") },
                    modifier = Modifier.weight(1.5f),
                    singleLine = true
                )

                // Stepper de Cantidad
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    IconButton(
                        onClick = { if (item.quantity > 1) onUpdate(item.copy(quantity = item.quantity - 1)) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Menos")
                    }

                    Text(
                        text = "${item.quantity} u.",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    IconButton(
                        onClick = { onUpdate(item.copy(quantity = item.quantity + 1)) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Más")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector con Buscador de Impresora 3D
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = item.printerName.ifBlank { "Seleccionar Impresora 3D" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tipo de Impresora 3D (Buscador)") },
                    trailingIcon = {
                        IconButton(onClick = { showPrinterDialog = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Buscar impresora")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { showPrinterDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Selector con Buscador de Filamento / Resina
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = item.materialName.ifBlank { "Seleccionar Filamento / Resina" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Filamento / Resina ($ MXN) (Buscador)") },
                    trailingIcon = {
                        IconButton(onClick = { showMaterialDialog = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Buscar filamento")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { showMaterialDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Gramos de Filamento
            Text(text = "Consumo de Material (Gramos)", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = if (item.grams == 0.0) "" else item.grams.toString(),
                    onValueChange = {
                        val gramsVal = it.toDoubleOrNull() ?: 0.0
                        val autoHours = if (gramsVal > 0) Math.round((gramsVal / currentPrinterSpeed) * 100.0) / 100.0 else item.printHours
                        onUpdate(item.copy(grams = gramsVal, printHours = autoHours))
                    },
                    label = { Text("Gramos (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                SuggestionChip(
                    onClick = {
                        val g = item.grams + 10
                        val autoHours = Math.round((g / currentPrinterSpeed) * 100.0) / 100.0
                        onUpdate(item.copy(grams = g, printHours = autoHours))
                    },
                    label = { Text("+10g") }
                )
                SuggestionChip(
                    onClick = {
                        val g = item.grams + 50
                        val autoHours = Math.round((g / currentPrinterSpeed) * 100.0) / 100.0
                        onUpdate(item.copy(grams = g, printHours = autoHours))
                    },
                    label = { Text("+50g") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tiempo Estimado de Impresión: Separado en Horas y Minutos
            val currentTotalHours = item.printHours
            val currentH = currentTotalHours.toInt().coerceAtLeast(0)
            val currentM = (Math.round((currentTotalHours - currentH) * 60)).toInt().coerceIn(0, 59)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Tiempo de Impresión", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = "⏱️ ${currentH}h ${currentM}m (${String.format(java.util.Locale.US, "%.2f", currentTotalHours)} hrs)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = currentH.toString(),
                    onValueChange = { input ->
                        val h = input.toIntOrNull() ?: 0
                        val newTotal = h + (currentM / 60.0)
                        onUpdate(item.copy(printHours = Math.round(newTotal * 100.0) / 100.0))
                    },
                    label = { Text("Horas (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                OutlinedTextField(
                    value = currentM.toString(),
                    onValueChange = { input ->
                        val m = (input.toIntOrNull() ?: 0).coerceIn(0, 59)
                        val newTotal = currentH + (m / 60.0)
                        onUpdate(item.copy(printHours = Math.round(newTotal * 100.0) / 100.0))
                    },
                    label = { Text("Minutos (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                FilledTonalButton(
                    onClick = {
                        val autoH = (item.grams / currentPrinterSpeed).coerceAtLeast(0.2)
                        onUpdate(item.copy(printHours = Math.round(autoH * 100.0) / 100.0))
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Auto", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Estimación aproximada. Para mayor exactitud, captura el tiempo de tu laminador (Bambu Studio, Cura, PrusaSlicer)",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD97706),
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Mano de Obra / Acabado Manual
            Text(text = "Mano de Obra y Acabado Manual", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = if (item.finishingMinutes == 0) "" else item.finishingMinutes.toString(),
                    onValueChange = { input ->
                        val mins = input.toIntOrNull() ?: 0
                        onUpdate(item.copy(finishingMinutes = mins))
                    },
                    label = { Text("Acabado (min)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.weight(1.3f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = item.finishingPerUnit,
                        onCheckedChange = { onUpdate(item.copy(finishingPerUnit = it)) }
                    )
                    Text(
                        text = "Multiplicar por unidades",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Origen del Diseño 3D
            Text(text = "Origen del Diseño 3D", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))
            val isClient = item.designOrigin != "workshop"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onUpdate(item.copy(designOrigin = "client")) },
                    modifier = Modifier.weight(1f),
                    colors = if (isClient) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) else ButtonDefaults.outlinedButtonColors(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Diseño Cliente ($0)", fontSize = 11.sp, fontWeight = if (isClient) FontWeight.Bold else FontWeight.Normal)
                }
                OutlinedButton(
                    onClick = {
                        onUpdate(item.copy(
                            designOrigin = "workshop",
                            designRate = if (item.designRate <= 0.0) 150.0 else item.designRate,
                            designHours = if (item.designHours <= 0.0) 1.0 else item.designHours
                        ))
                    },
                    modifier = Modifier.weight(1f),
                    colors = if (!isClient) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) else ButtonDefaults.outlinedButtonColors(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Hecho por Taller", fontSize = 11.sp, fontWeight = if (!isClient) FontWeight.Bold else FontWeight.Normal)
                }
            }

            if (!isClient) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = item.designHours.toString(),
                        onValueChange = { input ->
                            val h = input.toDoubleOrNull() ?: 1.0
                            onUpdate(item.copy(designHours = h))
                        },
                        label = { Text("Horas Diseño") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = item.designRate.toInt().toString(),
                        onValueChange = { input ->
                            val r = input.toDoubleOrNull() ?: 150.0
                            onUpdate(item.copy(designRate = r))
                        },
                        label = { Text("Tarifa $/h") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = if (item.designFixedFee == 0.0) "" else item.designFixedFee.toInt().toString(),
                        onValueChange = { input ->
                            val f = input.toDoubleOrNull() ?: 0.0
                            onUpdate(item.copy(designFixedFee = f))
                        },
                        label = { Text("Fijo ($)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = item.designRevisions,
                    onValueChange = { onUpdate(item.copy(designRevisions = it)) },
                    label = { Text("Revisiones y Alcance Incluido") },
                    placeholder = { Text("Ej. 2 rondas de modificaciones") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Costos Extra y Desperdicio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = if (item.extraServicesCost == 0.0) "" else item.extraServicesCost.toString(),
                    onValueChange = { onUpdate(item.copy(extraServicesCost = it.toDoubleOrNull() ?: 0.0)) },
                    label = { Text("Servicios Extra ($ MXN)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                OutlinedTextField(
                    value = item.failureMarginPercent.toString(),
                    onValueChange = { onUpdate(item.copy(failureMarginPercent = it.toDoubleOrNull() ?: 0.0)) },
                    label = { Text("% Fallo / Soportes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
    }
}
