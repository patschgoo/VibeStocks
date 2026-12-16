package com.vibestocks.app.data

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vibestocks.app.MainActivity
import com.vibestocks.app.R
import com.vibestocks.core.Bet
import com.vibestocks.core.BetKind
import com.vibestocks.core.Bets
import com.vibestocks.core.BetsFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * The Bets tab's data: bets.json.gz from the "data" release (rebuilt each weeknight after the US close),
 * saved in filesDir, plus the person's choices in SharedPreferences "bets": starred bets, hidden signal
 * kinds, the one-time "can lose more" confirmation and the two notification switches.
 */
class BetsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("bets", Context.MODE_PRIVATE)
    private val file = File(context.filesDir, "bets.json.gz")
    private val http by lazy { OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build() }

    suspend fun saved(): BetsFile? = withContext(Dispatchers.IO) {
        if (!file.exists()) null else runCatching { read(file) }.onFailure { Log.w(TAG, "bets: saved file unreadable", it) }.getOrNull()
    }

    private fun read(f: File) = Bets.decode(GZIPInputStream(f.inputStream()).bufferedReader().readText()).takeIf(Bets::readable)

    /** Downloads the list when the saved one is older than [maxAgeMs]; null when nothing newer came. */
    suspend fun download(maxAgeMs: Long = 3 * 60 * 60 * 1000L): BetsFile? = withContext(Dispatchers.IO) {
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < maxAgeMs) return@withContext null
        val tmp = File(context.filesDir, "bets.part")
        http.newCall(Request.Builder().url(URL).header("User-Agent", tx("VibeStocks-Android")).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            r.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: throw IOException("empty answer")
        }
        val parsed = read(tmp) ?: run { tmp.delete(); throw IOException("This list needs a newer app version") }
        tmp.renameTo(file)
        parsed
    }

    // ---------- choices ----------

    /** Starred bet ids ("RESULTS:MU"), each with the date it was starred for. */
    fun starred(): Set<String> = prefs.getStringSet(KEY_STARS, emptySet())!!.toSet()

    fun setStarred(id: String, on: Boolean) {
        val s = starred().toMutableSet(); if (on) s += id else s -= id
        prefs.edit().putStringSet(KEY_STARS, s).apply()
    }

    fun hiddenKinds(): Set<BetKind> = prefs.getStringSet(KEY_HIDDEN, emptySet())!!.mapNotNull(BetKind::of).toSet()

    fun setKindShown(kind: BetKind, shown: Boolean) {
        val s = hiddenKinds().map { it.name }.toMutableSet(); if (shown) s -= kind.name else s += kind.name
        prefs.edit().putStringSet(KEY_HIDDEN, s).apply()
    }

    fun gateAccepted() = prefs.getBoolean(KEY_GATE, false)
    fun acceptGate() = prefs.edit().putBoolean(KEY_GATE, true).apply()

    fun remindStarred() = prefs.getBoolean(KEY_REMIND, true)
    fun setRemindStarred(on: Boolean) = prefs.edit().putBoolean(KEY_REMIND, on).apply()
    fun morningNote() = prefs.getBoolean(KEY_MORNING, true)
    fun setMorningNote(on: Boolean) = prefs.edit().putBoolean(KEY_MORNING, on).apply()

    fun permissionAsked() = prefs.getBoolean(KEY_ASKED, false)
    fun setPermissionAsked() = prefs.edit().putBoolean(KEY_ASKED, true).apply()

    /** Strong bets already told about, so the morning note only names new ones. */
    fun announced(): Set<String> = prefs.getStringSet(KEY_ANNOUNCED, emptySet())!!.toSet()
    fun setAnnounced(ids: Set<String>) = prefs.edit().putStringSet(KEY_ANNOUNCED, ids).apply()
    fun reminded(): Set<String> = prefs.getStringSet(KEY_REMINDED, emptySet())!!.toSet()
    fun setReminded(ids: Set<String>) = prefs.edit().putStringSet(KEY_REMINDED, ids).apply()

    companion object {
        const val TAG = "VibeStocks"
        const val URL = "https://github.com/patschgoo/VibeStocks/releases/download/data/bets.json.gz"
        private const val KEY_STARS = "stars"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_GATE = "gate"
        private const val KEY_REMIND = "remind"
        private const val KEY_MORNING = "morning"
        private const val KEY_ASKED = "asked"
        private const val KEY_ANNOUNCED = "announced"
        private const val KEY_REMINDED = "reminded"
    }
}

