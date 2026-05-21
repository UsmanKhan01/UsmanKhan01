package com.example.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var playing = false
    private var gameThread: Thread? = null
    private var surfaceHolder: SurfaceHolder = holder
    private var canvas: Canvas? = null

    // Paint objects
    private val backgroundPaint = Paint().apply { color = Color.DKGRAY }
    private val playerPaint = Paint().apply { color = Color.CYAN }
    private val enemyPaint = Paint().apply { color = Color.RED }
    private val bulletPaint = Paint().apply { color = Color.YELLOW }

    // Game state
    private val players = mutableMapOf<String, Player>()
    private val bullets = mutableMapOf<String, Bullet>()
    private var myPlayerId: String? = null

    private var touchX = 0f
    private var touchY = 0f

    init {
        surfaceHolder.addCallback(this)
        GameClient.connect(
            onInit = { id ->
                myPlayerId = id
            },
            onUpdate = { newPlayers, newBullets ->
                synchronized(players) {
                    players.clear()
                    players.putAll(newPlayers)
                }
                synchronized(bullets) {
                    bullets.clear()
                    bullets.putAll(newBullets)
                }
            }
        )
    }

    override fun run() {
        while (playing) {
            update()
            draw()
            control()
        }
    }

    private fun update() {
        myPlayerId?.let { id ->
            val me = players[id]
            if (me != null && touchX != 0f && touchY != 0f) {
                // Move towards touch
                val dx = touchX - me.x
                val dy = touchY - me.y
                val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (dist > 10) {
                    me.x += (dx / dist) * 10f
                    me.y += (dy / dist) * 10f
                    GameClient.sendMove(me.x, me.y)
                }
            }
        }
    }

    private fun draw() {
        if (surfaceHolder.surface.isValid) {
            canvas = surfaceHolder.lockCanvas()
            canvas?.let { c ->
                c.drawPaint(backgroundPaint)

                // Draw players
                synchronized(players) {
                    for (player in players.values) {
                        val paint = if (player.id == myPlayerId) playerPaint else enemyPaint
                        c.drawCircle(player.x, player.y, 50f, paint)
                    }
                }

                // Draw bullets
                synchronized(bullets) {
                    for (bullet in bullets.values) {
                        c.drawCircle(bullet.x, bullet.y, 10f, bulletPaint)
                    }
                }

                surfaceHolder.unlockCanvasAndPost(c)
            }
        }
    }

    private fun control() {
        try {
            Thread.sleep(17) // ~60 FPS
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
    }

    fun pause() {
        playing = false
        try {
            gameThread?.join()
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
    }

    fun resume() {
        playing = true
        gameThread = Thread(this)
        gameThread?.start()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action and MotionEvent.ACTION_MASK) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touchX = event.x
                touchY = event.y
            }
            MotionEvent.ACTION_UP -> {
                // Shoot towards touch
                myPlayerId?.let { id ->
                    val me = players[id]
                    if (me != null) {
                        val dx = event.x - me.x
                        val dy = event.y - me.y
                        val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                        if (dist > 0) {
                            GameClient.sendShoot(dx / dist, dy / dist)
                        }
                    }
                }
                touchX = 0f
                touchY = 0f
            }
        }
        return true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) {}
}

data class Player(val id: String, var x: Float, var y: Float, val color: String)
data class Bullet(val id: String, val ownerId: String, var x: Float, var y: Float)
