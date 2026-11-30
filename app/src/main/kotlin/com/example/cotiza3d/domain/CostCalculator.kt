package com.example.cotiza3d.domain

import com.example.cotiza3d.data.model.ItemCostBreakdown
import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.QuoteCostBreakdown
import com.example.cotiza3d.data.model.QuoteItem
import com.example.cotiza3d.data.model.WorkshopConfig

object CostCalculator {

    fun roundCents(amount: Double): Double = Math.round(amount * 100.0) / 100.0

    fun calculateItemCost(
        item: QuoteItem,
        config: WorkshopConfig,
        profitMarginPercent: Double
    ): ItemCostBreakdown {
        val qty = item.quantity.coerceAtLeast(1)

        // 1. Costo de filamento considerando desperdicio/soportes/fallo
        val effectiveGrams = item.grams * (1.0 + (item.failureMarginPercent / 100.0))
        val unitMaterialCost = effectiveGrams * item.costPerGram
        val totalMaterialCost = unitMaterialCost * qty

        // 2. Costo horario de máquina: consumo eléctrico (kW * $/kWh) + depreciación/desgaste
        val electricityPerHour = (config.printerWattage / 1000.0) * config.electricityKwhPrice
        val machineCostPerHour = electricityPerHour + config.machineDepreciationPerHour
        val unitMachineCost = item.printHours * machineCostPerHour
        val totalMachineCost = unitMachineCost * qty

        // 3. Mano de obra y acabado manual (minutos)
        val laborHours = item.finishingMinutes / 60.0
        val totalLaborCost = laborHours * config.hourlyLaborRate * (if (item.finishingPerUnit) qty else 1)

        // 4. Servicios extra
        val totalExtraCost = item.extraServicesCost

        // Base de manufactura total
        val totalMfgBase = totalMaterialCost + totalMachineCost + totalLaborCost + totalExtraCost
        val baseCostPerUnit = if (qty > 0) totalMfgBase / qty else totalMfgBase

        // Margen de ganancia aplicado a la manufactura
        val marginMultiplier = 1.0 + (profitMarginPercent / 100.0)
        val mfgWithMargin = totalMfgBase * marginMultiplier

        // 5. Opciones de diseño 3D
        val baseDesign = if (item.designOrigin == "workshop") {
            (item.designHours * item.designRate) + item.designFixedFee
        } else {
            0.0
        }
        val totalDesignCost = if (config.applyMarginToDesign) {
            baseDesign * marginMultiplier
        } else {
            baseDesign
        }

        // Subtotal de la pieza con redondeo exacto en centavos
        val totalSalePrice = roundCents(mfgWithMargin + totalDesignCost)
        val salePricePerUnit = roundCents(totalSalePrice / qty)

        return ItemCostBreakdown(
            materialCost = roundCents(totalMaterialCost),
            machineCost = roundCents(totalMachineCost),
            laborCost = roundCents(totalLaborCost),
            extraCost = roundCents(totalExtraCost),
            designCost = roundCents(totalDesignCost),
            baseCostPerUnit = roundCents(baseCostPerUnit),
            salePricePerUnit = salePricePerUnit,
            totalSalePrice = totalSalePrice
        )
    }

    fun calculateQuoteCost(
        quote: Quote,
        config: WorkshopConfig
    ): QuoteCostBreakdown {
        val isHistorical = quote.id == "54b06c2b-b9a8-45e9-ab02-e18ac8479b8b" ||
                           quote.id == "254126ae-fb5f-4f08-8bcf-784e2a059b44" ||
                           quote.id == "quote-1796057901024" ||
                           quote.isLegacy

        var totalMaterial = 0.0
        var totalMachine = 0.0
        var totalLabor = 0.0
        var totalExtra = 0.0
        var totalDesign = 0.0
        var totalBase = 0.0
        var piecesSubtotal = 0.0

        for (item in quote.items) {
            val breakdown = calculateItemCost(item, config, quote.profitMarginPercent)
            totalMaterial = roundCents(totalMaterial + breakdown.materialCost)
            totalMachine = roundCents(totalMachine + breakdown.machineCost)
            totalLabor = roundCents(totalLabor + breakdown.laborCost)
            totalExtra = roundCents(totalExtra + breakdown.extraCost)
            totalDesign = roundCents(totalDesign + breakdown.designCost)
            totalBase = roundCents(totalBase + (breakdown.baseCostPerUnit * item.quantity))
            piecesSubtotal = roundCents(piecesSubtotal + breakdown.totalSalePrice)
        }

        val orderPrepFee: Double
        val minAdjustment: Double
        val finalSalePrice: Double

        if (isHistorical || quote.items.isEmpty()) {
            orderPrepFee = 0.0
            minAdjustment = 0.0
            finalSalePrice = piecesSubtotal
        } else {
            orderPrepFee = roundCents(config.orderPreparationFee)
            val preliminary = roundCents(piecesSubtotal + orderPrepFee)
            minAdjustment = if (preliminary < config.minimumQuoteFee) {
                roundCents(config.minimumQuoteFee - preliminary)
            } else {
                0.0
            }
            finalSalePrice = roundCents(preliminary + minAdjustment)
        }

        val deposit = roundCents(quote.advanceDeposit)
        val balance = roundCents((finalSalePrice - deposit).coerceAtLeast(0.0))

        return QuoteCostBreakdown(
            totalMaterialCost = totalMaterial,
            totalMachineCost = totalMachine,
            totalLaborCost = totalLabor,
            totalExtraCost = totalExtra,
            totalDesignCost = totalDesign,
            piecesSubtotal = piecesSubtotal,
            orderPrepFee = orderPrepFee,
            minAdjustment = minAdjustment,
            totalBaseCost = totalBase,
            totalSalePrice = finalSalePrice,
            advanceDeposit = deposit,
            remainingBalance = balance
        )
    }
}
