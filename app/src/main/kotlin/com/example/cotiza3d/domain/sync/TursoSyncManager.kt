package com.example.cotiza3d.domain.sync

import com.example.cotiza3d.data.model.Client
import com.example.cotiza3d.data.model.MaterialItem
import com.example.cotiza3d.data.model.Quote
import com.example.cotiza3d.data.model.QuoteItem
import com.example.cotiza3d.data.model.QuoteStatus
import com.example.cotiza3d.data.model.WorkshopConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

import com.example.cotiza3d.data.model.PrinterItem

data class SyncResult(
    val success: Boolean,
    val syncedQuotes: List<Quote>,
    val syncedMaterials: List<MaterialItem>,
    val syncedPrinters: List<PrinterItem> = emptyList(),
    val message: String
)

object TursoSyncManager {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private fun normalizeUrl(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.startsWith("libsql://")) {
            url = "https://" + url.removePrefix("libsql://")
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        if (!url.endsWith("/v2/pipeline")) {
            url = url.trimEnd('/') + "/v2/pipeline"
        }
        return url
    }

    private fun executePipeline(
        pipelineUrl: String,
        authToken: String,
        statements: List<Pair<String, List<Any?>>>
    ): JsonObject {
        val url = URL(pipelineUrl)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", "Bearer ${authToken.trim()}")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.doOutput = true

        val requestsArray = buildJsonArray {
            for ((sql, args) in statements) {
                add(buildJsonObject {
                    put("type", "execute")
                    put("stmt", buildJsonObject {
                        put("sql", sql)
                        if (args.isNotEmpty()) {
                            put("args", buildJsonArray {
                                for (arg in args) {
                                    add(buildJsonObject {
                                        when (arg) {
                                            null -> put("type", "null")
                                            is Number -> put("type", "float").also { put("value", arg.toDouble()) }
                                            is Boolean -> put("type", "integer").also { put("value", if (arg) 1 else 0) }
                                            else -> put("type", "text").also { put("value", arg.toString()) }
                                        }
                                    })
                                }
                            })
                        }
                    })
                })
            }
            add(buildJsonObject { put("type", "close") })
        }

        val requestBody = buildJsonObject {
            put("requests", requestsArray)
        }.toString()

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(requestBody)
            writer.flush()
        }

        val responseCode = conn.responseCode
        val inputStream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
            ?: throw IllegalStateException("Error de conexión con Turso (HTTP $responseCode)")

        val responseText = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()

        if (responseCode !in 200..299) {
            throw IllegalStateException("Error HTTP $responseCode de Turso: $responseText")
        }

