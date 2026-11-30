package com.example.cotiza3d.domain.stl

import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

object StlParser {

    private const val MAX_RENDER_TRIANGLES = 40_000

    fun parse(inputStream: InputStream): StlModel {
        val bytes = inputStream.readBytes()
        if (bytes.size < 84) {
            throw IllegalArgumentException("Archivo STL demasiado pequeño o corrupto (${bytes.size} bytes)")
        }

        // Determinar si es binario o ASCII
        // En formato binario STL:
        // Bytes 0..79: Header de 80 bytes
        // Bytes 80..83: UINT32 número de triángulos
        // Cada triángulo: 50 bytes (3 floats normal + 3x3 floats vértices + 2 bytes atributo)
        val triCountU32 = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
        val expectedBinarySize = 84L + triCountU32 * 50L

        // Heurística segura:
        // 1. Si el tamaño coincide exactamente con el formato binario (o dentro de 256 bytes de padding/metadata)
        val matchesBinaryLength = triCountU32 > 0 && abs(bytes.size.toLong() - expectedBinarySize) <= 256L

        // 2. Si contiene bytes nulos en los primeros 512 bytes de datos
        val sampleLimit = minOf(bytes.size, 512)
        var hasNullByte = false
        for (i in 80 until sampleLimit) {
            if (bytes[i] == 0.toByte()) {
                hasNullByte = true
                break
            }
        }

        val textSample = String(bytes, 0, minOf(bytes.size, 1024), Charsets.US_ASCII).lowercase()
        val hasAsciiTokens = textSample.contains("facet normal") || textSample.contains("outer loop") || textSample.contains("endfacet")

        val isBinary = when {
            matchesBinaryLength -> true
            hasNullByte && !hasAsciiTokens -> true
            hasAsciiTokens -> false
            else -> hasNullByte
        }

        return if (isBinary) {
            try {
                val binaryResult = parseBinary(bytes, triCountU32)
                if (binaryResult.triangleCount > 0) binaryResult else parseAscii(bytes)
            } catch (e: Exception) {
                parseAscii(bytes)
            }
        } else {
            try {
                val asciiResult = parseAscii(bytes)
                if (asciiResult.triangleCount > 0) asciiResult else parseBinary(bytes, triCountU32)
            } catch (e: Exception) {
                parseBinary(bytes, triCountU32)
            }
        }
    }

    private fun parseBinary(bytes: ByteArray, declaredCount: Long): StlModel {
        val maxPossibleCount = ((bytes.size - 84) / 50).coerceAtLeast(0)
        val triangleCount = if (declaredCount in 1..maxPossibleCount.toLong()) {
            declaredCount.toInt()
        } else {
            maxPossibleCount
        }

        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE

        var totalVolumeMm3 = 0.0

        val step = if (triangleCount > MAX_RENDER_TRIANGLES) {
            (triangleCount / MAX_RENDER_TRIANGLES).coerceAtLeast(1)
        } else 1

        val renderedTriangles = ArrayList<Triangle3D>(minOf(triangleCount, MAX_RENDER_TRIANGLES))
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until triangleCount) {
            val offset = 84 + i * 50
            if (offset + 50 > bytes.size) break

            buffer.position(offset)
            val nx = buffer.float
            val ny = buffer.float
            val nz = buffer.float

            val x1 = buffer.float
            val y1 = buffer.float
            val z1 = buffer.float

            val x2 = buffer.float
            val y2 = buffer.float
            val z2 = buffer.float

            val x3 = buffer.float
            val y3 = buffer.float
            val z3 = buffer.float

            // Ignorar vértices corruptos con NaN o infinitos
            if (!x1.isFinite() || !y1.isFinite() || !z1.isFinite() ||
                !x2.isFinite() || !y2.isFinite() || !z2.isFinite() ||
                !x3.isFinite() || !y3.isFinite() || !z3.isFinite()
            ) {
                continue
            }

            // Bounding box
            if (x1 < minX) minX = x1; if (x1 > maxX) maxX = x1
            if (x2 < minX) minX = x2; if (x2 > maxX) maxX = x2
            if (x3 < minX) minX = x3; if (x3 > maxX) maxX = x3

            if (y1 < minY) minY = y1; if (y1 > maxY) maxY = y1
            if (y2 < minY) minY = y2; if (y2 > maxY) maxY = y2
            if (y3 < minY) minY = y3; if (y3 > maxY) maxY = y3

            if (z1 < minZ) minZ = z1; if (z1 > maxZ) maxZ = z1
            if (z2 < minZ) minZ = z2; if (z2 > maxZ) maxZ = z2
            if (z3 < minZ) minZ = z3; if (z3 > maxZ) maxZ = z3

            // Cálculo de volumen acumulado (tetraedro con origen)
            val signedVolume = (-x3 * y2 * z1 + x2 * y3 * z1 + x3 * y1 * z2 - x1 * y3 * z2 - x2 * y1 * z3 + x1 * y2 * z3) / 6.0
            if (signedVolume.isFinite()) {
                totalVolumeMm3 += signedVolume
            }

            if (i % step == 0 && renderedTriangles.size < MAX_RENDER_TRIANGLES) {
                renderedTriangles.add(
                    Triangle3D(
                        v1 = Vertex3D(x1, y1, z1),
                        v2 = Vertex3D(x2, y2, z2),
                        v3 = Vertex3D(x3, y3, z3),
                        normal = Vertex3D(
                            if (nx.isFinite()) nx else 0f,
                            if (ny.isFinite()) ny else 0f,
                            if (nz.isFinite()) nz else 1f
                        )
                    )
                )
            }
        }

