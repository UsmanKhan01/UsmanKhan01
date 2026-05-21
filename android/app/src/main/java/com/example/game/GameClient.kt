package com.example.game

import android.util.Log
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GameClient {
    private var webSocket: WebSocket? = null
    private const val SERVER_URL = "ws://10.0.2.2:8080" // Android emulator loopback to host

    fun connect(onInit: (String) -> Unit, onUpdate: (Map<String, Player>, Map<String, Bullet>) -> Unit) {
        val client = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()

        val request = Request.Builder().url(SERVER_URL).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("GameClient", "Connected to server")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val data = JSONObject(text)
                    when (data.getString("type")) {
                        "init" -> {
                            val playerId = data.getString("playerId")
                            onInit(playerId)
                        }
                        "update" -> {
                            val playersJson = data.getJSONObject("players")
                            val newPlayers = mutableMapOf<String, Player>()
                            for (key in playersJson.keys()) {
                                val p = playersJson.getJSONObject(key)
                                newPlayers[key] = Player(
                                    p.getString("id"),
                                    p.getDouble("x").toFloat(),
                                    p.getDouble("y").toFloat(),
                                    p.getString("color")
                                )
                            }

                            val bulletsJson = data.getJSONObject("bullets")
                            val newBullets = mutableMapOf<String, Bullet>()
                            for (key in bulletsJson.keys()) {
                                val b = bulletsJson.getJSONObject(key)
                                newBullets[key] = Bullet(
                                    b.getString("id"),
                                    b.getString("ownerId"),
                                    b.getDouble("x").toFloat(),
                                    b.getDouble("y").toFloat()
                                )
                            }

                            onUpdate(newPlayers, newBullets)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GameClient", "Error parsing message", e)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("GameClient", "WebSocket failure", t)
            }
        })
    }

    fun sendMove(x: Float, y: Float) {
        val msg = JSONObject().apply {
            put("type", "move")
            put("x", x.toDouble())
            put("y", y.toDouble())
        }
        webSocket?.send(msg.toString())
    }

    fun sendShoot(dx: Float, dy: Float) {
        val msg = JSONObject().apply {
            put("type", "shoot")
            put("dx", dx.toDouble())
            put("dy", dy.toDouble())
        }
        webSocket?.send(msg.toString())
    }
}
