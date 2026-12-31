package cn.focustrain.journey

import android.app.*
import android.content.*
import android.os.*
import androidx.compose.runtime.*
import java.time.LocalDate
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

class Store private constructor(val app: Application) {
    companion object {
        private var singleton: Store? = null

        @Synchronized
        fun get(context: Context) =
            singleton ?: Store(context.applicationContext as Application).also { singleton = it }
    }

    private val prefs = app.getSharedPreferences("journey", Context.MODE_PRIVATE)
    val stations =
        app.assets.open("stations.tsv").bufferedReader().useLines { rows ->
            rows.map { Station.parse(it) }.toList()
        }
    val byName = stations.associateBy { it.name }
    internal val updates = AppUpdates(app)
    val cities by lazy { CityIndex(app.assets.open("cities.tsv")) }
    val points by lazy {
        app.assets.open("points.tsv").bufferedReader().useLines { rows ->
            rows
                .map { row ->
                    val t = row.split('\t')
                    Place(t[0], t[1].toDouble(), t[2].toDouble())
                }
                .toList()
        }
    }

    internal val contextLayer by lazy { ContextLayer(app.assets) }
    internal val planner = Planner(stations) { app.assets.open("graph0.bin") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var planning by mutableStateOf(true)
        private set

    private var job: Job? = null

    val timetable by lazy { Timetable(app.assets.open("services.tsv")) }
    var services by mutableStateOf(emptyList<Train>())
        private set

    var timetableDate by mutableStateOf("")
        private set

    private fun plan(request: Route) {
        job?.cancel()
        route = Route(request.a, request.b)
        services = emptyList()
        planning = true
        job =
            scope.launch {
                try {
                    val options =
                        withContext(Dispatchers.Default) {
                            timetable.direct(request.a.name, request.b.name)
                        }
                    services = options
                    timetableDate = timetable.day
                    val selected =
                        options.firstOrNull { it.number == request.number } ?: options.firstOrNull()
                    val path =
                        if (selected == null) null
                        else
                            withContext(Dispatchers.Default) {
                                val via = selected.stops.mapNotNull(byName::get)
                                planner.via(listOf(request.a) + via + request.b)
                                    ?: planner.find(request.a, request.b)
                            }
                    route =
                        Route(
                            request.a,
                            request.b,
                            selected?.number.orEmpty(),
                            path,
                            train = selected,
                        )
                    prefs.edit().putString("number", route.number).apply()
                    TicketWidget.refresh(app, this@Store)
                } catch (e: java.io.IOException) {
                    android.util.Log.e("FocusTrain", "Unable to read rail data", e)
                } finally {
                    if (isActive) planning = false
                }
            }
    }

    private fun encode(t: Journey) =
        JSONObject().apply {
            put("a", t.route.a.name)
            put("b", t.route.b.name)
            put("number", t.route.number)
            put("scheduled", t.route.trainDuration)
            put("km", t.route.km)
            put("d", t.duration)
            put("s", t.start)
            put("p", t.pausedAt)
            put("t", t.pausedTotal)
            put("purpose", t.purpose.name)
            put("note", t.note)
            t.stoppedAt?.let { put("stopped", it) }
            t.creditDate?.let { put("date", it.toString()) }
        }

    private fun decode(j: JSONObject) =
        Journey(
            Route(
                byName.getValue(j.getString("a")),
                byName.getValue(j.getString("b")),
                j.optString("number", ""),
                scheduledDuration = j.optLong("scheduled", 0),
                // Preserve previously earned distances when upgrading from the straight-line
                // edition.
                recordedKm =
                    if (j.has("km")) j.getDouble("km")
                    else
                        byName
                            .getValue(j.getString("a"))
                            .point
                            .distance(byName.getValue(j.getString("b")).point),
            ),
            j.getLong("d"),
            j.getLong("s"),
            j.getLong("p"),
            j.getLong("t"),
            purpose = Purpose.valueOf(j.optString("purpose", "FREE")),
            stoppedAt = if (j.has("stopped")) j.getLong("stopped") else null,
            creditDate = if (j.has("date")) LocalDate.parse(j.getString("date")) else null,
            note = j.optString("note", ""),
        )

    var route by
        mutableStateOf(
            Route(
                byName.getValue(prefs.getString("a", "上海虹桥")!!),
                byName.getValue(prefs.getString("b", "杭州东")!!),
                prefs.getString("number", "").orEmpty(),
            )
        )
        private set

    var minutes by mutableIntStateOf(prefs.getInt("min", 25))
        private set

    var sound by
        mutableStateOf(
            runCatching { Sound.valueOf(prefs.getString("sound", "RAIL")!!) }
                .getOrDefault(Sound.RAIL)
        )
        private set

    var soundVolume by mutableFloatStateOf(prefs.getFloat("sound_volume", 0.85f).coerceIn(0.1f, 1f))
        private set

    var active by mutableStateOf(prefs.getString("active", null)?.let { decode(JSONObject(it)) })
        private set

    var history by
        mutableStateOf(
            JSONArray(prefs.getString("past", "[]")).let { a ->
                List(a.length()) { decode(a.getJSONObject(it)) }
            }
        )
        private set

    val notifications = app.getSystemService(NotificationManager::class.java)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    var theme by mutableStateOf(ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!))
        private set

