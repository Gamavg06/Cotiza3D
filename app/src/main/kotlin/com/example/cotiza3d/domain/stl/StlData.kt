package com.example.cotiza3d.domain.stl

data class Vertex3D(val x: Float, val y: Float, val z: Float)

data class Triangle3D(
    val v1: Vertex3D,
    val v2: Vertex3D,
    val v3: Vertex3D,
    val normal: Vertex3D
)

data class StlModel(
    val triangles: List<Triangle3D>,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float,
    val triangleCount: Int,
    val volumeCm3: Double
) {
    val widthMm: Float get() = (maxX - minX).coerceAtLeast(0.1f)
    val depthMm: Float get() = (maxY - minY).coerceAtLeast(0.1f)
    val heightMm: Float get() = (maxZ - minZ).coerceAtLeast(0.1f)

    /**
     * Estima los gramos según densidad del material (PLA ~1.24 g/cm3)
     * e infill aproximado con perímetro de pared (ej. 20% infill efectivo ~ 25% densidad total)
     */
    fun estimateGrams(materialDensity: Double = 1.24, effectiveInfillRatio: Double = 0.25): Double {
        return (volumeCm3 * materialDensity * effectiveInfillRatio).coerceAtLeast(1.0)
    }

    /**
     * Estima las horas de impresión según los gramos, velocidad de extrusión (g/h)
     * y altura Z con tiempo de retracción / capa.
     */
    fun estimatePrintHours(speedGramsPerHour: Double = 16.0): Double {
        val grams = estimateGrams()
        val baseHours = grams / speedGramsPerHour
        val zLayerHours = (heightMm / 0.20) * (0.8 / 3600.0)
        return (baseHours + zLayerHours).coerceAtLeast(0.1)
    }

    val dimensionsLabel: String
        get() = "${String.format("%.1f", widthMm)} × ${String.format("%.1f", depthMm)} × ${String.format("%.1f", heightMm)} mm"
}