/**
 * Once a morning (around 06:30, after the list built the evening before): a reminder the day before a
 * starred bet's date, and a note when a new strong bet (strength 4–5) shows up. Only while at least one
 * of the two switches is on.
 */
class BetsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = BetsStore(ctx)
        if (!store.remindStarred() && !store.morningNote()) { BetsWork.cancel(ctx); return Result.success() }
        runCatching { store.download(maxAgeMs = 60 * 60 * 1000L) }.onFailure { Log.w(BetsStore.TAG, "bets: download failed", it) }
        val file = store.saved() ?: return Result.success()
        BetsWork.notify(ctx, store, file, LocalDate.now().toEpochDay())
        return Result.success()
    }
}

object BetsWork {
    private const val DAILY = "bets-daily"
    private const val CHANNEL = "bets"
    private val AT: LocalTime = LocalTime.of(6, 30)

    fun ensureDaily(context: Context) {
        val store = BetsStore(context)
        if (!store.remindStarred() && !store.morningNote()) return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(AT)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val req = PeriodicWorkRequestBuilder<BetsWorker>(24, TimeUnit.HOURS, 2, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(DAILY)

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** What the morning run would say, as (id, title, text); pure enough to reason about. */
    fun messages(file: BetsFile, today: Long, starred: Set<String>, remind: Boolean, morning: Boolean, reminded: Set<String>, announced: Set<String>): List<Triple<String, String, String>> {
        val out = ArrayList<Triple<String, String, String>>()
        if (remind) for (b in file.bets) {
            val d = b.date ?: continue
            if (b.id !in starred || d != today + 1) continue
            val key = "${b.id}@${d}"; if (key in reminded) continue
            out += Triple(key, txf("★ {0}: {1} tomorrow", b.name, (b.dateLabel ?: tx("big day")).lowercase()), txf("Your starred bet. {0}", b.whyBold))
        }
        if (morning) {
            val fresh = file.bets.filter { it.strength >= 4 && it.id !in announced }
            if (fresh.isNotEmpty()) {
                val first = fresh.maxBy { it.strength }
                val more = if (fresh.size > 1) txf(" and {0} more", fresh.size - 1) else ""
                out += Triple("new", txf("New strong bet: {0}{1}", first.name, more),
                    txf("{0}, strength {1} of 5. {2}.", first.betKind?.title ?: first.kind, first.strength, Bets.maxLoss(first.side)))
            }
        }
        return out
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun notify(context: Context, store: BetsStore, file: BetsFile, today: Long) {
        val msgs = messages(file, today, store.starred(), store.remindStarred(), store.morningNote(), store.reminded(), store.announced())
        // Remember what was seen, even when notifications are blocked, so they don't pile up later.
        store.setAnnounced(file.bets.filter { it.strength >= 4 }.map { it.id }.toSet())
        store.setReminded(store.reminded() + msgs.filter { it.first != "new" }.map { it.first })
        if (msgs.isEmpty() || !canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tx("Bets"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = tx("Reminders for starred bets and new strong bets")
        })
        val open = PendingIntent.getActivity(context, 7, Intent(context, MainActivity::class.java).putExtra("tab", "BETS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        msgs.forEachIndexed { i, (_, title, text) ->
            val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build()
            runCatching { NotificationManagerCompat.from(context).notify(900 + i, n) }
        }
    }
}