    var purpose by mutableStateOf(Purpose.valueOf(prefs.getString("purpose", "FREE")!!))
        private set

    var goals by
        mutableStateOf(
            JSONObject(prefs.getString("goals", "{}")!!).let { obj ->
                GoalBook(
                    obj.keys().asSequence().associate { LocalDate.parse(it) to obj.getInt(it) }
                )
            }
        )
        private set

    fun setDailyGoal(minutes: Int) {
        goals = goals.set(LocalDate.now(), minutes)
        val obj = JSONObject()
        goals.changes.forEach { (day, value) -> obj.put(day.toString(), value) }
        prefs.edit().putString("goals", obj.toString()).apply()
        TicketWidget.refresh(app, this)
    }

    fun applyTheme(mode: ThemeMode) {
        theme = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun choosePurpose(value: Purpose) {
        if (active != null) return
        purpose = value
        prefs.edit().putString("purpose", value.name).apply()
    }

    @Volatile private var cachedAtlasHistory: List<Journey>? = null
    @Volatile private var cachedAtlas: TravelAtlas? = null

    internal fun cachedTravelAtlas(list: List<Journey>): TravelAtlas? =
        if (cachedAtlasHistory === list) cachedAtlas else null

    internal fun resolveTravelAtlas(list: List<Journey>): TravelAtlas {
        cachedTravelAtlas(list)?.let { return it }
        val built = buildResolvedAtlas(list)
        cachedAtlasHistory = list
        cachedAtlas = built
        return built
    }

    suspend fun suggest(origin: Station, budget: Int) =
        withContext(Dispatchers.Default) {
            timetable
                .suggestions(origin.name, budget, byName.keys)
                .asSequence()
                .filter { planner.canReach(origin, byName.getValue(it.station)) }
                .take(24)
                .toList()
        }

    private val alarm =
        PendingIntent.getBroadcast(
            app,
            0,
            Intent(app, Arrival::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
    val open =
        PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

    init {
        plan(route)
        notifications.createNotificationChannel(
            NotificationChannel("arrival", "到站提醒", NotificationManager.IMPORTANCE_DEFAULT)
        )
        notifications.createNotificationChannel(
            NotificationChannel("play", "旅途环境音", NotificationManager.IMPORTANCE_LOW)
        )
    }

    fun configure(r: Route = route, m: Int = minutes) {
        if (active != null) return
        if (r.a != route.a || r.b != route.b || r.number != route.number) plan(r)
        minutes = m
        prefs
            .edit()
            .putString("a", r.a.name)
            .putString("b", r.b.name)
            .putString("number", r.number)
            .putInt("min", m)
            .apply()
        TicketWidget.refresh(app, this)
    }

    fun choose(s: Sound) {
        sound = s
        prefs.edit().putString("sound", s.name).apply()
        sync()
    }

    fun adjustVolume(value: Float) {
        val clamped = value.coerceIn(0.1f, 1f)
        soundVolume = clamped
        Ambience.updateVolume(clamped)
        prefs.edit().putFloat("sound_volume", clamped).apply()
    }

    fun start() {
        if (
            active != null ||
                route.a == route.b ||
                route.track == null ||
                route.train == null ||
                planning
        )
            return
        notifications.cancel(2)
        update(
            Journey(
                route,
                if (minutes == 0) route.trainDuration else minutes * 60000L,
                System.currentTimeMillis(),
                purpose = purpose,
            )
        )
    }

    fun toggle() {
        val now = System.currentTimeMillis()
        if (!finish(now)) active?.let { update(it.toggle(now)) }
    }

    fun reset() = update(null)

    private fun records(): String =
        JSONArray().apply { history.forEach { put(encode(it)) } }.toString()

    private fun archive(t: Journey, clear: Boolean) {
        val record =
            t.copy(
                route =
                    t.route.copy(
                        track = null,
                        train = null,
                        recordedKm = t.route.km,
                        scheduledDuration = t.route.trainDuration,
                    ),
                creditDate = localDay(t.stoppedAt ?: t.end),
            )
        history = listOf(record) + history
        val edit = prefs.edit().putString("past", records())
        if (clear) {
            active = null
            edit.remove("active")
        }
        edit.apply()
    }

    fun cancelTrip() {
        val t = active ?: return
        val now = System.currentTimeMillis()
        if (finish(now)) return
        archive(t.copy(stoppedAt = now), true)
        sync()
    }

    fun annotate(start: Long, text: String) {
        history =
            history.map { if (it.start == start) it.copy(note = text.trim().take(200)) else it }
        prefs.edit().putString("past", records()).apply()
    }

    private fun update(t: Journey?) {
        active = t
        prefs.edit().putString("active", t?.let { encode(it).toString() }).apply()
        sync()
    }

    fun sync() {
        if (finish(System.currentTimeMillis())) return
        val t = active
        val running = t != null && !t.paused && t.remaining(System.currentTimeMillis()) > 0
        alarms.cancel(alarm)
        if (running) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t!!.end, alarm)
        val service = Intent(app, Ambience::class.java)
        if (running && sound != Sound.MUTE) runCatching { app.startForegroundService(service) }
        else app.stopService(service)
        TicketWidget.refresh(app, this)
    }

    // Activity, receiver and service all deliver on the main thread. Commit once per start.
    fun finish(now: Long): Boolean {
        val t = active ?: return false
        if (t.remaining(now) > 0) return false
        if (history.firstOrNull()?.start != t.start) {
            archive(t, false)
            alarms.cancel(alarm)
            app.stopService(Intent(app, Ambience::class.java))
            if (notifications.areNotificationsEnabled()) {
                val n =
                    Notification.Builder(app, "arrival")
                        .setSmallIcon(R.drawable.status)
                        .setContentTitle("已抵达${t.route.b.name}")
                        .setContentText("${t.route.label}  ·  ${span(t.duration)}")
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build()
                runCatching { notifications.notify(2, n) }
            }
            TicketWidget.refresh(app, this)
        }
        return true
    }
}

class Arrival : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.get(context).finish(System.currentTimeMillis())
    }
}

