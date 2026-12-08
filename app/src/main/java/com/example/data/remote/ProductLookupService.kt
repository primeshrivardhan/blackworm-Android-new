package com.example.data.remote

import android.util.Log
import com.example.model.ProductMeta
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "ProductLookupService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GroundingSource(
    val title: String,
    val uri: String
)

data class ProductLookupResult(
    val meta: ProductMeta,
    val sources: List<GroundingSource>,
    val searchEntryPointHtml: String?,
    val verificationNote: String
)

data class CompanyProductSuggestion(
    val productNameEnglish: String,
    val productNameMarathi: String,
    val category: String,
    val shortComposition: String
)

sealed interface ProductLookupUiState {
    data object Idle : ProductLookupUiState
    data class Loading(val message: String) : ProductLookupUiState
    data class Success(val result: ProductLookupResult) : ProductLookupUiState
    data class SuggestionsReady(
        val companyName: String,
        val suggestions: List<CompanyProductSuggestion>,
        val sources: List<GroundingSource>
    ) : ProductLookupUiState
    data class Error(val message: String) : ProductLookupUiState
}

/**
 * Grounded agricultural product lookup powered by Firebase AI Logic + Google Search.
 * Follows zero-fabrication rules: unverified fields or unavailable dosages strictly resolve to "N/A".
 */
object ProductLookupService {

    private val productSystemInstruction = content {
        text(
            """
            You are an authoritative agricultural product specification verifier for Indian & global agrochemical, fertilizer, PGR, bio-stimulant, and micronutrient brands (e.g. Bayer, Syngenta, FMC, BASF, UPL, Corteva, Adama, Dhanuka, PI Industries, Rallis, Indofil, Mahafeed, Coromandel, IFFCO, Aries, Biostadt, Gharda, Godrej Agrovet, Sumitomo, Nichino, Bharat Certis, Crystal, Tropical Agro, Blackworm, etc.).

            STRICT VERIFICATION & ZERO-GUESSING POLICY:
            1. Always verify product facts from Google Search results (official manufacturer datasheets, official labels, CIB&RC registered labels, or reputable Indian agro-portals).
            2. NEVER guess, invent, or extrapolate dosages, active ingredients (Composition), or crops.
            3. If an application method is NOT officially labeled/verified for the product (for example, Drip Dose or Basal Dose for a foliar-only spray), return exact string "N/A" for that field.
            4. If Composition or MOA cannot be verified with high confidence, return exact string "N/A".
            5. If the product name is unknown, fictitious, or completely unverified on Google Search, set verified = false and explain briefly in verificationNote.
            6. Provide both English name and accurate Marathi transliteration/name (Devanagari script) in productNameEnglish and productNameMarathi.
            7. Keep values concise, farmer-friendly, and structured.
            """.trimIndent()
        )
    }

    private val companySystemInstruction = content {
        text(
            """
            You are an agricultural catalog assistant. Use Google Search to list real, officially marketed agricultural products (insecticides, fungicides, herbicides, fertilizers, PGRs, micronutrients) sold by the requested company.
            NEVER invent product names. If the company has no verifiable agricultural products, return an empty suggestions array.
            """.trimIndent()
        )
    }

