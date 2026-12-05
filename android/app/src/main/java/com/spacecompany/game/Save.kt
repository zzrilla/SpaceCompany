package com.spacecompany.game

import android.util.AtomicFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File

/**
 * Saves use the web game's own JSON layout (legacySave plus the tech block), so a save string
 * exported here imports into the web version and the other way round. Keys this version doesn't
 * know about (wonders, interstellar, achievements, statistics...) are carried along untouched.
 */
class Save(val game: Game, val lastFixedUpdate: Long?, val raw: JsonObject)

object SaveCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(game: Game, raw: JsonObject, now: Long): JsonObject {
        val out = raw.toMutableMap()
        out["versionNumber"] = JsonPrimitive(raw.str("versionNumber") ?: "V0.5.1.2 Beta")
        out["companyName"] = JsonPrimitive(raw.str("companyName") ?: "Space")
        out["lastFixedUpdate"] = JsonPrimitive(now)
        out[Res.Energy.id] = JsonPrimitive(game.amount(Res.Energy))
        out[Res.Science.id] = JsonPrimitive(game.amount(Res.Science))
        out[Res.RocketFuel.id] = JsonPrimitive(game.amount(Res.RocketFuel))
        for (r in Res.stored) {
            out[r.id] = JsonPrimitive(game.amount(r))
            out[r.id + "Storage"] = JsonPrimitive(game.storage(r))
            out[r.id + "NextStorage"] = JsonPrimitive(game.nextStorage(r))
        }
        for ((id, n) in game.counts) out[id] = JsonPrimitive(n)
        out["charcoalToggled"] = JsonPrimitive(game.charcoalToggled)
        out["rocket"] = JsonPrimitive(game.rocket)
        out["rocketLaunched"] = JsonPrimitive(game.rocketLaunched)
        out["rocketFuelToggled"] = JsonPrimitive(game.rocketFuelToggled)
        out["explored"] = JsonArray(game.explored.map(::JsonPrimitive))
        out["buttonsHidden"] = JsonArray(game.buttonsHidden.map(::JsonPrimitive))
        out["furnaceWoodInput"] = JsonPrimitive(game.woodInput("furnace"))
        out["globalEnergyLock"] = JsonPrimitive(game.energyLock)
        out["researchUnlocked"] = JsonPrimitive(game.researchUnlocked)
        out["resourcesUnlocked"] = JsonArray(game.resourcesUnlocked.map(::JsonPrimitive))
        out["tabsUnlocked"] = JsonArray(game.tabsUnlocked.map(::JsonPrimitive))

