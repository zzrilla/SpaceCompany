package com.spacecompany.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spacecompany.game.Game
import com.spacecompany.game.Res
import com.spacecompany.game.SaveCodec
import com.spacecompany.game.SaveStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SaveStore(app.filesDir)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private var game: Game
    /** The save as last loaded, so keys from later stages survive our writes. */
    private var raw: JsonObject

    /** The web game's fixedUpdate clock: production covers exactly the time that passed. */
    private var lastUpdate: Long

    private val _away = MutableStateFlow<Double?>(null)
    /** Seconds the company ran without you, shown once after returning (as the web game does). */
    val away: StateFlow<Double?> = _away.asStateFlow()

    init {
        val saved = store.load()
        game = saved?.game ?: Game()
        raw = saved?.raw ?: JsonObject(emptyMap())
        val now = System.currentTimeMillis()
        saved?.lastFixedUpdate?.let { last ->
            val seconds = (now - last) / 1000.0
            if (seconds > 0) {
                game.offlineGains(seconds)
                if (seconds >= AWAY_NOTICE_SECONDS) _away.value = seconds
            }
        }
        lastUpdate = now
    }

    private val _ui = MutableStateFlow(game.snapshot(game.timePlayed))
    val ui: StateFlow<GameUi> = _ui.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(prefs.getBoolean("keepScreenOn", false))
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    private var loop: Job? = null

    /**
     * Runs fixed updates every 100 ms while the app is open. Like the web version in a
     * background tab, the first update after returning covers the whole time away.
     */
    fun start() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            var updates = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val delta = (now - lastUpdate) / 1000.0
                lastUpdate = now
                if (delta >= AWAY_NOTICE_SECONDS) _away.value = delta
                if (delta > 0) {
                    game.tick(delta)
                    game.timePlayed += delta
                    game.timePlayedAll += delta
                }
                publish()
                if (++updates % 50 == 0) save()
                delay(STEP_MS)
            }
        }
    }

    fun stop() {
        loop?.cancel()
        loop = null
        save()
    }

    private fun publish() {
        _ui.value = game.snapshot(game.timePlayed)
    }

    fun save() {
        runCatching {
            raw = SaveCodec.encode(game, raw, lastUpdate)
            store.write(raw)
        }
    }

    private inline fun act(block: Game.() -> Unit) {
        game.block()
        publish()
    }

    fun gain(r: Res) = act { gain(r) }
    fun buy(id: String) = act { buyMachine(id) }
    fun destroy(id: String) = act { destroyMachine(id) }
    fun upgradeStorage(r: Res) = act { upgradeStorage(r) }
    fun research(id: String) = act { buyTech(id) }
    fun toggleCharcoal() = act { toggleCharcoal() }
    fun toggleGrid() = act { toggleEnergyLock() }
    fun toggleRocketFuel() = act { toggleRocketFuel() }
    fun buildRocket() = act { buildRocket() }
    fun launchRocket() = act { launchRocket() }
    fun explore(id: String) = act { explore(id) }
    fun dismissAway() { _away.value = null }

    fun exportSave(): String {
        save()
        return SaveCodec.export(raw)
    }

    /** Returns true when the text was a valid save and has been loaded. */
    fun importSave(text: String): Boolean {
        val save = SaveCodec.import(text) ?: return false
        game = save.game
        raw = save.raw
        lastUpdate = System.currentTimeMillis()
        // The web game applies offline gains when it loads an imported save; so do we.
        save.lastFixedUpdate?.let { last ->
            val seconds = (lastUpdate - last) / 1000.0
            if (seconds > 0) game.offlineGains(seconds)
        }
        publish()
        save()
        return true
    }

    fun hardReset() {
        store.delete()
        game = Game()
        raw = JsonObject(emptyMap())
        lastUpdate = System.currentTimeMillis()
        _away.value = null
        publish()
        save()
    }

    fun setKeepScreenOn(on: Boolean) {
        _keepScreenOn.value = on
        prefs.edit().putBoolean("keepScreenOn", on).apply()
    }

    override fun onCleared() {
        save()
    }

    private companion object {
        const val STEP_MS = 100L
        const val AWAY_NOTICE_SECONDS = 60.0
    }
}