    private val productSchema = Schema.obj(
        properties = mapOf(
            "verified" to Schema.boolean(description = "True only if verified in official/reliable Google Search results"),
            "verificationNote" to Schema.string(description = "Short note about verification or why product could not be verified"),
            "productNameEnglish" to Schema.string(description = "Official English brand/product name"),
            "productNameMarathi" to Schema.string(description = "Accurate Marathi Devanagari name/transliteration, or N/A"),
            "company" to Schema.string(description = "Official manufacturer/company name, or N/A"),
            "category" to Schema.string(description = "Bilingual category e.g. 'कीटकनाशक (Insecticide)', 'बुरशीनाशक (Fungicide)', 'तणनाशक (Herbicide)', 'संजीवके (PGR)', 'खते (Fertilizer)', 'सूक्ष्म अन्नद्रव्ये (Micronutrient)', or N/A"),
            "moa" to Schema.string(description = "Mode of Action & IRAC/FRAC/HRAC group or systemic/contact nature, or N/A"),
            "composition" to Schema.string(description = "Exact chemical active ingredients & percentage formulation, or N/A"),
            "recommendedCrops" to Schema.string(description = "Officially recommended crops comma-separated, or N/A"),
            "targetPest" to Schema.string(description = "Target pests, diseases, weeds, or physiological benefit, or N/A"),
            "sprayDose" to Schema.string(description = "Official foliar spray dose (e.g. '0.4 ml/ltr (60 ml/acre)'), or N/A"),
            "dripDose" to Schema.string(description = "Official drip/fertigation dose if officially recommended, else N/A"),
            "drenchingDose" to Schema.string(description = "Official drenching dose if officially recommended, else N/A"),
            "basalDose" to Schema.string(description = "Official basal/soil application dose if officially recommended, else N/A"),
            "scheduleDefaultDose" to Schema.string(description = "Numeric/short primary dose value for schedule builder (e.g. '0.4'), or empty string if none"),
            "scheduleDefaultUnit" to Schema.string(description = "One of ml/ltr, gm/ltr, kg/acre, ml/acre, gm/acre, ppm, or empty string if none"),
            "tip" to Schema.string(description = "Short verified usage precaution/compatibility tip, or empty string")
        )
    )

