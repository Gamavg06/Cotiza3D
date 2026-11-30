package com.example.cotiza3d.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.WorkshopConfig
import com.example.cotiza3d.domain.CostCalculator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReceiptGenerator {

    fun formatHoursAndMinutes(totalHours: Double): String {
        val h = totalHours.toInt()
        val m = Math.round((totalHours - h) * 60).toInt()
        if (h == 0) return "$m min"
        val hStr = if (h == 1) "1 hora" else "$h horas"
        return if (m > 0) "$hStr $m min" else hStr
    }

    fun formatUnits(count: Int): String = if (count == 1) "1 unidad" else "$count unidades"
    fun formatModels(count: Int): String = if (count == 1) "1 modelo" else "$count modelos"
    fun formatPieces(count: Int): String = if (count == 1) "1 pieza" else "$count piezas"

    fun generatePdf(
        context: Context,
        quote: Quote,
        config: WorkshopConfig
    ): File {
        val breakdown = CostCalculator.calculateQuoteCost(quote, config)
        val pdfDocument = PdfDocument()

        // Página estándar A4 en puntos (595 x 842 puntos a 72 dpi)
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint().apply { isAntiAlias = true }
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val dateString = dateFormat.format(Date(quote.createdAt))

        var currentY = 40f

        // --- 1. ENCABEZADO CORPORATIVO ---
        // Barra decorativa superior
        paint.color = Color.rgb(0, 80, 110) // Slate Blue Corporativo
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 12f, paint)

        // Nombre del Taller
        paint.color = Color.rgb(20, 30, 40)
        paint.textSize = 20f
        paint.isFakeBoldText = true
        canvas.drawText(config.businessName, 40f, currentY + 20f, paint)

        // Folio en el lado derecho
        paint.textSize = 14f
        paint.color = Color.rgb(0, 80, 110)
        val folioText = "FOLIO: ${quote.folio}"
        val folioWidth = paint.measureText(folioText)
        canvas.drawText(folioText, pageWidth - 40f - folioWidth, currentY + 16f, paint)

        // Fecha de emisión
        paint.isFakeBoldText = false
        paint.textSize = 9f
        paint.color = Color.rgb(110, 120, 130)
        val dateText = "Fecha: $dateString"
        val dateWidth = paint.measureText(dateText)
        canvas.drawText(dateText, pageWidth - 40f - dateWidth, currentY + 30f, paint)

        // Datos de contacto del taller
        currentY += 40f
        paint.color = Color.rgb(90, 100, 110)
        paint.textSize = 9.5f
        canvas.drawText("Tel: ${config.phone}  |  Email: ${config.email}  |  ${config.address}", 40f, currentY, paint)

        // Línea divisoria
        currentY += 12f
        paint.color = Color.rgb(220, 225, 230)
        paint.strokeWidth = 1f
        canvas.drawLine(40f, currentY, pageWidth - 40f, currentY, paint)

        // --- 2. INFORMACIÓN DEL CLIENTE ---
        currentY += 20f
        // Caja de fondo para datos del cliente
        paint.color = Color.rgb(245, 247, 250)
        val clientBox = RectF(40f, currentY, pageWidth - 40f, currentY + 54f)
        canvas.drawRoundRect(clientBox, 8f, 8f, paint)

        paint.color = Color.rgb(0, 80, 110)
        paint.textSize = 10f
        paint.isFakeBoldText = true
        canvas.drawText("DATOS DEL CLIENTE Y PROYECTO", 52f, currentY + 18f, paint)

        paint.color = Color.rgb(30, 40, 50)
        paint.textSize = 11f
        val clientName = if (quote.client.name.isNotBlank()) quote.client.name else "Cliente General"
        canvas.drawText(clientName, 52f, currentY + 36f, paint)

        paint.isFakeBoldText = false
        paint.textSize = 9.5f
        paint.color = Color.rgb(90, 100, 110)
        val phoneContact = if (quote.client.phone.isNotBlank()) "Tel: ${quote.client.phone}" else "Tel: Sin registrar"
        val emailContact = if (quote.client.email.isNotBlank()) "  |  ${quote.client.email}" else ""
        canvas.drawText("$phoneContact$emailContact", 280f, currentY + 36f, paint)

        val proj = if (quote.projectName.isNotBlank()) quote.projectName else (quote.items.firstOrNull()?.pieceName ?: "Proyecto 3D")
        paint.color = Color.rgb(40, 50, 60)
        paint.isFakeBoldText = true
        canvas.drawText("Proyecto: $proj (${formatModels(quote.items.size)} / ${formatUnits(quote.items.sumOf { it.quantity })})", 52f, currentY + 52f, paint)

        // --- 3. TABLA DE ÍTEMS / PIEZAS ---
        currentY += 82f
        // Encabezado de la tabla
        paint.color = Color.rgb(0, 80, 110)
        val headerBox = RectF(40f, currentY, pageWidth - 40f, currentY + 22f)
        canvas.drawRoundRect(headerBox, 4f, 4f, paint)

        paint.color = Color.WHITE
        paint.textSize = 9.5f
        paint.isFakeBoldText = true
        canvas.drawText("PIEZA / DESCRIPCIÓN", 50f, currentY + 15f, paint)
        canvas.drawText("MATERIAL", 230f, currentY + 15f, paint)
        canvas.drawText("CANT.", 330f, currentY + 15f, paint)
        canvas.drawText("GRAMOS", 375f, currentY + 15f, paint)
        canvas.drawText("HORAS", 435f, currentY + 15f, paint)
        canvas.drawText("SUBTOTAL", 485f, currentY + 15f, paint)

        currentY += 24f

        // Filas de piezas
        for (item in quote.items) {
            val itemBreakdown = CostCalculator.calculateItemCost(item, config, quote.profitMarginPercent)
            val hasPhotos = item.photoUris.isNotEmpty()
            val rowHeight = if (hasPhotos) 46f else 28f

            // Fondo alternado suave
            paint.color = Color.rgb(252, 253, 255)
            canvas.drawRect(40f, currentY, pageWidth - 40f, currentY + rowHeight, paint)

            var textOffset = 50f

            // Si tiene fotos o render 3D, renderizamos una miniatura destacada de la pieza
            if (hasPhotos) {
                try {
                    val firstPhoto = item.photoUris.first()
                    val originalBitmap: Bitmap? = if (firstPhoto.startsWith("data:image")) {
                        val base64Part = firstPhoto.substringAfter("base64,")
                        val bytes = android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else {
                        val firstUri = Uri.parse(firstPhoto)
                        if (firstUri.scheme == "file") {
                            java.io.FileInputStream(File(firstUri.path ?: ""))
                        } else {
                            context.contentResolver.openInputStream(firstUri)
                        }?.use { input ->
                            BitmapFactory.decodeStream(input)
                        }
                    }

                    if (originalBitmap != null) {
                        val thumbSize = 38
                        val scaled = Bitmap.createScaledBitmap(originalBitmap, thumbSize, thumbSize, true)
                        
                        // Fondo oscuro redondeado para destacar el render 3D
                        paint.color = Color.rgb(15, 23, 42)
                        paint.style = Paint.Style.FILL
                        canvas.drawRoundRect(RectF(48f, currentY + 5f, 48f + thumbSize, currentY + 5f + thumbSize), 6f, 6f, paint)
                        
                        // Dibujar imagen
                        canvas.drawBitmap(scaled, 48f, currentY + 5f, null)

                        // Borde sutil
                        paint.color = Color.rgb(180, 200, 220)
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 0.8f
                        canvas.drawRoundRect(RectF(48f, currentY + 5f, 48f + thumbSize, currentY + 5f + thumbSize), 6f, 6f, paint)
                        paint.style = Paint.Style.FILL

                        textOffset = 96f
                    }
                } catch (e: Exception) {
                    textOffset = 50f
                }
            }

            // Nombre de la pieza
            paint.color = Color.rgb(20, 30, 40)
            paint.textSize = 9.5f
            paint.isFakeBoldText = true
            val displayName = if (item.pieceName.length > 22) item.pieceName.take(20) + "..." else item.pieceName
            canvas.drawText(displayName, textOffset, currentY + 18f, paint)

            if (hasPhotos) {
                paint.textSize = 8f
                paint.color = Color.rgb(0, 120, 180)
                paint.isFakeBoldText = false
                canvas.drawText("${item.photoUris.size} foto(s) adjunta(s)", textOffset, currentY + 30f, paint)
            }

            // Datos de la tabla
            paint.isFakeBoldText = false
            paint.textSize = 9f
            paint.color = Color.rgb(70, 80, 90)

            val materialDisplay = if (item.materialName.length > 15) item.materialName.take(13) + ".." else item.materialName
            canvas.drawText(materialDisplay, 230f, currentY + 18f, paint)
            canvas.drawText("${item.quantity} pza", 330f, currentY + 18f, paint)
            canvas.drawText("${item.grams.toInt()} g", 375f, currentY + 18f, paint)
            canvas.drawText("${String.format(Locale.US, "%.1f", item.printHours)} h", 435f, currentY + 18f, paint)

            paint.isFakeBoldText = true
            paint.color = Color.rgb(0, 80, 110)
            canvas.drawText("${config.currencySymbol} ${String.format(Locale.US, "%.2f", itemBreakdown.totalSalePrice)}", 485f, currentY + 18f, paint)

            // Línea divisoria de fila
            currentY += rowHeight
            paint.color = Color.rgb(235, 240, 245)
            paint.strokeWidth = 0.8f
            canvas.drawLine(40f, currentY, pageWidth - 40f, currentY, paint)
        }

        // --- 4. RESUMEN FINANCIERO Y TOTALES ---
        currentY += 20f
        val summaryLeft = 310f
        val summaryWidth = pageWidth - 40f - summaryLeft

        val hasExtras = breakdown.orderPrepFee > 0.0 || breakdown.minAdjustment > 0.0
        val boxHeight = if (hasExtras) 130f else 105f

        // Tarjeta de Totales
        paint.color = Color.rgb(245, 248, 252)
        val summaryBox = RectF(summaryLeft, currentY, pageWidth - 40f, currentY + boxHeight)
        canvas.drawRoundRect(summaryBox, 8f, 8f, paint)

        paint.color = Color.rgb(0, 80, 110)
        paint.strokeWidth = 1.5f
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(summaryBox, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        var sumY = currentY + 18f
        paint.textSize = 9.5f
        paint.color = Color.rgb(70, 80, 90)
        paint.isFakeBoldText = false

        if (hasExtras) {
            canvas.drawText("Subtotal piezas:", summaryLeft + 15f, sumY, paint)
            val subPiezasStr = "${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.piecesSubtotal)}"
            canvas.drawText(subPiezasStr, pageWidth - 55f - paint.measureText(subPiezasStr), sumY, paint)
            sumY += 16f

            if (breakdown.orderPrepFee > 0.0) {
                canvas.drawText("Prep. de pedido:", summaryLeft + 15f, sumY, paint)
                val prepStr = "${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.orderPrepFee)}"
                canvas.drawText(prepStr, pageWidth - 55f - paint.measureText(prepStr), sumY, paint)
                sumY += 16f
            }

            if (breakdown.minAdjustment > 0.0) {
                canvas.drawText("Ajuste tarifa mín.:", summaryLeft + 15f, sumY, paint)
                val minStr = "${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.minAdjustment)}"
                canvas.drawText(minStr, pageWidth - 55f - paint.measureText(minStr), sumY, paint)
                sumY += 16f
            }
        }

        canvas.drawText("Total Cotizado:", summaryLeft + 15f, sumY, paint)
        paint.isFakeBoldText = true
        val totalCotStr = "${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.totalSalePrice)}"
        canvas.drawText(totalCotStr, pageWidth - 55f - paint.measureText(totalCotStr), sumY, paint)
        sumY += 18f

        paint.isFakeBoldText = false
        paint.color = Color.rgb(30, 140, 60) // Verde anticipo
        canvas.drawText("Anticipo Registrado:", summaryLeft + 15f, sumY, paint)
        paint.isFakeBoldText = true
        val depositStr = "- ${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.advanceDeposit)}"
        canvas.drawText(depositStr, pageWidth - 55f - paint.measureText(depositStr), sumY, paint)
        sumY += 12f

        // Línea divisoria en resumen
        paint.color = Color.rgb(210, 220, 230)
        paint.strokeWidth = 1f
        canvas.drawLine(summaryLeft + 15f, sumY, pageWidth - 55f, sumY, paint)
        sumY += 18f

        // Total y Saldo Restante
        paint.textSize = 11f
        paint.color = Color.rgb(0, 80, 110)
        paint.isFakeBoldText = true
        canvas.drawText("SALDO PENDIENTE:", summaryLeft + 15f, sumY, paint)
        val balanceStr = "${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.remainingBalance)}"
        paint.textSize = 13.5f
        paint.color = Color.rgb(200, 70, 20) // Naranja/Rojo Saldo
        canvas.drawText(balanceStr, pageWidth - 55f - paint.measureText(balanceStr), sumY, paint)

        // --- 5. TÉRMINOS Y FORMA DE PAGO (Columna Izquierda) ---
        val termsBox = RectF(40f, currentY, summaryLeft - 15f, currentY + boxHeight)
        paint.color = Color.rgb(250, 251, 253)
        canvas.drawRoundRect(termsBox, 8f, 8f, paint)

        paint.color = Color.rgb(0, 80, 110)
        paint.textSize = 9.5f
        paint.isFakeBoldText = true
        canvas.drawText("POLÍTICAS Y MÉTODO DE PAGO", 50f, currentY + 20f, paint)

        paint.isFakeBoldText = false
        paint.textSize = 8.5f
        paint.color = Color.rgb(80, 90, 100)
        canvas.drawText("• ${config.paymentInstructions}", 50f, currentY + 38f, paint)
        canvas.drawText("• ${config.warrantyTerms}", 50f, currentY + 54f, paint)
        if (quote.notes.isNotBlank()) {
            val noteDisplay = if (quote.notes.length > 45) quote.notes.take(42) + "..." else quote.notes
            canvas.drawText("• Nota: $noteDisplay", 50f, currentY + 70f, paint)
        }
        canvas.drawText("• Calidad garantizada en acabado y tolerancias.", 50f, currentY + 86f, paint)
        if (hasExtras) {
            canvas.drawText("• Tarifas aplicadas según políticas de taller.", 50f, currentY + 102f, paint)
        }

        // --- 6. PIE DE PÁGINA ---
        val footerY = pageHeight - 35f
        paint.color = Color.rgb(140, 150, 160)
        paint.textSize = 8f
        paint.isFakeBoldText = false
        val footerText = "Comprobante emitido electrónicamente por Cotiza3D • Taller de Impresión y Fabricación Digital"
        val footerWidth = paint.measureText(footerText)
        canvas.drawText(footerText, (pageWidth - footerWidth) / 2f, footerY, paint)

        pdfDocument.finishPage(page)

        // Guardar archivo en cache
        val pdfsDir = File(context.cacheDir, "pdfs")
        if (!pdfsDir.exists()) {
            pdfsDir.mkdirs()
        }
        val file = File(pdfsDir, "${quote.folio}.pdf")
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return file
    }

    fun sharePdfViaWhatsApp(
        context: Context,
        pdfFile: File,
        quote: Quote,
        config: WorkshopConfig
    ) {
        val breakdown = CostCalculator.calculateQuoteCost(quote, config)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val clientGreeting = if (quote.client.name.isNotBlank()) "Estimad@ ${quote.client.name}" else "Hola"
        val proj = if (quote.projectName.isNotBlank()) quote.projectName else (quote.items.firstOrNull()?.pieceName ?: "Proyecto 3D")
        val totalUnits = quote.items.sumOf { it.quantity }
        val piecesNames = quote.items.joinToString { it.pieceName }
        val modelsText = formatModels(quote.items.size)
        val unitsText = formatUnits(totalUnits)

        val messageText = """
            $clientGreeting, te compartimos la cotización formal *${quote.folio}* para tu proyecto *$proj*:
            
            *Piezas:* $modelsText ($unitsText)
            *Detalle:* $piecesNames
            *Total:* ${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.totalSalePrice)}
            *Anticipo:* ${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.advanceDeposit)}
            *Saldo a la entrega:* ${config.currencySymbol} ${String.format(Locale.US, "%.2f", breakdown.remainingBalance)}
            
            Adjunto encontrarás el comprobante formal en PDF con el desglose de piezas, especificaciones y fotografías de referencia.
            
            ¡Quedamos a tus órdenes para iniciar la producción!
            — *${config.businessName}*
            WhatsApp: ${config.phone}
            Correo: ${config.email}
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, messageText)
            putExtra(Intent.EXTRA_SUBJECT, "Cotización ${quote.folio} - ${config.businessName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Compartir Comprobante PDF"))
    }
}
