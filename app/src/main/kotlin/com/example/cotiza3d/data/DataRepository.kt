package com.example.cotiza3d.data

import android.content.Context
import com.example.cotiza3d.data.model.Client
import com.example.cotiza3d.data.model.MaterialItem
import com.example.cotiza3d.data.model.PrinterItem
import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.QuoteItem
import com.example.cotiza3d.data.model.QuoteStatus
import com.example.cotiza3d.data.model.WorkshopConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface DataRepository {
    val quotesFlow: Flow<List<Quote>>
    val materialsFlow: Flow<List<MaterialItem>>
    val printersFlow: Flow<List<PrinterItem>>
    val workshopConfigFlow: Flow<WorkshopConfig>

    fun getQuotes(): List<Quote>
    fun getQuoteById(id: String): Quote?
    fun saveQuote(quote: Quote)
    fun deleteQuote(id: String)
    fun updateQuoteStatus(id: String, status: QuoteStatus)

    fun getMaterials(): List<MaterialItem>
    fun saveMaterial(material: MaterialItem)
    fun deleteMaterial(id: String)

    fun getPrinters(): List<PrinterItem>

    fun getWorkshopConfig(): WorkshopConfig
    fun saveWorkshopConfig(config: WorkshopConfig)

    fun getNextFolio(): String

    suspend fun syncWithTurso(): com.example.cotiza3d.domain.sync.SyncResult
}

class LocalDataRepository(private val context: Context) : DataRepository {

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val quotesFile = File(context.filesDir, "quotes.json")
    private val materialsFile = File(context.filesDir, "materials.json")
    private val printersFile = File(context.filesDir, "printers.json")
    private val configFile = File(context.filesDir, "workshop_config.json")

    private val _quotesFlow = MutableStateFlow<List<Quote>>(emptyList())
    override val quotesFlow: Flow<List<Quote>> = _quotesFlow.asStateFlow()

    private val _materialsFlow = MutableStateFlow<List<MaterialItem>>(emptyList())
    override val materialsFlow: Flow<List<MaterialItem>> = _materialsFlow.asStateFlow()

    private val _printersFlow = MutableStateFlow<List<PrinterItem>>(emptyList())
    override val printersFlow: Flow<List<PrinterItem>> = _printersFlow.asStateFlow()

    private val _workshopConfigFlow = MutableStateFlow(WorkshopConfig())
    override val workshopConfigFlow: Flow<WorkshopConfig> = _workshopConfigFlow.asStateFlow()