    private val companySuggestionsSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "productNameEnglish" to Schema.string(),
                        "productNameMarathi" to Schema.string(),
                        "category" to Schema.string(),
                        "shortComposition" to Schema.string()
                    )
                ),
                description = "Up to 6 verified flagship agricultural products of the company"
            )
        )
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema?,
        instruction: com.google.firebase.ai.type.Content
    ): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = instruction,
        tools = listOf(Tool.googleSearch())
    )

    private val primaryProductSchemaModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, productSchema, productSystemInstruction)
    }

    private val fallbackProductSchemaModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, productSchema, productSystemInstruction)
    }

    private val primaryProductSearchTextModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, null, productSystemInstruction)
    }

    private val fallbackProductSearchTextModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, null, productSystemInstruction)
    }

    private val primaryCompanyModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, companySuggestionsSchema, companySystemInstruction)
    }

    private val fallbackCompanyModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, companySuggestionsSchema, companySystemInstruction)
    }

    private val primaryCompanyTextModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, null, companySystemInstruction)
    }

    private val fallbackCompanyTextModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, null, companySystemInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private fun isSchemaToolIncompatible400(e: Exception): Boolean {
        if (e !is ServerException) return false
        val msg = e.message.orEmpty().lowercase()
        return ("400" in msg || "invalid" in msg || "unsupported" in msg) &&
            ("mime" in msg || "schema" in msg || "json" in msg || "tool" in msg || "search" in msg)
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private data class StreamResult(
        val text: String,
        val sources: List<GroundingSource>,
        val searchEntryPointHtml: String?
    )

    private suspend fun streamWithGrounding(
        model: GenerativeModel,
        prompt: String
    ): StreamResult {
        val textBuffer = StringBuilder()
        val seenUris = LinkedHashSet<String>()
        val sources = mutableListOf<GroundingSource>()
        var renderedHtml: String? = null

        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                textBuffer.append(delta)
            }
            val gm = chunk.candidates.firstOrNull()?.groundingMetadata
            if (gm != null) {
                gm.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }?.let {
                    renderedHtml = it
                }
                gm.groundingChunks.forEach { gc ->
                    val web = gc.web
                    val uri = web?.uri?.trim().orEmpty()
                    val title = web?.title?.trim().orEmpty()
                    if (uri.isNotBlank() && seenUris.add(uri)) {
                        sources += GroundingSource(
                            title = title.ifBlank { uri },
                            uri = uri
                        )
                    } else if (title.isNotBlank() && uri.isBlank() && seenUris.add(title)) {
                        sources += GroundingSource(title = title, uri = "")
                    }
                }
            }
        }
        return StreamResult(
            text = textBuffer.toString(),
            sources = sources,
            searchEntryPointHtml = renderedHtml
        )
    }

    suspend fun lookupProduct(
        productNameQuery: String,
        companyQuery: String
    ): Result<ProductLookupResult> {
        val cleanProduct = productNameQuery.trim()
        val cleanCompany = companyQuery.trim()
        if (cleanProduct.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a Product Name to search."))
        }

        val prompt = buildString {
            appendLine("Search Google for official agricultural product technical label & dosage specifications for:")
            appendLine("- Product Name: \"$cleanProduct\"")
            if (cleanCompany.isNotBlank()) {
                appendLine("- Company / Brand: \"$cleanCompany\"")
            }
            appendLine()
            appendLine("Return exact JSON with keys:")
            appendLine("verified (boolean), verificationNote, productNameEnglish, productNameMarathi, company, category, moa, composition, recommendedCrops, targetPest, sprayDose, dripDose, drenchingDose, basalDose, scheduleDefaultDose, scheduleDefaultUnit, tip.")
            appendLine("RULES: Use ONLY verified facts from Google Search. NEVER guess dosages or composition. If any field or dose (spray/drip/drenching/basal) is NOT officially labeled/found, set it strictly to \"N/A\".")
        }

        return try {
            val streamRes = try {
                runWithFallback(primaryProductSchemaModel, fallbackProductSchemaModel) { model ->
                    streamWithGrounding(model, prompt)
                }
            } catch (e: ServerException) {
                if (!isSchemaToolIncompatible400(e)) throw e
                Log.w(TAG, "Schema + GoogleSearch combined mode unsupported; retrying JSON prompt with GoogleSearch tool", e)
                val jsonPrompt = prompt + "\nOutput ONLY a valid raw JSON object (no markdown fences, no commentary)."
                runWithFallback(primaryProductSearchTextModel, fallbackProductSearchTextModel) { model ->
                    streamWithGrounding(model, jsonPrompt)
                }
            }

            if (streamRes.text.isBlank()) {
                return Result.failure(IllegalStateException("Google Search lookup returned an empty response. Please try again."))
            }

            val json = extractJsonObject(streamRes.text)
                ?: return Result.failure(IllegalStateException("Could not parse structured product specifications from search output."))

            val verified = json.optBoolean("verified", true)
            val note = json.optString("verificationNote").trim()

            fun fieldOrNa(key: String): String {
                val raw = json.optString(key).trim()
                return when {
                    raw.isBlank() ||
                        raw.equals("null", ignoreCase = true) ||
                        raw.equals("unknown", ignoreCase = true) ||
                        raw.equals("none", ignoreCase = true) ||
                        raw.equals("not available", ignoreCase = true) ||
                        raw == "-" -> "N/A"
                    else -> raw
                }
            }

            val enName = fieldOrNa("productNameEnglish").let {
                if (it == "N/A") cleanProduct else it
            }
            val mrName = fieldOrNa("productNameMarathi")
            val company = fieldOrNa("company")
            val category = fieldOrNa("category")
            val moa = fieldOrNa("moa")
            val composition = fieldOrNa("composition")
            val recommendedCrops = fieldOrNa("recommendedCrops")
            val targetPest = fieldOrNa("targetPest")
            val sprayDose = fieldOrNa("sprayDose")
            val dripDose = fieldOrNa("dripDose")
            val drenchingDose = fieldOrNa("drenchingDose")
            val basalDose = fieldOrNa("basalDose")

            val hasVerifiedTechnicalData = composition != "N/A" ||
                moa != "N/A" ||
                sprayDose != "N/A" ||
                dripDose != "N/A" ||
                drenchingDose != "N/A" ||
                basalDose != "N/A"

            if (!verified || !hasVerifiedTechnicalData) {
                val reason = note.ifBlank {
                    "Official verified product data for \"$cleanProduct\" could not be confirmed. Please verify spelling or company name."
                }
                return Result.failure(IllegalStateException(reason))
            }

            val scheduleDose = json.optString("scheduleDefaultDose").trim()
                .takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) && !it.equals("null", ignoreCase = true) }
                .orEmpty()
            val scheduleUnit = json.optString("scheduleDefaultUnit").trim()
                .takeIf { it in listOf("ml/ltr", "gm/ltr", "kg/acre", "ml/acre", "gm/acre", "ppm") }
                ?: "ml/ltr"
            val tip = json.optString("tip").trim()
                .takeUnless { it.equals("N/A", ignoreCase = true) || it.equals("null", ignoreCase = true) }
                .orEmpty()

            val meta = ProductMeta(
                productName = enName,
                productNameMarathi = mrName,
                company = company,
                category = category,
                moa = moa,
                composition = composition,
                recommendedCrops = recommendedCrops,
                targetPest = targetPest,
                sprayDose = sprayDose,
                dripDose = dripDose,
                drenchingDose = drenchingDose,
                basalDose = basalDose,
                defaultDose = scheduleDose,
                defaultUnit = scheduleUnit,
                tip = tip,
                sources = streamRes.sources.map { it.title }.distinct().take(4)
            )

            Result.success(
                ProductLookupResult(
                    meta = meta,
                    sources = streamRes.sources,
                    searchEntryPointHtml = streamRes.searchEntryPointHtml,
                    verificationNote = note.ifBlank { "Verified via Google Search" }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Product lookup timed out", e)
            Result.failure(IllegalStateException("Search timed out. Please check internet connection and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Product lookup failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Product lookup failed."))
        }
    }

    suspend fun suggestProductsForCompany(
        companyQuery: String
    ): Result<ProductLookupUiState.SuggestionsReady> {
        val cleanCompany = companyQuery.trim()
        if (cleanCompany.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a Company name first."))
        }

        val prompt = """
            Search Google for up to 6 popular, officially marketed agricultural products (insecticides, fungicides, herbicides, fertilizers, PGR, micronutrients) from company "$cleanCompany" in India.
            Return JSON object with key "suggestions": array of objects having keys:
            productNameEnglish, productNameMarathi, category, shortComposition.
            Only include real verified products sold by "$cleanCompany". If none verified, return empty array.
        """.trimIndent()

        return try {
            val streamRes = try {
                runWithFallback(primaryCompanyModel, fallbackCompanyModel) { model ->
                    streamWithGrounding(model, prompt)
                }
            } catch (e: ServerException) {
                if (!isSchemaToolIncompatible400(e)) throw e
                val jsonPrompt = prompt + "\nOutput ONLY raw JSON object."
                runWithFallback(primaryCompanyTextModel, fallbackCompanyTextModel) { model ->
                    streamWithGrounding(model, jsonPrompt)
                }
            }

            val json = extractJsonObject(streamRes.text)
                ?: return Result.failure(IllegalStateException("Could not read product list for \"$cleanCompany\"."))
            val arr = json.optJSONArray("suggestions") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val en = obj.optString("productNameEnglish").trim()
                    if (en.isNotBlank() && !en.equals("N/A", ignoreCase = true)) {
                        add(
                            CompanyProductSuggestion(
                                productNameEnglish = en,
                                productNameMarathi = obj.optString("productNameMarathi").trim().ifBlank { "N/A" },
                                category = obj.optString("category").trim().ifBlank { "N/A" },
                                shortComposition = obj.optString("shortComposition").trim().ifBlank { "N/A" }
                            )
                        )
                    }
                }
            }.distinctBy { it.productNameEnglish.lowercase() }.take(6)

            if (list.isEmpty()) {
                Result.failure(IllegalStateException("No verified agricultural products found for \"$cleanCompany\". Enter a Product Name directly."))
            } else {
                Result.success(
                    ProductLookupUiState.SuggestionsReady(
                        companyName = cleanCompany,
                        suggestions = list,
                        sources = streamRes.sources
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Company product search timed out", e)
            Result.failure(IllegalStateException("Company search timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Company product search failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Company search failed."))
        }
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim()
        runCatching { return JSONObject(trimmed) }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            runCatching { return JSONObject(trimmed.substring(start, end + 1)) }
        }
        return null
    }
}