class Ambience : Service() {
    companion object {
        @Volatile private var activePlayer: AmbientPlayer? = null

        fun updateVolume(value: Float) {
            activePlayer?.volume = value
        }
    }

    private var player: AmbientPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val playbackLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusTrain:AmbientPlayback")
            .apply { setReferenceCounted(false) }
    }
    private val check =
        object : Runnable {
            override fun run() {
                val store = Store.get(this@Ambience)
                val t = store.active
                val now = System.currentTimeMillis()
                if (t == null || t.paused || store.finish(now)) {
                    stopSelf()
                    return
                }
                handler.postDelayed(this, t.remaining(now).coerceIn(1, 60000))
            }
        }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = Store.get(this)
        val t = store.active
        val n =
            Notification.Builder(this, "play")
                .setContentTitle(t?.route?.label ?: "专注列车")
                .setContentText("正在播放 · " + store.sound.title)
                .setSmallIcon(R.drawable.status)
                .setContentIntent(store.open)
                .setWhen(t?.end ?: 0)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .build()
        startForeground(1, n)
        if (t == null || t.paused || store.sound == Sound.MUTE) {
            stopSelf()
            return START_NOT_STICKY
        }
        val output = player
        if (output == null) {
            val created = AmbientPlayer(store.sound, store.soundVolume)
            player = created
            activePlayer = created
        } else {
            output.selected = store.sound
            output.volume = store.soundVolume
            activePlayer = output
        }
        playbackLock.acquire(t.remaining(System.currentTimeMillis()) + 2000L)
        handler.removeCallbacks(check)
        check.run()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(check)
        if (activePlayer === player) activePlayer = null
        player?.close()
        player = null
        if (playbackLock.isHeld) playbackLock.release()
        super.onDestroy()
    }
}
