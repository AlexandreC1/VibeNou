package com.vibenou.core.server

import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.needsCode
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
private data class Heard(val chat: String? = null, val open: Boolean = false, val again: Boolean = false)

class Live(private val http: HttpClient, base: String, private val vault: SessionVault) {
    private val address = base.replaceFirst("http", "ws") + "/v1/live"

    var connected = false
        private set

    suspend fun listen(heard: suspend (String?) -> Unit) {
        var tries = 0
        while (true) {
            val session = vault.read()
            if (session != null && !session.needsCode) {
                try {
                    http.webSocket(address, { bearerAuth(session.token) }) {
                        for (frame in incoming) {
                            val said = (frame as? Frame.Text)?.let { json.decodeFromString<Heard>(it.readText()) } ?: continue
                            if (said.open) {
                                connected = true
                                if (tries > 0) heard(null)
                                tries = 0
                            } else {
                                heard(said.chat)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    connected = false
                } finally {
                    connected = false
                }
            }
            tries++
            delay(minOf(60_000L, 2_000L shl minOf(tries, 5)) + Random.nextLong(2_000))
        }
    }
}
