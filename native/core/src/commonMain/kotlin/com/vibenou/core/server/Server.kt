package com.vibenou.core.server

import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.me.Kept
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class Refusal(val status: Int, val reason: String) : Exception("refused $status $reason")

internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

class Server(
    private val http: HttpClient,
    private val base: String,
    private val vault: SessionVault,
    private val signedOut: () -> Unit = {},
) {
    suspend fun <T> run(block: suspend Desk.() -> T): Kept<T> {
        val session = vault.read() ?: return Kept.No(offline = false)
        return with(session, block)
    }

    suspend fun <T> with(session: Session?, block: suspend Desk.() -> T): Kept<T> = try {
        Kept.Yes(Desk(session).block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Kept.No(offline = true)
    } catch (e: Refusal) {
        if (e.status == 401 && e.reason == "out" && session != null && vault.read()?.token == session.token) signedOut()
        Kept.No(offline = false, refused = e.status in listOf(403, 404, 409) && e.reason != "step", reason = e.reason)
    } catch (e: Exception) {
        Kept.No(offline = false)
    }

    suspend fun bytes(link: String): ByteArray {
        val answer = http.get(link)
        if (!answer.status.isSuccess()) throw Refusal(answer.status.value, "photo")
        return answer.body()
    }

    inner class Desk(val session: Session?) {
        suspend fun get(path: String) = ask(HttpMethod.Get, path)
        suspend fun delete(path: String) = ask(HttpMethod.Delete, path)
        suspend fun put(path: String, body: String? = null) = ask(HttpMethod.Put, path, body)
        suspend fun post(path: String, body: String? = null) = ask(HttpMethod.Post, path, body)
        suspend fun upload(path: String, bytes: ByteArray) = ask(HttpMethod.Put, path, bytes)

        internal suspend inline fun <reified T> read(path: String): T = json.decodeFromString(get(path))

        private suspend fun ask(how: HttpMethod, path: String, body: Any? = null): String {
            val answer = http.request("$base/v1$path") {
                method = how
                session?.let { bearerAuth(it.token) }
                if (body != null) {
                    contentType(if (body is ByteArray) ContentType.Application.OctetStream else ContentType.Application.Json)
                    setBody(body)
                }
            }
            val text = answer.bodyAsText()
            if (answer.status.isSuccess()) return text
            throw Refusal(answer.status.value, runCatching { Json.parseToJsonElement(text).jsonObject.word("reason") }.getOrNull().orEmpty())
        }
    }
}

internal fun JsonObject.word(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull

internal inline fun <reified T> encode(value: T): String = json.encodeToString(value)
