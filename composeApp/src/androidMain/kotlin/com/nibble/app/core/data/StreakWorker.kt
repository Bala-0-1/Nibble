package com.nibble.app.core.data

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.nibble.app.core.domain.Nudger
import com.nibble.app.core.domain.Time
import com.nibble.app.core.domain.Wit
import com.nibble.app.core.text.resolveText
import kotlinx.coroutines.runBlocking

/**
 * The streak-warning surface (§9). Reads persisted state (shared Room instance, so the
 * worker and the app never race on the file), enforces the nagging budget (≤2/day, quiet
 * hours, suppressed if read today), picks an escalating dry line, and posts it.
 */
class StreakWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val app = applicationContext
        val persistence = AndroidPersistence(app)
        val state = runBlocking { runCatching { persistence.load() }.getOrNull() }
            ?: return Result.success()
        if (!state.onboarded) return Result.success()

        val hour = Time.hour()
        val todayEpoch = Time.dayKey()
        val nudgesToday = if (state.nudgeDayEpoch == todayEpoch) state.nudgesToday else 0
        if (!Nudger.mayNudge(hour, nudgesToday, state.sessions)) return Result.success()

        val days = Nudger.daysDormant(state.sessions)
        val idx = (state.wittyRotation["nudge"] ?: -1) + 1
        val text = runBlocking { Wit.nudge(days, idx).resolveText(state.voice, idx) }
        val bookId = state.positions.maxByOrNull { it.value.updatedAt }?.key ?: "jekyll"

        Notifier.postStreakNudge(app, bookId, text)

        val updated = state.copy(
            wittyRotation = state.wittyRotation + ("nudge" to idx),
            nudgesToday = nudgesToday + 1,
            nudgeDayEpoch = todayEpoch,
            lastNudgeMillis = Time.nowMillis(),
        )
        runBlocking { runCatching { persistence.save(updated) } }
        return Result.success()
    }
}