        return json.parseToJsonElement(responseText).jsonObject
    }

    suspend fun syncAll(
        localQuotes: List<Quote>,
        localMaterials: List<MaterialItem>,
        localPrinters: List<PrinterItem> = emptyList(),
        config: WorkshopConfig
    ): SyncResult = withContext(Dispatchers.IO) {
        val endpoint = normalizeUrl(config.tursoDatabaseUrl)
        val token = config.tursoAuthToken.trim()

        if (token.isBlank() || config.tursoDatabaseUrl.isBlank()) {
            return@withContext SyncResult(false, localQuotes, localMaterials, localPrinters, "Credenciales de Turso no configuradas")
        }

        try {
            // 1. Obtener cotizaciones, materiales e impresoras desde Turso
            val pullResponse = executePipeline(
                pipelineUrl = endpoint,
                authToken = token,
                statements = listOf(
                    "SELECT id, folio, client_name, client_phone, client_email, profit_margin, advance_deposit, status, notes, created_at, items_json, project_name, updated_at FROM quotes ORDER BY updated_at DESC;" to emptyList(),
                    "SELECT id, brand, type, color, spool_price, spool_weight_grams, is_generic FROM materials;" to emptyList(),
                    "SELECT id, name, type, speed_grams_per_hour, wattage, wear_rate_hourly, is_generic FROM printers;" to emptyList()
                )
            )

            val results = pullResponse["results"]?.jsonArray ?: JsonArray(emptyList())

            // Parsear cotizaciones remotas
            val remoteQuotes = mutableListOf<Quote>()
            val quotesResult = results.getOrNull(0)?.jsonObject?.get("response")?.jsonObject?.get("result")?.jsonObject
            val quotesRows = quotesResult?.get("rows")?.jsonArray ?: JsonArray(emptyList())

            for (rowElement in quotesRows) {
                val row = rowElement.jsonArray
                val id = row.getOrNull(0)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: continue
                val folio = row.getOrNull(1)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: "COT"
                val cName = row.getOrNull(2)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val cPhone = row.getOrNull(3)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val cEmail = row.getOrNull(4)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val margin = row.getOrNull(5)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 50.0
                val deposit = row.getOrNull(6)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 0.0
                val statusStr = row.getOrNull(7)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: "PENDING"
                val notes = row.getOrNull(8)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val createdAt = row.getOrNull(9)?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
                val itemsJson = row.getOrNull(10)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: "[]"
                val projName = row.getOrNull(11)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val updatedAt = row.getOrNull(12)?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: createdAt

                val itemsList = try {
                    json.decodeFromString<List<QuoteItem>>(itemsJson)
                } catch (e: Exception) {
                    emptyList()
                }

                val status = try {
                    QuoteStatus.valueOf(statusStr)
                } catch (e: Exception) {
                    QuoteStatus.PENDING
                }

                val resolvedProjectName = if (projName.isNotBlank()) projName else (itemsList.firstOrNull()?.pieceName ?: "Proyecto 3D")

                remoteQuotes.add(
                    Quote(
                        id = id,
                        folio = folio,
                        projectName = resolvedProjectName,
                        client = Client(name = cName, phone = cPhone, email = cEmail),
                        items = itemsList,
                        profitMarginPercent = margin,
                        advanceDeposit = deposit,
                        status = status,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt
                    )
                )
            }

            // Parsear materiales remotos
            val materialsResult = results.getOrNull(1)?.jsonObject?.get("response")?.jsonObject?.get("result")?.jsonObject
            val materialsRows = materialsResult?.get("rows")?.jsonArray ?: JsonArray(emptyList())
            val remoteMaterials = mutableListOf<MaterialItem>()
            for (rowElement in materialsRows) {
                val row = rowElement.jsonArray
                val mId = row.getOrNull(0)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: continue
                val mBrand = row.getOrNull(1)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val mType = row.getOrNull(2)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val mColor = row.getOrNull(3)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val mPrice = row.getOrNull(4)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 450.0
                val mWeight = row.getOrNull(5)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 1000.0
                val mIsGen = (row.getOrNull(6)?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: 0L) == 1L
                remoteMaterials.add(
                    MaterialItem(
                        id = mId,
                        brand = mBrand,
                        type = mType,
                        color = mColor,
                        spoolPrice = mPrice,
                        spoolWeightGrams = mWeight,
                        isGeneric = mIsGen
                    )
                )
            }
            val finalMaterials = if (remoteMaterials.isNotEmpty()) remoteMaterials else localMaterials

            // Parsear impresoras remotas
            val printersResult = results.getOrNull(2)?.jsonObject?.get("response")?.jsonObject?.get("result")?.jsonObject
            val printersRows = printersResult?.get("rows")?.jsonArray ?: JsonArray(emptyList())
            val remotePrinters = mutableListOf<PrinterItem>()
            for (rowElement in printersRows) {
                val row = rowElement.jsonArray
                val pId = row.getOrNull(0)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: continue
                val pName = row.getOrNull(1)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: ""
                val pType = row.getOrNull(2)?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull ?: "fdm_std"
                val pSpeed = row.getOrNull(3)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 15.0
                val pWattage = row.getOrNull(4)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 150.0
                val pWear = row.getOrNull(5)?.jsonObject?.get("value")?.jsonPrimitive?.doubleOrNull ?: 8.0
                val pIsGen = (row.getOrNull(6)?.jsonObject?.get("value")?.jsonPrimitive?.longOrNull ?: 0L) == 1L
                remotePrinters.add(
                    PrinterItem(
                        id = pId,
                        name = pName,
                        type = pType,
                        speedGramsPerHour = pSpeed,
                        wattage = pWattage,
                        wearRateHourly = pWear,
                        isGeneric = pIsGen
                    )
                )
            }
            val finalPrinters = if (remotePrinters.isNotEmpty()) remotePrinters else localPrinters

            // Combinación inteligente de cotizaciones (Merge con resolución LWW mediante updatedAt)
            val mergedQuotesMap = mutableMapOf<String, Quote>()
            for (q in remoteQuotes) {
                mergedQuotesMap[q.id] = q
            }
            for (localQ in localQuotes) {
                val existing = mergedQuotesMap[localQ.id]
                if (existing == null || localQ.updatedAt >= existing.updatedAt) {
                    mergedQuotesMap[localQ.id] = localQ
                }
            }
            val finalQuotes = mergedQuotesMap.values.sortedByDescending { it.createdAt }

            // Subir a Turso aquellas cotizaciones locales que no estaban en Turso o fueron modificadas
            val statementsToPush = mutableListOf<Pair<String, List<Any?>>>()
            for (q in finalQuotes) {
                val itemsString = json.encodeToString(q.items)
                val proj = if (q.projectName.isNotBlank()) q.projectName else (q.items.firstOrNull()?.pieceName ?: "Proyecto 3D")
                statementsToPush.add(
                    """INSERT OR REPLACE INTO quotes (
                        id, folio, client_name, client_phone, client_email, profit_margin, advance_deposit, status, notes, created_at, items_json, updated_at, project_name
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);""" to listOf(
                        q.id,
                        q.folio,
                        q.client.name,
                        q.client.phone,
                        q.client.email,
                        q.profitMarginPercent,
                        q.advanceDeposit,
                        q.status.name,
                        q.notes,
                        q.createdAt,
                        itemsString,
                        q.updatedAt,
                        proj
                    )
                )
            }

            if (statementsToPush.isNotEmpty()) {
                executePipeline(endpoint, token, statementsToPush)
            }

            SyncResult(
                success = true,
                syncedQuotes = finalQuotes,
                syncedMaterials = finalMaterials,
                syncedPrinters = finalPrinters,
                message = "Sincronizado con Turso: ${finalQuotes.size} cotizaciones actualizadas."
            )
        } catch (e: Exception) {
            e.printStackTrace()
            SyncResult(false, localQuotes, localMaterials, localPrinters, "Error de sincronización: ${e.localizedMessage}")
        }
    }

    suspend fun pushQuote(quote: Quote, config: WorkshopConfig) = withContext(Dispatchers.IO) {
        val endpoint = normalizeUrl(config.tursoDatabaseUrl)
        val token = config.tursoAuthToken.trim()
        if (token.isBlank() || config.tursoDatabaseUrl.isBlank()) return@withContext

        try {
            val itemsString = json.encodeToString(quote.items)
            val proj = if (quote.projectName.isNotBlank()) quote.projectName else (quote.items.firstOrNull()?.pieceName ?: "Proyecto 3D")
            executePipeline(
                pipelineUrl = endpoint,
                authToken = token,
                statements = listOf(
                    """INSERT OR REPLACE INTO quotes (
                        id, folio, client_name, client_phone, client_email, profit_margin, advance_deposit, status, notes, created_at, items_json, updated_at, project_name
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);""" to listOf(
                        quote.id,
                        quote.folio,
                        quote.client.name,
                        quote.client.phone,
                        quote.client.email,
                        quote.profitMarginPercent,
                        quote.advanceDeposit,
                        quote.status.name,
                        quote.notes,
                        quote.createdAt,
                        itemsString,
                        quote.updatedAt,
                        proj
                    )
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun deleteQuote(quoteId: String, config: WorkshopConfig) = withContext(Dispatchers.IO) {
        val endpoint = normalizeUrl(config.tursoDatabaseUrl)
        val token = config.tursoAuthToken.trim()
        if (token.isBlank() || config.tursoDatabaseUrl.isBlank()) return@withContext

        try {
            executePipeline(
                pipelineUrl = endpoint,
                authToken = token,
                statements = listOf(
                    "DELETE FROM quotes WHERE id = ?;" to listOf(quoteId)
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
