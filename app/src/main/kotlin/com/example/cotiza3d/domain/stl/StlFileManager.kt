package com.example.cotiza3d.domain.stl

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class StlProcessingResult(
    val fileName: String,
    val pieceName: String,
    val renderedPhotoUri: String,
    val dimensionsLabel: String,
    val volumeCm3: Double,
    val estimatedGrams: Double,
    val estimatedHours: Double,
    val triangleCount: Int
)

object StlFileManager {

    suspend fun processStlUri(
        context: Context,
        uri: Uri,
        materialDensity: Double = 1.24
    ): StlProcessingResult = withContext(Dispatchers.IO) {
        // 1. Obtener nombre del archivo original
        var originalName = "Modelo 3D"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    originalName = cursor.getString(nameIndex) ?: originalName
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val cleanPieceName = originalName
            .substringBeforeLast(".")
            .replace("_", " ")
            .replace("-", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

        // 2. Parsear STL
        val model = context.contentResolver.openInputStream(uri)?.use { stream ->
            StlParser.parse(stream)
        } ?: throw IllegalStateException("No se pudo abrir el archivo STL")

        // 3. Renderizar imagen 3D sombreada del modelo
        val bitmap = StlRenderer.renderToBitmap(
            model = model,
            width = 600,
            height = 600
        )

        // 4. Guardar imagen en almacenamiento interno seguro de la app
        val photosDir = File(context.filesDir, "piece_photos").apply { if (!exists()) mkdirs() }
        val destFile = File(photosDir, "stl_preview_${UUID.randomUUID()}.png")
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val permanentUri = Uri.fromFile(destFile).toString()

        val estimatedWeight = model.estimateGrams(materialDensity = materialDensity)
        val estimatedHours = model.estimatePrintHours(speedGramsPerHour = 16.0)

        StlProcessingResult(
            fileName = originalName,
            pieceName = cleanPieceName,
            renderedPhotoUri = permanentUri,
            dimensionsLabel = model.dimensionsLabel,
            volumeCm3 = model.volumeCm3,
            estimatedGrams = estimatedWeight,
            estimatedHours = estimatedHours,
            triangleCount = model.triangleCount
        )
    }
}
