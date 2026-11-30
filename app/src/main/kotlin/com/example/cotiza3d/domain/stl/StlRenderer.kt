package com.example.cotiza3d.domain.stl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object StlRenderer {

    fun renderToBitmap(
        model: StlModel,
        width: Int = 512,
        height: Int = 512,
        primaryColor: Int = Color.rgb(0, 140, 200), // Cyan técnico de impresión 3D
        backgroundColor: Int = Color.rgb(245, 248, 252) // Fondo gris claro de estudio CAD
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)

        val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }

        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            color = Color.argb(40, 0, 0, 0)
        }

        if (model.triangles.isEmpty()) {
            return bitmap
        }

        // Centro y escala del modelo
        val centerX = (model.minX + model.maxX) / 2f
        val centerY = (model.minY + model.maxY) / 2f
        val centerZ = (model.minZ + model.maxZ) / 2f

        val spanX = model.widthMm
        val spanY = model.depthMm
        val spanZ = model.heightMm
        val maxSpan = maxOf(spanX, spanY, spanZ, 1f)

        // Ángulos de cámara isométrica profesional (35° y 25°)
        val yawRad = Math.toRadians(35.0).toFloat()
        val pitchRad = Math.toRadians(25.0).toFloat()

        val cosYaw = cos(yawRad)
        val sinYaw = sin(yawRad)
        val cosPitch = cos(pitchRad)
        val sinPitch = sin(pitchRad)

        // Factor de escala para que ocupe el 70% del bitmap
        val scale = (minOf(width, height) * 0.68f) / maxSpan
        val screenCenterX = width / 2f
        val screenCenterY = height / 2f + (maxSpan * scale * 0.05f)

        // Función para rotar y proyectar un punto 3D
        fun project(x: Float, y: Float, z: Float): FloatArray {
            val dx = x - centerX
            val dy = y - centerY
            val dz = z - centerZ

            // Rotación Yaw (alrededor de Z)
            val rx = dx * cosYaw - dy * sinYaw
            val ry = dx * sinYaw + dy * cosYaw
            val rz = dz

            // Rotación Pitch (alrededor de X)
            val px = rx
            val py = ry * sinPitch - rz * cosPitch
            val pz = ry * cosPitch + rz * sinPitch

            val screenX = screenCenterX + px * scale
            val screenY = screenCenterY + py * scale

            return floatArrayOf(screenX, screenY, pz)
        }

        // --- 1. DIBUJAR CUADRÍCULA DE CAMA DE IMPRESIÓN (BUILD PLATE) ---
        val bedPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.rgb(215, 225, 235)
        }

        val bedZ = model.minZ
        val bedMargin = maxSpan * 0.4f
        val bedMinX = centerX - maxSpan * 0.7f
        val bedMaxX = centerX + maxSpan * 0.7f
        val bedMinY = centerY - maxSpan * 0.7f
        val bedMaxY = centerY + maxSpan * 0.7f

        val gridSteps = 6
        for (i in 0..gridSteps) {
            val t = i.toFloat() / gridSteps
            val gx = bedMinX + t * (bedMaxX - bedMinX)
            val p1 = project(gx, bedMinY, bedZ)
            val p2 = project(gx, bedMaxY, bedZ)
            canvas.drawLine(p1[0], p1[1], p2[0], p2[1], bedPaint)

            val gy = bedMinY + t * (bedMaxY - bedMinY)
            val p3 = project(bedMinX, gy, bedZ)
            val p4 = project(bedMaxX, gy, bedZ)
            canvas.drawLine(p3[0], p3[1], p4[0], p4[1], bedPaint)
        }

        // --- 2. ORDENAR TRIÁNGULOS POR PROFUNDIDAD (PAINTER'S ALGORITHM) ---
        // Vector de luz direccional normalizado
        val lx = 0.5f
        val ly = -0.7f
        val lz = 0.7f
        val lLen = sqrt(lx * lx + ly * ly + lz * lz)
        val nlx = lx / lLen
        val nly = ly / lLen
        val nlz = lz / lLen

        class ProjectedTriangle(
            val p1: FloatArray,
            val p2: FloatArray,
            val p3: FloatArray,
            val avgDepth: Float,
            val color: Int
        )

        val projectedList = ArrayList<ProjectedTriangle>(model.triangles.size)
        val path = Path()

        val r = Color.red(primaryColor)
        val g = Color.green(primaryColor)
        val b = Color.blue(primaryColor)

        for (tri in model.triangles) {
            val p1 = project(tri.v1.x, tri.v1.y, tri.v1.z)
            val p2 = project(tri.v2.x, tri.v2.y, tri.v2.z)
            val p3 = project(tri.v3.x, tri.v3.y, tri.v3.z)

            val avgDepth = (p1[2] + p2[2] + p3[2]) / 3f

            // Normal calculada o del archivo
            var nx = tri.normal.x
            var ny = tri.normal.y
            var nz = tri.normal.z
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen > 0.0001f) {
                nx /= nLen
                ny /= nLen
                nz /= nLen
            } else {
                // Calcular con producto cruz
                val ax = tri.v2.x - tri.v1.x
                val ay = tri.v2.y - tri.v1.y
                val az = tri.v2.z - tri.v1.z
                val bx = tri.v3.x - tri.v1.x
                val by = tri.v3.y - tri.v1.y
                val bz = tri.v3.z - tri.v1.z
                nx = ay * bz - az * by
                ny = az * bx - ax * bz
                nz = ax * by - ay * bx
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 0f) { nx /= len; ny /= len; nz /= len }
            }

            // Iluminación Lambertiana: Luz ambiente (0.35) + Direccional (0.65)
            val dot = (nx * nlx + ny * nly + nz * nlz).coerceIn(0f, 1f)
            val intensity = 0.35f + 0.65f * dot

            val shadedR = (r * intensity).toInt().coerceIn(0, 255)
            val shadedG = (g * intensity).toInt().coerceIn(0, 255)
            val shadedB = (b * intensity).toInt().coerceIn(0, 255)
            val faceColor = Color.rgb(shadedR, shadedG, shadedB)

            projectedList.add(ProjectedTriangle(p1, p2, p3, avgDepth, faceColor))
        }

        // Ordenar de más lejano a más cercano (menor depth = más lejano en Z)
        projectedList.sortBy { it.avgDepth }

        // --- 3. DIBUJAR LOS TRIÁNGULOS ---
        for (pt in projectedList) {
            path.reset()
            path.moveTo(pt.p1[0], pt.p1[1])
            path.lineTo(pt.p2[0], pt.p2[1])
            path.lineTo(pt.p3[0], pt.p3[1])
            path.close()

            paint.color = pt.color
            canvas.drawPath(path, paint)
            canvas.drawPath(path, strokePaint)
        }

        // --- 4. BADGE CON DIMENSIONES EN LA ESQUINA INFERIOR ---
        val badgePaint = Paint().apply {
            isAntiAlias = true
            color = Color.argb(190, 20, 30, 45)
            style = Paint.Style.FILL
        }
        val textPaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            textSize = 18f
            isFakeBoldText = true
        }

        val dimText = model.dimensionsLabel
        val textWidth = textPaint.measureText(dimText)
        val badgeRect = android.graphics.RectF(16f, height - 48f, 32f + textWidth, height - 14f)
        canvas.drawRoundRect(badgeRect, 10f, 10f, badgePaint)
        canvas.drawText(dimText, 24f, height - 26f, textPaint)

        return bitmap
    }
}
