package com.example.cotiza3d

import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.QuoteItem
import com.example.cotiza3d.data.model.WorkshopConfig
import com.example.cotiza3d.domain.CostCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CostCalculatorTest {

    @Test
    fun testItemCostCalculation() {
        val config = WorkshopConfig(
            electricityKwhPrice = 0.20,
            printerWattage = 200.0, // 0.2 kW * 0.20 = $0.04 / h
            machineDepreciationPerHour = 0.50 // $0.54 / h total maquina
        )

        val item = QuoteItem(
            quantity = 2,
            costPerGram = 0.02, // $20/kg
            grams = 100.0,
            failureMarginPercent = 10.0, // 110g efectivos -> $2.20 material por unidad
            printHours = 5.0, // 5 * 0.54 = $2.70 maquina por unidad
            extraServicesCost = 5.0 // $5.00 extra por unidad
        )
        // Base per unit: 2.20 + 2.70 + 5.00 = $9.90
        // Con 50% margen: 9.90 * 1.5 = $14.85 venta por unidad
        // Total (2 unidades): 14.85 * 2 = $29.70

        val breakdown = CostCalculator.calculateItemCost(item, config, profitMarginPercent = 50.0)

        assertEquals(2.20 * 2, breakdown.materialCost, 0.01)
        assertEquals(2.70 * 2, breakdown.machineCost, 0.01)
        assertEquals(9.90, breakdown.baseCostPerUnit, 0.01)
        assertEquals(14.85, breakdown.salePricePerUnit, 0.01)
        assertEquals(29.70, breakdown.totalSalePrice, 0.01)
    }

    @Test
    fun testQuoteTotalsAndBalance() {
        val config = WorkshopConfig()
        val quote = Quote(
            items = listOf(
                QuoteItem(quantity = 1, grams = 50.0, printHours = 2.0),
                QuoteItem(quantity = 2, grams = 30.0, printHours = 1.5)
            ),
            profitMarginPercent = 40.0,
            advanceDeposit = 15.0
        )

        val quoteBreakdown = CostCalculator.calculateQuoteCost(quote, config)

        assertTrue(quoteBreakdown.totalSalePrice > 0)
        assertEquals(15.0, quoteBreakdown.advanceDeposit, 0.01)
        assertEquals(quoteBreakdown.totalSalePrice - 15.0, quoteBreakdown.remainingBalance, 0.01)
    }
}
