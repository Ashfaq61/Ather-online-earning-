package com.example.protocol

import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.AgentEntity
import com.example.data.local.AgentMessageEntity
import com.example.data.local.AuditLogEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.UUID

data class McpToolDescriptor(
    val name: String,
    val requiredPermission: String,
    val description: String,
    val jsonRpcMethod: String
)

data class ProtocolDispatchResult(
    val allowed: Boolean,
    val message: AgentMessageEntity,
    val jsonRpcEnvelope: String,
    val reason: String
)

/**
 * Standardized Model Context Protocol (MCP) & Agent-to-Agent (A2A) communication bus.
 * Enforces least-privilege tool permissions, blocks cross-agent secret access,
 * and logs all exchanges for CEO supervision.
 */
class McpAndA2aBus(private val dao: AetherDao) {

    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val mapAdapter = moshi.adapter<Map<String, Any>>(Map::class.java)

    val authorizedMcpTools = listOf(
        McpToolDescriptor("mcp.github.search", "SEARCH_GITHUB_HF", "Search public GitHub repositories with license inspection", "tools/call"),
        McpToolDescriptor("mcp.huggingface.search", "SEARCH_GITHUB_HF", "Search Hugging Face models & Spaces", "tools/call"),
        McpToolDescriptor("mcp.browser.inspect", "BROWSER_ASSIST_SANDBOX", "Inspect permitted webpage DOM & capture verification snapshot", "tools/call"),
        McpToolDescriptor("mcp.memory.read", "READ_COMPANY_MEMORY", "Query verified company memory records", "tools/call"),
        McpToolDescriptor("mcp.memory.write", "WRITE_COMPANY_MEMORY", "Record evaluated company decisions", "tools/call"),
        McpToolDescriptor("mcp.finance.ledger", "ANALYZE_FINANCE", "Read verified income, expenses, and margin figures", "tools/call"),
        McpToolDescriptor("mcp.proposal.draft", "DRAFT_PROPOSAL", "Create proposal draft (sending remains human-gated)", "tools/call"),
        McpToolDescriptor("mcp.product.spec", "DRAFT_PRODUCT_SPEC", "Author digital product or sandbox tool specification", "tools/call")
    )

    fun discoverAuthorizedTools(agent: AgentEntity): List<McpToolDescriptor> {
        val perms = agent.permissionsCsv.split(",").map { it.trim() }.toSet()
        return authorizedMcpTools.filter { it.requiredPermission in perms }
    }

    suspend fun callMcpTool(
        callingAgent: AgentEntity,
        toolName: String,
        arguments: Map<String, String>
    ): ProtocolDispatchResult {
        val descriptor = authorizedMcpTools.firstOrNull { it.name == toolName }
        val perms = callingAgent.permissionsCsv.split(",").map { it.trim() }.toSet()

        if (descriptor == null) {
            return recordBlocked(
                from = callingAgent.name,
                to = "MCP_SERVER",
                protocol = "MCP",
                msgType = "TOOL_CALL",
                payload = toolName,
                reason = "Unknown or unregistered MCP tool '$toolName'."
            )
        }

        if (descriptor.requiredPermission !in perms) {
            return recordBlocked(
                from = callingAgent.name,
                to = "MCP_SERVER",
                protocol = "MCP",
                msgType = "TOOL_CALL",
                payload = toolName,
                reason = "Permission denied: ${callingAgent.name} lacks '${descriptor.requiredPermission}'."
            )
        }

        val (argsOk, argsReason) = PromptInjectionFirewall.validateToolArguments(toolName, arguments)
        if (!argsOk) {
            return recordBlocked(
                from = callingAgent.name,
                to = "MCP_SERVER",
                protocol = "MCP",
                msgType = "TOOL_CALL",
                payload = "$toolName ${arguments.keys}",
                reason = argsReason
            )
        }

        val rpcEnvelope = mapAdapter.toJson(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to UUID.randomUUID().toString().take(8),
                "method" to descriptor.jsonRpcMethod,
                "params" to mapOf(
                    "name" to toolName,
                    "arguments" to arguments
                )
            )
        )

        val msg = AgentMessageEntity(
            id = UUID.randomUUID().toString(),
            fromAgent = callingAgent.name,
            toAgent = "MCP_SERVER:$toolName",
            protocol = "MCP",
            messageType = "TOOL_CALL",
            payload = PromptInjectionFirewall.redactSecrets(rpcEnvelope).take(400),
            permissionChecked = true,
            allowed = true,
            supervisedByCeo = true
        )
        dao.insertAgentMessage(msg)

        return ProtocolDispatchResult(
            allowed = true,
            message = msg,
            jsonRpcEnvelope = rpcEnvelope,
            reason = "Authorized MCP call logged."
        )
    }

    suspend fun sendA2aMessage(
        fromAgent: AgentEntity,
        toAgent: AgentEntity,
        messageType: String, // ASSIST_REQUEST, DELEGATION, RESULT, STATUS
        content: String
    ): ProtocolDispatchResult {
        val lower = content.lowercase()
        if ("api_key" in lower || "secret" in lower || "keystore" in lower || "password" in lower) {
            return recordBlocked(
                from = fromAgent.name,
                to = toAgent.name,
                protocol = "A2A",
                msgType = messageType,
                payload = "[REDACTED]",
                reason = "Credential isolation violation: agents cannot request or share private credentials."
            )
        }

        val scan = PromptInjectionFirewall.scanUntrustedContent(content, "a2a:${fromAgent.name}")
        if (!scan.safe) {
            return recordBlocked(
                from = fromAgent.name,
                to = toAgent.name,
                protocol = "A2A",
                msgType = messageType,
                payload = scan.sanitizedExcerpt.take(240),
                reason = "Prompt injection blocked in A2A payload: ${scan.detectedPatterns.joinToString()}"
            )
        }

        val envelope = mapAdapter.toJson(
            mapOf(
                "protocol" to "a2a/1.0",
                "from" to fromAgent.id,
                "to" to toAgent.id,
                "type" to messageType,
                "content" to PromptInjectionFirewall.redactSecrets(content)
            )
        )

        val msg = AgentMessageEntity(
            id = UUID.randomUUID().toString(),
            fromAgent = fromAgent.name,
            toAgent = toAgent.name,
            protocol = "A2A",
            messageType = messageType,
            payload = PromptInjectionFirewall.redactSecrets(content).take(400),
            permissionChecked = true,
            allowed = true,
            supervisedByCeo = true
        )
        dao.insertAgentMessage(msg)
        return ProtocolDispatchResult(
            allowed = true,
            message = msg,
            jsonRpcEnvelope = envelope,
            reason = "A2A exchange recorded under CEO supervision."
        )
    }

    private suspend fun recordBlocked(
        from: String,
        to: String,
        protocol: String,
        msgType: String,
        payload: String,
        reason: String
    ): ProtocolDispatchResult {
        val msg = AgentMessageEntity(
            id = UUID.randomUUID().toString(),
            fromAgent = from,
            toAgent = to,
            protocol = protocol,
            messageType = msgType,
            payload = "BLOCKED: $reason | ${payload.take(180)}",
            permissionChecked = true,
            allowed = false,
            supervisedByCeo = true
        )
        dao.insertAgentMessage(msg)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = from,
                action = "${protocol}_BLOCKED",
                target = to,
                policyResult = "BLOCKED",
                details = reason
            )
        )
        return ProtocolDispatchResult(
            allowed = false,
            message = msg,
            jsonRpcEnvelope = "",
            reason = reason
        )
    }
}
