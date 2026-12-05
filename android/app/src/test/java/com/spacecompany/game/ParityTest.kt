package com.spacecompany.game

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replays the bot game recorded from the original web version by scripts/parity.js and checks
 * every snapshot matches to the bit: amounts, rates, storage, machine counts and research.
 */
class ParityTest {
    private val fixture: JsonObject = Json.parseToJsonElement(
        javaClass.classLoader!!.getResource("parity.json")!!.readText(),
    ).jsonObject

    @Test
    fun replayMatchesWebGame() {
        val game = Game()
        val delta = fixture["delta"]!!.jsonPrimitive.double
        val ticks = fixture["ticks"]!!.jsonPrimitive.int
        val actions = fixture["actions"]!!.jsonArray.map {
            it.jsonArray[0].jsonPrimitive.int to it.jsonArray[1].jsonPrimitive.content
        }
        val snapshots = fixture["snapshots"]!!.jsonArray.map { it.jsonObject }.associateBy { it["tick"]!!.jsonPrimitive.int }

        var next = 0
        var checked = 0
        for (tick in 0 until ticks) {
            while (next < actions.size && actions[next].first == tick) {
                val action = actions[next++].second
                val before = state(game)
                perform(game, action, delta)
                assertTrue("tick $tick: '$action' changed nothing", state(game) != before)
            }
            game.tick(delta)
            // The web bot snapshots after the update of every 500th tick, labelled with that tick.
            if ((tick + 1) % 500 == 0) {
                check(game, snapshots.getValue(tick))
                checked++
            }
        }
        check(game, snapshots.getValue(ticks))
        assertEquals(snapshots.size, checked + 1)
    }

    @Test
    fun importsWebExport() {
        val save = SaveCodec.import(fixture["save"]!!.jsonPrimitive.content)!!
        val game = save.game
        val s = fixture["snapshots"]!!.jsonArray.last().jsonObject
        for (r in Res.entries) assertEquals(r.id, s[r.id]!!.jsonPrimitive.double, game.amount(r), 0.0)
        for (r in Res.earth) assertEquals(r.id, s[r.id + "Storage"]!!.jsonPrimitive.double, game.storage(r), 0.0)
        for (m in Content.machines) assertEquals(m.id, s[m.id]!!.jsonPrimitive.int, game.count(m.id))
        val techs = s.keys.filter { it.startsWith("tech.") }.associate { it.removePrefix("tech.") to s[it]!!.jsonPrimitive.int }
        assertEquals(techs, game.techLevel.filterValues { it > 0 })
        assertTrue(game.researchUnlocked)
        assertTrue("oilNav" in game.resourcesUnlocked)

        // Exporting again keeps everything the web game saved, including keys this stage ignores.
        val again = SaveCodec.import(SaveCodec.export(SaveCodec.encode(game, save.raw, 1L)))!!
        assertEquals(save.raw.keys + "globalEnergyLock", again.raw.keys)
        assertEquals(save.raw["achievements"], again.raw["achievements"])
        for (r in Res.entries) assertEquals(game.amount(r), again.game.amount(r), 0.0)
        assertEquals(game.techLevel, again.game.techLevel)
        assertEquals(game.techUnlocked, again.game.techUnlocked)
    }

    @Test
    fun rejectsGarbage() {
        assertEquals(null, SaveCodec.import(""))
        assertEquals(null, SaveCodec.import("hello world"))
        assertEquals(null, SaveCodec.import("{\"a\":1}"))
    }

    @Test
    fun lzStringMatchesWebLibrary() {
        val lz = fixture["lz"]!!.jsonObject
        val text = lz["text"]!!.jsonPrimitive.content
        val base64 = lz["base64"]!!.jsonPrimitive.content
        assertEquals(base64, LZString.compressToBase64(text))
        assertEquals(text, LZString.decompressFromBase64(base64))
    }

    private fun perform(game: Game, action: String, delta: Double) {
        val name = action.substringBefore(':')
        val arg = action.substringAfter(':', "")
        when (name) {
            "gain" -> game.gain(Res.of(arg))
            "buy" -> game.buyMachine(arg)
            "storage" -> game.upgradeStorage(Res.of(arg))
            "tech" -> game.buyTech(arg)
            "destroy" -> game.destroyMachine(arg)
            "toggleCharcoal" -> game.toggleCharcoal()
            "toggleEnergy" -> game.toggleEnergyLock()
            "step" -> game.tick(arg.toDouble())
            "offline" -> game.offlineGains(arg.toDouble())
            else -> error("unknown action $action")
        }
    }

    private fun state(game: Game): List<Any> =
        Res.entries.map { game.amount(it) } + Res.earth.map { game.storage(it) } +
            game.counts.values + game.techLevel.values + game.charcoalToggled + game.energyLock

    private fun check(game: Game, s: JsonObject) {
        val tick = s["tick"]!!.jsonPrimitive.int
        fun eq(key: String, actual: Double) {
            val expected = s[key]!!.jsonPrimitive.double
            assertEquals("tick $tick: $key", expected.toRawBits(), (actual + 0.0).toRawBits())
        }
        for (r in Res.entries) {
            eq(r.id, game.amount(r))
            eq(r.id + "ps", game.perSecond(r))
        }
        for (r in Res.earth) eq(r.id + "Storage", game.storage(r))
        for (m in Content.machines) eq(m.id, game.count(m.id).toDouble())
        val techs = s.keys.filter { it.startsWith("tech.") }.associate { it.removePrefix("tech.") to s[it]!!.jsonPrimitive.int }
        assertEquals("tick $tick: research", techs, game.techLevel.filterValues { it > 0 })
        assertEquals("tick $tick: energyLow", s["energyLow"]!!.jsonPrimitive.boolean, game.energyLow)
    }
}
