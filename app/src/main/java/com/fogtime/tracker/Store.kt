package com.fogtime.tracker

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Занятие: «Учёба», «Код»… */
data class Act(val id: String, val name: String, val color: Long)

/** Один отрезок времени. end == null — таймер идёт сейчас. */
data class Session(val id: String, val actId: String, val start: Long, val end: Long?)

/**
 * Все данные приложения. Хранятся в одном JSON-файле в памяти телефона.
 * Списки — состояние Compose, поэтому экраны обновляются сами.
 */
object Store {
    val activities = mutableStateListOf<Act>()
    val sessions = mutableStateListOf<Session>()
    private var file: File? = null

    /** Отрезки короче этого считаем случайным нажатием и не сохраняем. */
    private const val MIN_SESSION_MS = 5_000L

    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "data.json")
        file = f
        if (f.exists()) {
            try {
                load(f.readText())
            } catch (e: Exception) {
                seed()
            }
        } else {
            seed()
            save()
        }
    }

    fun running(): Session? = sessions.lastOrNull { it.end == null }

    fun act(id: String): Act? = activities.firstOrNull { it.id == id }

    /** Нажатие на занятие: запускает его, переключает на него или останавливает, если оно уже идёт. */
    fun toggle(ctx: Context, actId: String, sync: Boolean = true) {
        val now = System.currentTimeMillis()
        val cur = running()
        if (cur != null) closeRunning(now)
        if (cur?.actId != actId) {
            sessions.add(Session(newId(), actId, now, null))
        }
        save()
        if (sync) TimerService.sync(ctx)
    }

    fun stop(ctx: Context, sync: Boolean = true) {
        if (running() != null) {
            closeRunning(System.currentTimeMillis())
            save()
        }
        if (sync) TimerService.sync(ctx)
    }

    fun addActivity(name: String, color: Long) {
        activities.add(Act(newId(), name, color))
        save()
    }

    fun deleteActivity(ctx: Context, id: String) {
        val wasRunning = running()?.actId == id
        activities.removeAll { it.id == id }
        sessions.removeAll { it.actId == id }
        save()
        if (wasRunning) TimerService.sync(ctx)
    }

    /** Сколько времени занятие шло в промежутке [from, to). */
    fun totalFor(actId: String, from: Long, to: Long, now: Long): Long =
        sessions.filter { it.actId == actId }.sumOf { overlap(it, from, to, now) }

    /** Сколько времени вообще отмечено в промежутке [from, to). */
    fun trackedBetween(from: Long, to: Long, now: Long): Long =
        sessions.filter { act(it.actId) != null }.sumOf { overlap(it, from, to, now) }

    /** Последние занятия, на которые переключались (кроме текущего) — для кнопок в уведомлении. */
    fun recentOthers(exceptId: String, count: Int): List<Act> {
        val ids = LinkedHashSet<String>()
        for (s in sessions.asReversed()) {
            if (s.actId != exceptId && act(s.actId) != null) ids.add(s.actId)
            if (ids.size >= count) break
        }
        for (a in activities) {
            if (ids.size >= count) break
            if (a.id != exceptId) ids.add(a.id)
        }
        return ids.mapNotNull { act(it) }.take(count)
    }

    private fun closeRunning(now: Long) {
        val i = sessions.indexOfLast { it.end == null }
        if (i < 0) return
        val s = sessions[i]
        if (now - s.start < MIN_SESSION_MS) sessions.removeAt(i) else sessions[i] = s.copy(end = now)
    }

    private fun seed() {
        activities.clear()
        sessions.clear()
        listOf(
            "Учёба" to 0xFFE8C9A0,
            "Код" to 0xFFF2B66B,
            "osu!" to 0xFFD97757,
            "YouTube" to 0xFFC98BA0,
            "Отдых" to 0xFF8FB08A,
            "Дорога" to 0xFF8DA4C8,
            "Еда" to 0xFFD9C36A,
            "Сон" to 0xFF8E8AAE,
        ).forEach { (n, c) -> activities.add(Act(newId(), n, c)) }
    }

    private fun load(text: String) {
        val o = JSONObject(text)
        val acts = o.getJSONArray("activities")
        val ss = o.getJSONArray("sessions")
        activities.clear()
        sessions.clear()
        for (i in 0 until acts.length()) {
            val j = acts.getJSONObject(i)
            activities.add(Act(j.getString("id"), j.getString("name"), j.getLong("color")))
        }
        for (i in 0 until ss.length()) {
            val j = ss.getJSONObject(i)
            val e = j.getLong("e")
            sessions.add(Session(j.getString("id"), j.getString("a"), j.getLong("s"), if (e < 0) null else e))
        }
    }

    private fun save() {
        val f = file ?: return
        val acts = JSONArray()
        activities.forEach {
            acts.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color))
        }
        val ss = JSONArray()
        sessions.forEach {
            ss.put(JSONObject().put("id", it.id).put("a", it.actId).put("s", it.start).put("e", it.end ?: -1L))
        }
        val root = JSONObject().put("activities", acts).put("sessions", ss)
        val tmp = File(f.parentFile, "data.json.tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(f)) {
            f.writeText(root.toString())
            tmp.delete()
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
