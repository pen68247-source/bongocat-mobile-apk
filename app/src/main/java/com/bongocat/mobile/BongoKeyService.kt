package com.bongocat.mobile

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class BongoKeyService : AccessibilityService() {

    private val netExecutor = Executors.newSingleThreadExecutor()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Não lemos conteúdo de tela
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        netExecutor.shutdownNow()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val mapped = mapKeyCode(event.keyCode) ?: return false
        val action = when (event.action) {
            KeyEvent.ACTION_DOWN -> "down"
            KeyEvent.ACTION_UP -> "up"
            else -> return false
        }

        // 1) Resposta instantânea no overlay nativo da tela (sem lag, sem WebView)
        if (BongoOverlayService.isRunning()) {
            BongoOverlayService.onKeyEvent(action, mapped)
        }

        // 2) Atualiza o WebView se o app estiver aberto
        MainActivity.dispatchKeyEvent(action, mapped)

        // 3) Envia direto pro servidor Render em segundo plano (funciona dentro do PRISM Live Studio!)
        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        val room = prefs.getString("room_code", "") ?: ""
        if (room.isNotEmpty()) {
            val type = if (action == "down") "key_down" else "key_up"
            sendEventToServer(room, type, mapped)
        }

        // Retorna false para NÃO bloquear a tecla no jogo!
        return false
    }

    private fun sendEventToServer(room: String, type: String, key: String) {
        netExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://bongocat-mobile-servidor.onrender.com/api/event")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2000
                    readTimeout = 2000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val json = "{\"room\":\"$room\",\"type\":\"$type\",\"key\":\"$key\"}"
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(json) }
                conn.responseCode // dispara requisição
            } catch (_: Exception) {
                // Ignora erro de rede temporário para não travar o serviço
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun mapKeyCode(code: Int): String? = when (code) {
        KeyEvent.KEYCODE_A -> "A"
        KeyEvent.KEYCODE_B -> "B"
        KeyEvent.KEYCODE_C -> "C"
        KeyEvent.KEYCODE_D -> "D"
        KeyEvent.KEYCODE_E -> "E"
        KeyEvent.KEYCODE_F -> "F"
        KeyEvent.KEYCODE_G -> "G"
        KeyEvent.KEYCODE_H -> "H"
        KeyEvent.KEYCODE_I -> "I"
        KeyEvent.KEYCODE_J -> "J"
        KeyEvent.KEYCODE_K -> "K"
        KeyEvent.KEYCODE_L -> "L"
        KeyEvent.KEYCODE_M -> "M"
        KeyEvent.KEYCODE_N -> "N"
        KeyEvent.KEYCODE_O -> "O"
        KeyEvent.KEYCODE_P -> "P"
        KeyEvent.KEYCODE_Q -> "Q"
        KeyEvent.KEYCODE_R -> "R"
        KeyEvent.KEYCODE_S -> "S"
        KeyEvent.KEYCODE_T -> "T"
        KeyEvent.KEYCODE_U -> "U"
        KeyEvent.KEYCODE_V -> "V"
        KeyEvent.KEYCODE_W -> "W"
        KeyEvent.KEYCODE_X -> "X"
        KeyEvent.KEYCODE_Y -> "Y"
        KeyEvent.KEYCODE_Z -> "Z"
        KeyEvent.KEYCODE_0 -> "0"
        KeyEvent.KEYCODE_1 -> "1"
        KeyEvent.KEYCODE_2 -> "2"
        KeyEvent.KEYCODE_3 -> "3"
        KeyEvent.KEYCODE_4 -> "4"
        KeyEvent.KEYCODE_5 -> "5"
        KeyEvent.KEYCODE_6 -> "6"
        KeyEvent.KEYCODE_7 -> "7"
        KeyEvent.KEYCODE_8 -> "8"
        KeyEvent.KEYCODE_9 -> "9"
        KeyEvent.KEYCODE_SPACE -> "SPACE"
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTRL"
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> "ALT"
        KeyEvent.KEYCODE_TAB -> "TAB"
        KeyEvent.KEYCODE_ENTER -> "ENTER"
        KeyEvent.KEYCODE_ESCAPE -> "ESC"
        KeyEvent.KEYCODE_CAPS_LOCK -> "CAPS"
        KeyEvent.KEYCODE_DEL -> "BACKSPACE"
        KeyEvent.KEYCODE_FORWARD_DEL -> "DELETE"
        KeyEvent.KEYCODE_DPAD_UP -> "UP"
        KeyEvent.KEYCODE_DPAD_DOWN -> "DOWN"
        KeyEvent.KEYCODE_DPAD_LEFT -> "LEFT"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "RIGHT"
        KeyEvent.KEYCODE_GRAVE -> "BACKQUOTE"
        KeyEvent.KEYCODE_SLASH -> "SLASH"
        else -> null
    }
}
