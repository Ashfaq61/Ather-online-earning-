package com.example.observability

import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.TraceSpanEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * OpenTelemetry & Langfuse/Opik-compatible observability tracker.
 * Automatically redacts private credentials from every recorded span.
 */
class ObservabilityTracker(
    private val dao: AetherDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun recordSpan(
        traceId: String,
        parentSpanId: String = "",
        agentName: String,
        stage: String,
        modelUsed: String,
        tokensIn: Int,
        tokensOut: Int,
        costUsd: Double,
        durationMs: Long,
        status: String,
        errorDetail: String = "",
        otlpEndpoint: String = ""
    ): TraceSpanEntity {
        val sanitizedErr = PromptInjectionFirewall.redactSecrets(errorDetail).take(260)
        val span = TraceSpanEntity(
            id = "span_${UUID.randomUUID().toString().take(10)}",
            traceId = traceId,
            parentSpanId = parentSpanId,
            agentName = agentName,
            stage = stage,
            modelUsed = modelUsed,
            tokensIn = tokensIn,
            tokensOut = tokensOut,
            costUsd = costUsd,
            durationMs = durationMs,
            status = status,
            errorDetail = sanitizedErr
        )
        dao.insertTraceSpan(span)

        if (otlpEndpoint.startsWith("https://") || otlpEndpoint.startsWith("http://")) {
            exportOtlpSpanBestEffort(otlpEndpoint, span)
        }
        return span
    }

    private suspend fun exportOtlpSpanBestEffort(endpoint: String, span: TraceSpanEntity) = withContext(ioDispatcher) {
        runCatching {
            val payload = JSONObject().apply {
                put(
                    "resourceSpans",
                    JSONArray().put(
                        JSONObject().put(
                            "scopeSpans",
                            JSONArray().put(
                                JSONObject().put(
                                    "spans",
                                    JSONArray().put(
                                        JSONObject().apply {
                                            put("traceId", span.traceId)
                                            put("spanId", span.id)
                                            put("name", "${span.agentName}:${span.stage}")
                                            put("status", span.status)
                                            put("durationMs", span.durationMs)
                                            put("tokensIn", span.tokensIn)
                                            put("tokensOut", span.tokensOut)
                                        }
                                    )
                                )
                            )
                        )
                    )
                )
            }.toString()

            val req = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().close()
        }
    }
}