    init {
        loadInitialData()
        scope.launch {
            try {
                syncWithTurso()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun loadInitialData() {
        // Cargar Configuración de Taller
        val config = if (configFile.exists()) {
            try {
                json.decodeFromString<WorkshopConfig>(configFile.readText())
            } catch (e: Exception) {
                WorkshopConfig()
            }
        } else {
            val defaultConfig = WorkshopConfig()
            saveWorkshopConfig(defaultConfig)
            defaultConfig
        }
        _workshopConfigFlow.value = config

        // Cargar Materiales
        val materials = if (materialsFile.exists()) {
            try {
                json.decodeFromString<List<MaterialItem>>(materialsFile.readText())
            } catch (e: Exception) {
                defaultMaterials()
            }
        } else {
            val defaults = defaultMaterials()
            persistMaterials(defaults)
            defaults
        }
        _materialsFlow.value = materials

        // Cargar Impresoras
        val printers = if (printersFile.exists()) {
            try {
                json.decodeFromString<List<PrinterItem>>(printersFile.readText())
            } catch (e: Exception) {
                defaultPrinters()
            }
        } else {
            val defaults = defaultPrinters()
            persistPrinters(defaults)
            defaults
        }
        _printersFlow.value = printers

        // Cargar Cotizaciones
        val quotes = if (quotesFile.exists()) {
            try {
                json.decodeFromString<List<Quote>>(quotesFile.readText())
            } catch (e: Exception) {
                sampleQuotes()
            }
        } else {
            val samples = sampleQuotes()
            persistQuotes(samples)
            samples
        }
        _quotesFlow.value = quotes
    }

    private fun defaultPrinters(): List<PrinterItem> = listOf(
        // Bambu Lab
        PrinterItem(id = "bambu_a1_mini", name = "Bambu Lab A1 mini", type = "fdm_fast", speedGramsPerHour = 20.0, wattage = 80.0, wearRateHourly = 10.0, isGeneric = false),
        PrinterItem(id = "bambu_a1", name = "Bambu Lab A1", type = "fdm_fast", speedGramsPerHour = 25.0, wattage = 100.0, wearRateHourly = 12.0, isGeneric = false),
        PrinterItem(id = "bambu_p1p", name = "Bambu Lab P1P", type = "fdm_fast", speedGramsPerHour = 32.0, wattage = 105.0, wearRateHourly = 14.0, isGeneric = false),
        PrinterItem(id = "bambu_p1s", name = "Bambu Lab P1S", type = "fdm_fast", speedGramsPerHour = 32.0, wattage = 110.0, wearRateHourly = 14.0, isGeneric = false),
        PrinterItem(id = "bambu_x1c", name = "Bambu Lab X1 Carbon", type = "fdm_fast", speedGramsPerHour = 32.0, wattage = 120.0, wearRateHourly = 15.0, isGeneric = false),
        PrinterItem(id = "bambu_h2d", name = "Bambu Lab H2D", type = "fdm_fast", speedGramsPerHour = 35.0, wattage = 200.0, wearRateHourly = 18.0, isGeneric = false),
        // Creality
        PrinterItem(id = "creality_ender3_v2", name = "Creality Ender 3 V2", type = "fdm_std", speedGramsPerHour = 14.0, wattage = 120.0, wearRateHourly = 8.0, isGeneric = false),
        PrinterItem(id = "creality_ender3_v3_se", name = "Creality Ender 3 V3 SE", type = "fdm_std", speedGramsPerHour = 20.0, wattage = 100.0, wearRateHourly = 9.0, isGeneric = false),
        PrinterItem(id = "creality_ender3_v3_ke", name = "Creality Ender 3 V3 KE", type = "fdm_fast", speedGramsPerHour = 28.0, wattage = 110.0, wearRateHourly = 10.0, isGeneric = false),
        PrinterItem(id = "creality_k1", name = "Creality K1", type = "fdm_fast", speedGramsPerHour = 32.0, wattage = 150.0, wearRateHourly = 13.0, isGeneric = false),
        PrinterItem(id = "creality_k1_max", name = "Creality K1 Max", type = "fdm_fast", speedGramsPerHour = 32.0, wattage = 170.0, wearRateHourly = 14.0, isGeneric = false),
        PrinterItem(id = "creality_k2_plus", name = "Creality K2 Plus", type = "fdm_fast", speedGramsPerHour = 35.0, wattage = 250.0, wearRateHourly = 17.0, isGeneric = false),
        PrinterItem(id = "creality_cr_m4", name = "Creality CR-M4", type = "fdm_large", speedGramsPerHour = 18.0, wattage = 350.0, wearRateHourly = 16.0, isGeneric = false),
        // Prusa
        PrinterItem(id = "prusa_mini", name = "Prusa Mini+", type = "fdm_std", speedGramsPerHour = 12.0, wattage = 80.0, wearRateHourly = 7.0, isGeneric = false),
        PrinterItem(id = "prusa_mk3s", name = "Prusa MK3S+", type = "fdm_std", speedGramsPerHour = 14.0, wattage = 120.0, wearRateHourly = 8.0, isGeneric = false),
        PrinterItem(id = "prusa_mk4s", name = "Prusa MK4S", type = "fdm_std", speedGramsPerHour = 20.0, wattage = 120.0, wearRateHourly = 9.0, isGeneric = false),
        PrinterItem(id = "prusa_xl", name = "Prusa XL", type = "fdm_large", speedGramsPerHour = 25.0, wattage = 200.0, wearRateHourly = 15.0, isGeneric = false),
        // Elegoo
        PrinterItem(id = "elegoo_neptune4", name = "Elegoo Neptune 4", type = "fdm_fast", speedGramsPerHour = 22.0, wattage = 140.0, wearRateHourly = 10.0, isGeneric = false),
        PrinterItem(id = "elegoo_neptune4_pro", name = "Elegoo Neptune 4 Pro", type = "fdm_fast", speedGramsPerHour = 22.0, wattage = 140.0, wearRateHourly = 10.0, isGeneric = false),
        PrinterItem(id = "elegoo_neptune4_max", name = "Elegoo Neptune 4 Max", type = "fdm_large", speedGramsPerHour = 22.0, wattage = 250.0, wearRateHourly = 16.0, isGeneric = false),
        PrinterItem(id = "elegoo_saturn3", name = "Elegoo Saturn 3 Ultra (Resina)", type = "sla_resin", speedGramsPerHour = 20.0, wattage = 60.0, wearRateHourly = 18.0, isGeneric = false),
        PrinterItem(id = "elegoo_mars4", name = "Elegoo Mars 4 (Resina)", type = "sla_resin", speedGramsPerHour = 20.0, wattage = 50.0, wearRateHourly = 16.0, isGeneric = false),
        // Anycubic
        PrinterItem(id = "anycubic_kobra2", name = "Anycubic Kobra 2", type = "fdm_std", speedGramsPerHour = 22.0, wattage = 130.0, wearRateHourly = 9.0, isGeneric = false),
        PrinterItem(id = "anycubic_kobra3", name = "Anycubic Kobra 3", type = "fdm_std", speedGramsPerHour = 20.0, wattage = 130.0, wearRateHourly = 9.0, isGeneric = false),
        PrinterItem(id = "anycubic_kobra_max", name = "Anycubic Kobra 2 Max", type = "fdm_large", speedGramsPerHour = 18.0, wattage = 300.0, wearRateHourly = 15.0, isGeneric = false),
        PrinterItem(id = "anycubic_photon_mono4", name = "Anycubic Photon Mono 4 (Resina)", type = "sla_resin", speedGramsPerHour = 20.0, wattage = 50.0, wearRateHourly = 16.0, isGeneric = false),
        // Voron
        PrinterItem(id = "voron_24", name = "Voron 2.4 (DIY)", type = "fdm_fast", speedGramsPerHour = 35.0, wattage = 250.0, wearRateHourly = 16.0, isGeneric = false),
        // Genéricas
        PrinterItem(id = "gen_fdm", name = "Impresora FDM Genérica", type = "fdm_generic", speedGramsPerHour = 15.0, wattage = 150.0, wearRateHourly = 8.0, isGeneric = true),
        PrinterItem(id = "gen_resin", name = "Impresora Resina Genérica", type = "sla_generic", speedGramsPerHour = 20.0, wattage = 60.0, wearRateHourly = 16.0, isGeneric = true)
    )

    private fun defaultMaterials(): List<MaterialItem> = listOf(
        MaterialItem(brand = "Genérico", type = "PLA Genérico", color = "Cualquier Color", spoolPrice = 400.0, spoolWeightGrams = 1000.0, isGeneric = true),
        MaterialItem(brand = "Genérico", type = "PETG Genérico", color = "Cualquier Color", spoolPrice = 440.0, spoolWeightGrams = 1000.0, isGeneric = true),
        MaterialItem(brand = "Genérico", type = "ABS Genérico", color = "Cualquier Color", spoolPrice = 450.0, spoolWeightGrams = 1000.0, isGeneric = true),
        MaterialItem(brand = "Genérico", type = "Resina UV Genérica", color = "Gris / Estándar", spoolPrice = 500.0, spoolWeightGrams = 1000.0, isGeneric = true),
        MaterialItem(brand = "Sunlu", type = "PLA+", color = "Negro", spoolPrice = 450.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "eSun", type = "PLA Seda / Silk", color = "Dorado Oro", spoolPrice = 520.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Creality", type = "PLA Madera", color = "Nogal", spoolPrice = 560.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Creality", type = "PETG", color = "Gris", spoolPrice = 460.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "eSun", type = "ABS / ASA", color = "Negro Mate", spoolPrice = 480.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Polymaker", type = "TPU 95A Flexible", color = "Rojo Translúcido", spoolPrice = 680.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Bambu Lab", type = "Nylon PA-CF Carbono", color = "Negro Técnico", spoolPrice = 1200.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Elegoo", type = "Resina UV Estándar", color = "Gris", spoolPrice = 550.0, spoolWeightGrams = 1000.0),
        MaterialItem(brand = "Anycubic", type = "Resina Tough ABS-Like", color = "Negro", spoolPrice = 750.0, spoolWeightGrams = 1000.0)
    )

    private fun sampleQuotes(): List<Quote> = listOf(
        Quote(
            folio = "COT-2026-0001",
            client = Client(name = "Roberto Mendoza", phone = "5551234567", email = "roberto@ejemplo.com"),
            items = listOf(
                QuoteItem(
                    pieceName = "Soporte para Auriculares",
                    quantity = 2,
                    materialName = "PLA+ Sunlu Negro",
                    costPerGram = 0.022,
                    grams = 110.0,
                    printHours = 7.5,
                    extraServicesCost = 3.0,
                    failureMarginPercent = 8.0
                )
            ),
            profitMarginPercent = 50.0,
            advanceDeposit = 20.0,
            status = QuoteStatus.DEPOSIT_PAID,
            notes = "Color negro mate. Entrega en taller el viernes."
        ),
        Quote(
            folio = "COT-2026-0002",
            client = Client(name = "Mariana Salas", phone = "5559876543", email = "mariana@design.com"),
            items = listOf(
                QuoteItem(
                    pieceName = "Prototipo Carcasa Electrónica",
                    quantity = 1,
                    materialName = "PETG Creality Gris",
                    costPerGram = 0.025,
                    grams = 75.0,
                    printHours = 4.0,
                    extraServicesCost = 8.0,
                    failureMarginPercent = 10.0
                )
            ),
            profitMarginPercent = 60.0,
            advanceDeposit = 0.0,
            status = QuoteStatus.PENDING,
            notes = "Requiere tolerancias finas de ensamblado."
        )
    )

    private fun persistQuotes(quotes: List<Quote>) {
        try {
            quotesFile.writeText(json.encodeToString(quotes))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun persistMaterials(materials: List<MaterialItem>) {
        try {
            materialsFile.writeText(json.encodeToString(materials))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun persistPrinters(printers: List<PrinterItem>) {
        try {
            printersFile.writeText(json.encodeToString(printers))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getQuotes(): List<Quote> = _quotesFlow.value

    override fun getQuoteById(id: String): Quote? = _quotesFlow.value.find { it.id == id }

    override fun saveQuote(quote: Quote) {
        val current = _quotesFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == quote.id }
        if (index >= 0) {
            current[index] = quote
        } else {
            current.add(0, quote) // Agregar al inicio (más reciente primero)
        }
        _quotesFlow.value = current
        persistQuotes(current)

        // Sincronización en segundo plano con Turso
        scope.launch {
            try {
                com.example.cotiza3d.domain.sync.TursoSyncManager.pushQuote(quote, _workshopConfigFlow.value)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun deleteQuote(id: String) {
        val current = _quotesFlow.value.toMutableList()
        current.removeAll { it.id == id }
        _quotesFlow.value = current
        persistQuotes(current)

        // Eliminar en Turso en segundo plano
        scope.launch {
            try {
                com.example.cotiza3d.domain.sync.TursoSyncManager.deleteQuote(id, _workshopConfigFlow.value)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun updateQuoteStatus(id: String, status: QuoteStatus) {
        val quote = getQuoteById(id) ?: return
        saveQuote(quote.copy(status = status))
    }

    override suspend fun syncWithTurso(): com.example.cotiza3d.domain.sync.SyncResult {
        val result = com.example.cotiza3d.domain.sync.TursoSyncManager.syncAll(
            localQuotes = _quotesFlow.value,
            localMaterials = _materialsFlow.value,
            localPrinters = _printersFlow.value,
            config = _workshopConfigFlow.value
        )
        if (result.success) {
            _quotesFlow.value = result.syncedQuotes
            persistQuotes(result.syncedQuotes)
            if (result.syncedMaterials.isNotEmpty()) {
                _materialsFlow.value = result.syncedMaterials
                persistMaterials(result.syncedMaterials)
            }
            if (result.syncedPrinters.isNotEmpty()) {
                _printersFlow.value = result.syncedPrinters
                persistPrinters(result.syncedPrinters)
            }
            val updatedConfig = _workshopConfigFlow.value.copy(lastSyncTime = System.currentTimeMillis())
            _workshopConfigFlow.value = updatedConfig
            saveWorkshopConfig(updatedConfig)
        }
        return result
    }

    override fun getPrinters(): List<PrinterItem> = _printersFlow.value

    override fun getMaterials(): List<MaterialItem> = _materialsFlow.value

    override fun saveMaterial(material: MaterialItem) {
        val current = _materialsFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == material.id }
        if (index >= 0) {
            current[index] = material
        } else {
            current.add(material)
        }
        _materialsFlow.value = current
        persistMaterials(current)
    }

    override fun deleteMaterial(id: String) {
        val current = _materialsFlow.value.toMutableList()
        current.removeAll { it.id == id }
        _materialsFlow.value = current
        persistMaterials(current)
    }

    override fun getWorkshopConfig(): WorkshopConfig = _workshopConfigFlow.value

    override fun saveWorkshopConfig(config: WorkshopConfig) {
        _workshopConfigFlow.value = config
        try {
            configFile.writeText(json.encodeToString(config))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getNextFolio(): String {
        val count = _quotesFlow.value.size + 1
        return String.format("COT-2026-%04d", count)
    }
}
