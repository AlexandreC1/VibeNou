package com.vibenou.core.firebase

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.me.Kept
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class Refusal(val status: Int) : Exception("refused $status")

class Document(val id: String, val fields: JsonObject)

class Firestore(
    private val http: HttpClient,
    private val auth: AuthGateway,
    private val vault: SessionVault,
    project: String,
    private val baseUrl: String = "https://firestore.googleapis.com/v1",
    private val callUrl: String = "https://us-central1-$project.cloudfunctions.net",
) {
    private val root = "projects/$project/databases/(default)/documents"
    private val renewing = Mutex()
    private var renewed: Pair<String, TimeMark>? = null

    suspend fun <T> run(block: suspend Desk.() -> T): Kept<T> = guarded {
        val first = session(force = false)
        if (first is AuthResult.Failure) {
            Kept.No(offline = first.problem == AuthProblem.Offline)
        } else {
            val result = try {
                Desk((first as AuthResult.Success).session).block()
            } catch (e: Refusal) {
                if (e.status != 401) throw e
                val again = session(force = true) as? AuthResult.Success ?: throw e
                Desk(again.session).block()
            }
            Kept.Yes(result)
        }
    }

    suspend fun <T> with(session: Session, block: suspend Desk.() -> T): Kept<T> = guarded { Kept.Yes(Desk(session).block()) }

    private suspend fun <T> guarded(block: suspend () -> Kept<T>): Kept<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Kept.No(offline = true)
    } catch (e: Refusal) {
        Kept.No(offline = false, refused = e.status == 403)
    } catch (e: Exception) {
        Kept.No(offline = false)
    }

    private suspend fun session(force: Boolean): AuthResult = renewing.withLock {
        val kept = vault.read() ?: return AuthResult.Failure(AuthProblem.Unknown)
        val mark = renewed
        if (!force && mark != null && mark.first == kept.userId && mark.second.elapsedNow() < 50.minutes) {
            return AuthResult.Success(kept)
        }
        auth.renew(kept).also {
            if (it is AuthResult.Success) {
                vault.write(it.session)
                renewed = it.session.userId to TimeSource.Monotonic.markNow()
            }
        }
    }

    inner class Desk(private val session: Session) {
        val me: String get() = session.userId
        val email: String get() = session.email

        suspend fun find(path: String, vararg only: String): JsonObject? {
            val response = http.get("$baseUrl/$root/$path") {
                bearerAuth(session.idToken)
                only.forEach { parameter("mask.fieldPaths", it) }
            }
            if (response.status.value == 404) return null
            return read(response).jsonObject["fields"]?.jsonObject ?: JsonObject(emptyMap())
        }

        suspend fun query(parent: String, body: JsonObject): List<Document> {
            val place = if (parent.isEmpty()) root else "$root/$parent"
            val response = send("$baseUrl/$place:runQuery", buildJsonObject { put("structuredQuery", body) })
            return read(response).jsonArray.mapNotNull { row ->
                val document = row.jsonObject["document"]?.jsonObject ?: return@mapNotNull null
                Document(
                    document.getValue("name").jsonPrimitive.content.substringAfterLast('/'),
                    document["fields"]?.jsonObject ?: JsonObject(emptyMap()),
                )
            }
        }

        suspend fun commit(vararg writes: JsonObject) = commit(writes.toList())

        suspend fun commit(writes: List<JsonObject>) {
            read(send("$baseUrl/$root:commit", buildJsonObject { put("writes", JsonArray(writes)) }))
        }

        suspend fun call(name: String, data: JsonObject = JsonObject(emptyMap())): JsonObject {
            val response = send("$callUrl/$name", buildJsonObject { put("data", data) })
            return read(response).jsonObject.getValue("result").jsonObject
        }

        private suspend fun send(url: String, body: JsonObject): HttpResponse = http.post(url) {
            bearerAuth(session.idToken)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }

        private suspend fun read(response: HttpResponse): JsonElement {
            if (!response.status.isSuccess()) throw Refusal(response.status.value)
            return Json.parseToJsonElement(response.bodyAsText())
        }
    }

    fun write(
        path: String,
        fields: Map<String, JsonElement>,
        only: List<String>? = null,
        now: List<String> = emptyList(),
        add: Map<String, Int> = emptyMap(),
        exists: Boolean? = null,
    ): JsonObject = buildJsonObject {
        put("update", buildJsonObject {
            put("name", "$root/$path")
            put("fields", JsonObject(fields))
        })
        if (only != null) put("updateMask", buildJsonObject { put("fieldPaths", JsonArray(only.map(::JsonPrimitive))) })
        val transforms = now.map { field ->
            buildJsonObject {
                put("fieldPath", field)
                put("setToServerValue", "REQUEST_TIME")
            }
        } + add.map { (field, amount) ->
            buildJsonObject {
                put("fieldPath", field)
                put("increment", number(amount))
            }
        }
        if (transforms.isNotEmpty()) put("updateTransforms", JsonArray(transforms))
        if (exists != null) put("currentDocument", buildJsonObject { put("exists", exists) })
    }

    fun remove(path: String): JsonObject = buildJsonObject { put("delete", "$root/$path") }
}