        val stats: MutableMap<String, JsonElement> =
            (raw["statistics"] as? JsonObject)?.toMutableMap() ?: mutableMapOf("version" to JsonPrimitive(1))
        val entries: MutableMap<String, JsonElement> = (stats["entries"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        entries["timePlayed"] = buildJsonObject {
            put("v", game.timePlayed)
            put("va", game.timePlayedAll)
        }
        stats["entries"] = JsonObject(entries)
        out["statistics"] = JsonObject(stats)

        val oldTech = (raw["tech"] as? JsonObject)?.get("i") as? JsonObject
        val techs: MutableMap<String, JsonElement> = oldTech?.toMutableMap() ?: mutableMapOf()
        for (t in Content.techs) {
            techs[t.id] = buildJsonObject {
                put("current", game.level(t.id))
                put("unlocked", game.isTechUnlocked(t.id))
            }
        }
        // Unlock flags for later-stage research (plasma, Dyson rings...) kept as they were.
        for ((id, unlocked) in game.techUnlocked) {
            if (id in Content.tech) continue
            val old = techs[id] as? JsonObject
            techs[id] = buildJsonObject {
                put("current", old?.get("current")?.jsonPrimitive?.intOrNull ?: 0)
                put("unlocked", unlocked)
            }
        }
        out["tech"] = buildJsonObject {
            put("v", 2)
            put("i", JsonObject(techs))
        }
        return JsonObject(out)
    }

    /** Mirrors Game.load: tech first (which re-applies tech effects), then legacyLoad. */
    fun decode(obj: JsonObject): Save {
        val game = Game()

        val tech = obj["tech"] as? JsonObject
        val techItems = tech?.get("i") as? JsonObject
        if (techItems != null && (tech["v"]?.jsonPrimitive?.intOrNull ?: 0) >= 2) {
            for ((id, value) in techItems) {
                val entry = value as? JsonObject ?: continue
                val current = entry["current"]?.jsonPrimitive?.intOrNull ?: 0
                val def = Content.tech[id]
                if (current > 0) {
                    if (def != null) {
                        game.techLevel[id] = if (def.maxLevel > 0) minOf(current, def.maxLevel) else current
                        game.applyTech(def)
                    }
                    game.techUnlocked[id] = true
                } else {
                    entry["unlocked"]?.jsonPrimitive?.booleanOrNull?.let { game.techUnlocked[id] = it }
                }
            }
        }

        obj.num(Res.Energy.id)?.let { game.setAmount(Res.Energy, it) }
        obj.num(Res.Science.id)?.let { game.setAmount(Res.Science, it) }
        obj.num(Res.RocketFuel.id)?.let { game.setAmount(Res.RocketFuel, it) }
        for (r in Res.stored) {
            // Lunarite was once called spaceMetal; legacyLoad still reads the old keys first.
            val old = if (r == Res.Lunarite) "spaceMetal" else null
            fun read(suffix: String): Double? = obj.num(r.id + suffix) ?: old?.let { obj.num(it + suffix) }
            read("")?.let { game.setAmount(r, it) }
            game.setStorage(r, read("Storage") ?: game.storage(r), read("NextStorage") ?: game.nextStorage(r))
        }
        for (id in game.counts.keys.toList()) obj.num(id)?.let { game.counts[id] = it.toInt() }
        if (obj.num("lunariteDrill") == null) obj.num("spaceMetalDrill")?.let { game.counts["lunariteDrill"] = it.toInt() }
        obj.num("batteryT5")?.let { game.batteryT5 = it.toInt() }
        obj.num("labT5")?.let { game.labT5 = it.toInt() }
        obj.num("rocket")?.let { game.rocket = it.toInt() }
        obj.bool("rocketLaunched")?.let { game.rocketLaunched = it }
        obj.bool("rocketFuelToggled")?.let { game.rocketFuelToggled = it }
        obj.list("explored")?.let { game.explored.clear(); game.explored += it }
        obj.list("buttonsHidden")?.let { game.buttonsHidden.clear(); game.buttonsHidden += it }
        val played = ((obj["statistics"] as? JsonObject)?.get("entries") as? JsonObject)?.get("timePlayed") as? JsonObject
        played?.num("v")?.let { game.timePlayed = it }
        played?.num("va")?.let { game.timePlayedAll = it }
        obj.bool("charcoalToggled")?.let { game.charcoalToggled = it }
        obj.bool("globalEnergyLock")?.let { game.energyLock = it }
        obj.bool("researchUnlocked")?.let { game.researchUnlocked = it }
        obj.list("resourcesUnlocked")?.let { game.resourcesUnlocked.clear(); game.resourcesUnlocked += it }
        obj.list("tabsUnlocked")?.let { game.tabsUnlocked.clear(); game.tabsUnlocked += it }

        return Save(game, obj["lastFixedUpdate"]?.jsonPrimitive?.longOrNull, obj)
    }

    fun parse(text: String): JsonObject? =
        runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()

    /** The web game's export: LZString base64 of the save JSON. */
    fun export(obj: JsonObject): String = LZString.compressToBase64(obj.toString())

    /** Accepts an exported string from either version, or the raw JSON. */
    fun import(text: String): Save? {
        val trimmed = text.trim().filterNot { it.isWhitespace() }
        if (trimmed.isEmpty()) return null
        val jsonText = if (trimmed.startsWith("{")) text.trim()
        else runCatching { LZString.decompressFromBase64(trimmed) }.getOrNull() ?: return null
        val obj = parse(jsonText) ?: return null
        // Anything that parses but isn't a Space Company save is rejected.
        if (obj["tech"] == null && obj["metal"] == null) return null
        return runCatching { decode(obj) }.getOrNull()
    }

    private fun JsonObject.prim(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.str(key: String): String? = prim(key)?.takeIf { it.isString }?.content
    private fun JsonObject.num(key: String): Double? = prim(key)?.doubleOrNull?.takeIf { !it.isNaN() }
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.booleanOrNull
    private fun JsonObject.list(key: String): List<String>? =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }
}

/** The save file on the device. */
class SaveStore(dir: File) {
    private val file = AtomicFile(File(dir, "save.json"))

    fun load(): Save? = runCatching {
        SaveCodec.parse(file.readFully().decodeToString())?.let(SaveCodec::decode)
    }.getOrNull()

    fun write(obj: JsonObject) {
        val stream = file.startWrite()
        try {
            stream.write(obj.toString().toByteArray())
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun delete() = file.delete()
}
