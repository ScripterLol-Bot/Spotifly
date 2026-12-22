/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.remoteapi

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

const val DEFAULT_REMOTE_API_PORT = 8765
const val REMOTE_API_BASE_PATH = "/api/v1"
const val REMOTE_API_MCP_PATH = "/mcp"
const val REMOTE_API_MAX_BODY_BYTES = 4 * 1024 * 1024

class ApiRequest(
    val method: String,
    val path: String,
    val fromLoopback: Boolean,
    val hasOrigin: Boolean,
    val authorization: String?,
    val mcpProtocolVersion: String? = null,
    val readBody: suspend () -> String?,
)

class ApiResponse(
    val status: Int,
    val body: String? = null,
)

class RemoteApiService(
    private val api: ApiOperations,
    private val clients: ApiClientStore,
    private val mcp: McpAdapter,
    private val allowNetwork: () -> Boolean,
    private val mcpEnabled: () -> Boolean,
) {
    suspend fun handle(request: ApiRequest): ApiResponse {
        if (request.hasOrigin) return ApiResponse(FORBIDDEN)
        if (!request.fromLoopback && !allowNetwork()) return ApiResponse(FORBIDDEN)
        if (clients.authenticate(request.authorization) == null) return ApiResponse(UNAUTHORIZED)
        val path = request.path.substringBefore('?').trimEnd('/')
        return when {
            path == REMOTE_API_MCP_PATH -> {
                if (mcpEnabled()) handleMcp(request) else ApiResponse(NOT_FOUND)
            }

            path == "$REMOTE_API_BASE_PATH/operations" -> {
                if (request.method == "GET") operationList() else ApiResponse(METHOD_NOT_ALLOWED)
            }

            path.startsWith("$REMOTE_API_BASE_PATH/") -> {
                if (request.method == "POST") {
                    handleOperation(path.removePrefix("$REMOTE_API_BASE_PATH/"), request)
                } else {
                    ApiResponse(METHOD_NOT_ALLOWED)
                }
            }

            else -> {
                ApiResponse(NOT_FOUND)
            }
        }
    }

    private suspend fun handleMcp(request: ApiRequest): ApiResponse {
        if (request.method != "POST") return ApiResponse(METHOD_NOT_ALLOWED)
        if (request.mcpProtocolVersion != null && request.mcpProtocolVersion !in McpAdapter.SUPPORTED_PROTOCOL_VERSIONS) {
            return ApiResponse(BAD_REQUEST)
        }
        val body = request.readBody() ?: return ApiResponse(PAYLOAD_TOO_LARGE)
        val response = mcp.handle(body) ?: return ApiResponse(ACCEPTED)
        return ApiResponse(OK, response)
    }

    private suspend fun handleOperation(
        name: String,
        request: ApiRequest,
    ): ApiResponse {
        val body = request.readBody() ?: return ApiResponse(PAYLOAD_TOO_LARGE)
        val arguments =
            if (body.isBlank()) {
                JsonObject(emptyMap())
            } else {
                runCatching { Json.parseToJsonElement(body) }.getOrNull() as? JsonObject
                    ?: return error(BAD_REQUEST, "The request body must be a JSON object.")
            }
        return when (val outcome = api.call(name, arguments)) {
            is ApiCallResult.Success -> ApiResponse(OK, outcome.value.toString())
            is ApiCallResult.Rejected -> ApiResponse(BAD_REQUEST, errorJson(outcome.message, outcome.details).toString())
            ApiCallResult.UnknownOperation -> error(NOT_FOUND, "Unknown operation: $name")
            ApiCallResult.Failed -> error(INTERNAL_ERROR, API_INTERNAL_ERROR_MESSAGE)
        }
    }

    private fun operationList(): ApiResponse {
        val operations: JsonElement =
            buildJsonArray {
                api.list.forEach { operation ->
                    add(
                        buildJsonObject {
                            put("name", operation.name)
                            put("description", operation.description)
                            put("input_schema", operation.inputSchema)
                        },
                    )
                }
            }
        return ApiResponse(OK, operations.toString())
    }

    private fun error(
        status: Int,
        message: String,
    ) = ApiResponse(status, errorJson(message, null).toString())

    private companion object {
        const val OK = 200
        const val ACCEPTED = 202
        const val BAD_REQUEST = 400
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val METHOD_NOT_ALLOWED = 405
        const val PAYLOAD_TOO_LARGE = 413
        const val INTERNAL_ERROR = 500
    }
}