        val volumeCm3 = (abs(totalVolumeMm3) / 1000.0).coerceAtLeast(0.01)

        return StlModel(
            triangles = renderedTriangles,
            minX = if (minX == Float.MAX_VALUE) 0f else minX,
            maxX = if (maxX == -Float.MAX_VALUE) 10f else maxX,
            minY = if (minY == Float.MAX_VALUE) 0f else minY,
            maxY = if (maxY == -Float.MAX_VALUE) 10f else maxY,
            minZ = if (minZ == Float.MAX_VALUE) 0f else minZ,
            maxZ = if (maxZ == -Float.MAX_VALUE) 10f else maxZ,
            triangleCount = triangleCount,
            volumeCm3 = volumeCm3
        )
    }

    private fun parseAscii(bytes: ByteArray): StlModel {
        val reader = BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.US_ASCII))
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE

        val renderedTriangles = ArrayList<Triangle3D>()
        var totalVolumeMm3 = 0.0
        var triangleCount = 0

        var currentNormal = Vertex3D(0f, 0f, 1f)
        val currentVertices = ArrayList<Vertex3D>(3)

        var line: String?
        while (reader.readLine().also { line = it } != null) {
            val trimmed = line!!.trim()
            if (trimmed.startsWith("facet normal", ignoreCase = true)) {
                val parts = trimmed.split("\\s+".toRegex())
                if (parts.size >= 4) {
                    currentNormal = Vertex3D(
                        parts[2].toFloatOrNull() ?: 0f,
                        parts[3].toFloatOrNull() ?: 0f,
                        parts[4].toFloatOrNull() ?: 1f
                    )
                }
                currentVertices.clear()
            } else if (trimmed.startsWith("vertex", ignoreCase = true)) {
                val parts = trimmed.split("\\s+".toRegex())
                if (parts.size >= 4) {
                    val x = parts[1].toFloatOrNull() ?: 0f
                    val y = parts[2].toFloatOrNull() ?: 0f
                    val z = parts[3].toFloatOrNull() ?: 0f

                    if (x.isFinite() && y.isFinite() && z.isFinite()) {
                        if (x < minX) minX = x; if (x > maxX) maxX = x
                        if (y < minY) minY = y; if (y > maxY) maxY = y
                        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z

                        currentVertices.add(Vertex3D(x, y, z))
                    }
                }
            } else if (trimmed.startsWith("endfacet", ignoreCase = true)) {
                if (currentVertices.size == 3) {
                    triangleCount++
                    val v1 = currentVertices[0]
                    val v2 = currentVertices[1]
                    val v3 = currentVertices[2]

                    val signedVolume = (-v3.x * v2.y * v1.z + v2.x * v3.y * v1.z + v3.x * v1.y * v2.z - v1.x * v3.y * v2.z - v2.x * v1.y * v3.z + v1.x * v2.y * v3.z) / 6.0
                    if (signedVolume.isFinite()) {
                        totalVolumeMm3 += signedVolume
                    }

                    if (renderedTriangles.size < MAX_RENDER_TRIANGLES) {
                        renderedTriangles.add(
                            Triangle3D(v1 = v1, v2 = v2, v3 = v3, normal = currentNormal)
                        )
                    }
                }
            }
        }

        val volumeCm3 = (abs(totalVolumeMm3) / 1000.0).coerceAtLeast(0.01)

        return StlModel(
            triangles = renderedTriangles,
            minX = if (minX == Float.MAX_VALUE) 0f else minX,
            maxX = if (maxX == -Float.MAX_VALUE) 10f else maxX,
            minY = if (minY == Float.MAX_VALUE) 0f else minY,
            maxY = if (maxY == -Float.MAX_VALUE) 10f else maxY,
            minZ = if (minZ == Float.MAX_VALUE) 0f else minZ,
            maxZ = if (maxZ == -Float.MAX_VALUE) 10f else maxZ,
            triangleCount = triangleCount,
            volumeCm3 = volumeCm3
        )
    }
}
