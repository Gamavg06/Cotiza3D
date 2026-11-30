package com.example.cotiza3d.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class QuoteStatus(val displayName: String) {
    PENDING("Pendiente"),
    DEPOSIT_PAID("Anticipo Pagado"),
    PRINTING("En Impresión"),
    READY("Listo para Entrega"),
    COMPLETED("Completada"),
    CANCELLED("Cancelada")
}

@Serializable
data class Client(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = ""
)

@Serializable
data class PrinterItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: String, // fdm_generic, sla_generic, fdm_std, fdm_fast, fdm_large, sla_resin
    val speedGramsPerHour: Double = 15.0,
    val wattage: Double = 150.0,
    val wearRateHourly: Double = 8.0,
    val isGeneric: Boolean = false
)

@Serializable
data class MaterialItem(
    val id: String = UUID.randomUUID().toString(),
    val brand: String,
    val type: String, // PLA, PETG, ABS, TPU, Resina
    val color: String,
    val spoolPrice: Double,
    val spoolWeightGrams: Double = 1000.0,
    val isGeneric: Boolean = false
) {
    val costPerGram: Double
        get() = if (spoolWeightGrams > 0) spoolPrice / spoolWeightGrams else 0.0

    val displayName: String
        get() = (if (isGeneric) "⭐ " else "") + "$brand $type ($color) - $${String.format("%.2f", spoolPrice)}/kg"
}

@Serializable
data class QuoteItem(
    val id: String = UUID.randomUUID().toString(),
    val pieceName: String = "Pieza 3D",
    val quantity: Int = 1,
    val materialId: String = "",
    val materialName: String = "PLA Estándar",
    val costPerGram: Double = 0.45, // $450 MXN / kg = 0.45 / g
    val grams: Double = 50.0,
    val printHours: Double = 3.0,
    val printMinutes: Int = 0,
    val extraServicesCost: Double = 0.0, // Diseño, post-procesado, etc.
    val finishingMinutes: Int = 0, // Mano de obra acabado y post-procesado (minutos)
    val finishingPerUnit: Boolean = false, // Multiplicar por cantidad
    val designOrigin: String = "client", // "client" vs "workshop"
    val designHours: Double = 0.0,
    val designRate: Double = 150.0,
    val designFixedFee: Double = 0.0,
    val designRevisions: String = "",
    val failureMarginPercent: Double = 8.0, // 8% por soportes/purga/fallos
    val photoUris: List<String> = emptyList(), // URIs locales de imágenes
    val printerType: String = "fdm_std",
    val printerName: String = "FDM Estándar",
    val dimensions: String = "",
    val volumeCm3: Double = 0.0
)

@Serializable
data class WorkshopConfig(
    val businessName: String = "Taller 3D Maker Studio",
    val phone: String = "+52 276 100 9112",
    val rawPhone: String = "2761009112",
    val email: String = "brandonvelazquezgalicia05@gmail.com",
    val address: String = "Ciudad de México",
    val currencySymbol: String = "$ MXN",
    val electricityKwhPrice: Double = 3.50, // Costo por kWh (MXN)
    val printerWattage: Double = 150.0, // Consumo medio impresora (W)
    val machineDepreciationPerHour: Double = 10.0, // Costo de reposición por hora (MXN)
    val hourlyLaborRate: Double = 100.0, // Mano de obra por hora (MXN)
    val orderPreparationFee: Double = 30.0, // Cargo fijo por pedido (MXN)
    val minimumQuoteFee: Double = 150.0, // Cargo mínimo por cotización (MXN)
    val defaultDesignHourlyRate: Double = 150.0, // Tarifa diseño por hora (MXN)
    val applyMarginToDesign: Boolean = false, // Aplicar margen al diseño
    val defaultProfitMarginPercent: Double = 50.0, // 50% margen de ganancia
    val defaultFailureMarginPercent: Double = 8.0, // 8% por defecto
    val paymentInstructions: String = "Transferencia bancaria / SPEI. Anticipo del 50% requerido.",
    val warrantyTerms: String = "Cotización válida por 15 días. Trabajos personalizados con 50% de anticipo.",
    val tursoDatabaseUrl: String = "https://cotiza3d-db-gamavg06.aws-us-east-1.turso.io",
    val tursoAuthToken: String = "eyJhbGciOiJFZERTQSIsInR5cCI6IkpXVCJ9.eyJhIjoicnciLCJpYXQiOjE3OTU4MjIyNTQsImlkIjoiMDFhMjFmNTgtOGYwMS03YzQwLTk4M2EtZTM1ZDYyOWQwYmY5Iiwia2lkIjoiZW1SX2J0VEFja0lULWpMbDBnZEpUMHBjcmRXWG5nR24xeUZyMmRsMklqSSIsInJpZCI6ImYzYzQ1ZTQzLTcxYTktNDc5Ni04YWU3LTU0NTg4ZGVmNDM1OCJ9.QTZRuTJKBTQQW_r26wYIo-2P1vdihjho8JAsTv55n3zjjgL12JRHo--SX8g-6V-Dq-dDzRUHNi7SfrgHVMdhDg",
    val lastSyncTime: Long = 0L
) {
    val porcentajeDesperdicioDefecto: Double get() = defaultFailureMarginPercent
}

@Serializable
data class Quote(
    val id: String = UUID.randomUUID().toString(),
    val folio: String = "COT-2026-0001",
    val projectName: String = "",
    val client: Client = Client(),
    val items: List<QuoteItem> = emptyList(),
    val profitMarginPercent: Double = 50.0,
    val advanceDeposit: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val status: QuoteStatus = QuoteStatus.PENDING,
    val notes: String = "",
    val isLegacy: Boolean = false,
    val orderPrepFee: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ItemCostBreakdown(
    val materialCost: Double,
    val machineCost: Double,
    val laborCost: Double = 0.0,
    val extraCost: Double,
    val designCost: Double = 0.0,
    val baseCostPerUnit: Double,
    val salePricePerUnit: Double,
    val totalSalePrice: Double
)

data class QuoteCostBreakdown(
    val totalMaterialCost: Double,
    val totalMachineCost: Double,
    val totalLaborCost: Double = 0.0,
    val totalExtraCost: Double,
    val totalDesignCost: Double = 0.0,
    val piecesSubtotal: Double = 0.0,
    val orderPrepFee: Double = 0.0,
    val minAdjustment: Double = 0.0,
    val totalBaseCost: Double,
    val totalSalePrice: Double,
    val advanceDeposit: Double,
    val remainingBalance: Double
)
