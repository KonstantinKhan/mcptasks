package com.khan366kos

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.Application
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.mcp
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlinx.serialization.encodeToString

@Serializable
data class Task(
    val id: Int,
    val title: String,
    val description: String,
    val performer: String,
    val priority: String
)

private val httpClient = HttpClient(CIO) {
    install(ContentNegotiation) {
        json()
    }
}

fun configureServer(): Server {
    val server = Server(
        serverInfo = Implementation(
            name = "TasksServer",
            version = "0.0.1",
        ), options = ServerOptions(
            capabilities = ServerCapabilities(
                tools = ServerCapabilities.Tools(listChanged = true),
            )
        )
    )

    server.addTool(
        name = "get_task_with_priority", description = """
            Get all tasks with a given priority
            """.trimIndent(), inputSchema = ToolSchema(
        properties = buildJsonObject {
            put("priority", buildJsonObject {
                put("type", "string")
                put("description", "Task priority level to filter by (e.g., HIGH, MEDIUM, LOW)")
            })
        })) { request ->
        try {
            // Extract priority parameter from request
            val priorityParam = request.params.arguments?.get("priority") as? JsonPrimitive
            val priority = priorityParam?.content

            println("Priority: $priority")

            // If priority is not provided or empty, return empty list
            if (priority.isNullOrBlank()) {
                return@addTool CallToolResult(
                    content = listOf(
                        TextContent(
                            text = "[]"
                        )
                    )
                )
            }

            // Make HTTP GET request to fetch tasks
            val response: List<Task> = httpClient.get("http://localhost:8089/tasks").body()

            // Filter tasks by priority (case-insensitive)
            val filteredTasks = response.filter { task ->
                task.priority.equals(priority, ignoreCase = true)
            }

            // Serialize filtered tasks to JSON string
            val jsonResponse = Json.encodeToString(filteredTasks)

            println("Response: $jsonResponse")

            CallToolResult(
                content = listOf(
                    TextContent(
                        text = jsonResponse
                    )
                )
            )
        } catch (e: Exception) {
            // Handle errors and return error message
            CallToolResult(
                content = listOf(
                    TextContent(
                        text = "Error fetching tasks: ${e.message}"
                    )
                )
            )
        }
    }

    return server
}

fun Application.configureMcpServer() {
    mcp {
        return@mcp configureServer()
    }
}