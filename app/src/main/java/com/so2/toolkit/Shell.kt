package com.so2.toolkit

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/** Выполнение shell-команд с правами adb (shell uid) через Shizuku. */
object Shell {

    data class Result(val code: Int, val out: String, val err: String) {
        val ok: Boolean get() = code == 0
    }

    fun ready(): Boolean = try {
        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }

    /** Вызывать только из фонового потока. */
    fun exec(cmd: String): Result {
        return try {
            // В Shizuku API 13+ newProcess приватный — вызываем через reflection.
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            val code = p.waitFor()
            Result(code, out.trim(), err.trim())
        } catch (t: Throwable) {
            Result(-1, "", t.cause?.message ?: t.message ?: t.toString())
        }
    }
}
