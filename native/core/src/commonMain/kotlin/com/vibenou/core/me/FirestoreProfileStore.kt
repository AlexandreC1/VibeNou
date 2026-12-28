package com.vibenou.core.me

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class FirestoreProfileStore(
    private val http: HttpClient,
    private val auth: AuthGateway,
    private val vault: SessionVault,
    private val project: String,
    private val language: () -> String,
    private val baseUrl: String = "https://firestore.googleapis.com/v1",
) : ProfileStore {
    private val root = "projects/$project/databases/(default)/documents"

    override suspend fun load(userId: String): Kept<MyProfile?> = guarded { token ->
        val card = read("profiles/$userId", token) ?: return@guarded null
        val account = read("users/$userId", token).orEmpty()
        MyProfile(
            name = card.text("name"),
            age = card["age"]?.jsonObject?.get("integerValue")?.jsonPrimitive?.content?.toIntOrNull(),
            from = card.text("from"),
            livesIn = card.text("livesIn"),
            gender = Gender.entries.firstOrNull { it.stored == account.text("gender") },
            seeking = Seeking.entries.firstOrNull { it.stored == account.text("preferredGender").ifEmpty { null } },
            interests = card.items("interests").mapNotNull { item ->
                Interest.entries.firstOrNull { it.name == item["stringValue"]?.jsonPrimitive?.content }
            }.toSet(),
            words = card.items("moments").mapNotNull { item ->
                val fields = item["mapValue"]?.jsonObject?.get("fields")?.jsonObject ?: return@mapNotNull null
                val prompt = PromptId.entries.firstOrNull { it.name == fields.text("prompt") } ?: return@mapNotNull null
                prompt to fields.text("answer")
            }.toMap(),
            photoChoice = if (card["photoHidden"]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.content == "false") {
                PhotoChoice.Shown
            } else {
                PhotoChoice.Hidden
            },
        )
    }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun photo(userId: String): Kept<ByteArray?> = guarded { token ->
        read("profiles/$userId/photo/current", token)
            ?.get("image")?.jsonObject?.get("bytesValue")?.jsonPrimitive?.content
            ?.let { Base64.decode(it) }
    }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit> =
        guarded { token ->
            val account = buildMap {
                put("name", text(profile.name))
                put("age", number(profile.age ?: 0))
                put("gender", profile.gender?.let { text(it.stored) } ?: nothing)
                put("preferredGender", profile.seeking?.stored?.let { text(it) } ?: nothing)
                put("interests", list(profile.interests.map { text(it.name) }))
                put("preferredLanguage", text(language()))
                if (isNew) {
                    put("uid", text(userId))
                    put("email", text(email))
                    put("bio", text(""))
                }
            }
            val card = mapOf(
                "name" to text(profile.name),
                "age" to number(profile.age ?: 0),
                "from" to text(profile.from),
                "livesIn" to text(profile.livesIn),
                "interests" to list(profile.interests.map { text(it.name) }),
                "moments" to list(
                    profile.words.map { (prompt, answer) -> map(mapOf("prompt" to text(prompt.name), "answer" to text(answer))) },
                ),
                "photoHidden" to value("booleanValue", JsonPrimitive(profile.photoChoice == PhotoChoice.Hidden)),
            )
            val writes = buildList {
                add(write("users/$userId", account, if (isNew) listOf("createdAt", "lastActive") else listOf("lastActive"), merge = !isNew))
                add(write("profiles/$userId", card, listOf("updatedAt")))
                if (photo != null) {
                    val images = mapOf(
                        "image" to value("bytesValue", JsonPrimitive(Base64.encode(photo.card))),
                        "small" to value("bytesValue", JsonPrimitive(Base64.encode(photo.small))),
                    )
                    add(write("profiles/$userId/photo/current", images, listOf("updatedAt")))
                }
            }
            val response = http.post("$baseUrl/$root:commit") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("writes", JsonArray(writes)) }.toString())
            }
            if (!response.status.isSuccess()) error("refused ${response.status.value}")
        }

    private suspend fun read(path: String, token: String): JsonObject? {
        val response = http.get("$baseUrl/$root/$path") { bearerAuth(token) }
        if (response.status == HttpStatusCode.NotFound) return null
        if (!response.status.isSuccess()) error("refused ${response.status.value}")
        return Json.parseToJsonElement(response.bodyAsText()).jsonObject["fields"]?.jsonObject ?: JsonObject(emptyMap())
    }

    private suspend fun <T> guarded(block: suspend (String) -> T): Kept<T> = try {
        val session = vault.read()
        when (val renewed = session?.let { auth.renew(it) }) {
            null -> Kept.No(offline = false)
            is AuthResult.Failure -> Kept.No(offline = renewed.problem == AuthProblem.Offline)
            is AuthResult.Success -> {
                vault.write(renewed.session)
                Kept.Yes(block(renewed.session.idToken))
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Kept.No(offline = true)
    } catch (e: Exception) {
        Kept.No(offline = false)
    }

    private fun write(path: String, fields: Map<String, JsonElement>, stamps: List<String>, merge: Boolean = false) =
        buildJsonObject {
            put("update", buildJsonObject {
                put("name", "$root/$path")
                put("fields", JsonObject(fields))
            })
            if (merge) {
                put("updateMask", buildJsonObject { put("fieldPaths", JsonArray(fields.keys.map(::JsonPrimitive))) })
            }
            put("updateTransforms", JsonArray(stamps.map { stamp ->
                buildJsonObject {
                    put("fieldPath", stamp)
                    put("setToServerValue", "REQUEST_TIME")
                }
            }))
        }

    private fun value(kind: String, content: JsonElement) = JsonObject(mapOf(kind to content))
    private fun text(content: String) = value("stringValue", JsonPrimitive(content))
    private fun number(content: Int) = value("integerValue", JsonPrimitive(content.toString()))
    private fun list(content: List<JsonElement>) = value("arrayValue", JsonObject(mapOf("values" to JsonArray(content))))
    private fun map(content: Map<String, JsonElement>) = value("mapValue", JsonObject(mapOf("fields" to JsonObject(content))))
    private val nothing = value("nullValue", JsonNull)

    private fun JsonObject?.orEmpty() = this ?: JsonObject(emptyMap())
    private fun JsonObject.text(name: String) = get(name)?.jsonObject?.get("stringValue")?.jsonPrimitive?.content.orEmpty()
    private fun JsonObject.items(name: String): List<JsonObject> =
        get(name)?.jsonObject?.get("arrayValue")?.jsonObject?.get("values")?.jsonArray?.map { it.jsonObject }.orEmpty()
}
