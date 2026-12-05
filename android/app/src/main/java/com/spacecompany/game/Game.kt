package com.spacecompany.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The stage 1 (Earth) simulation, a port of the web game's legacy engine: refreshPerSec and
 * gainResources in core.js / resources.js, the get* purchase functions, storage upgrades and
 * Game.tech. Call [tick] with the seconds elapsed, as the web game's fixedUpdate does.
 *
 * Arithmetic follows the original expression by expression so that results match it to the bit;
 * see the parity test.
 */
class Game {
    private val amounts = DoubleArray(Res.entries.size)
    private val perSecond = DoubleArray(Res.entries.size)
    private val storages = DoubleArray(Res.entries.size) { Content.STORAGE_START }
    private val nextStorages = DoubleArray(Res.entries.size) { Content.STORAGE_START * 2 }

    val counts: MutableMap<String, Int> = Content.machines.associate { it.id to 0 }.toMutableMap()
    val techLevel: MutableMap<String, Int> = mutableMapOf()
    val techUnlocked: MutableMap<String, Boolean> = mutableMapOf()

    /** Battery counts from an imported web save; batteries are built in a later stage. */
    val batteries = IntArray(5)
    /** Count of a later-stage machine read from the save; it only needs labT5 so far. */
    var labT5 = 0

    /** Seconds played, kept in the web save's statistics (since the last rebirth, and all time). */
    var timePlayed = 0.0
    var timePlayedAll = 0.0

    var charcoalToggled = true
    var energyLock = false
    var researchUnlocked = false
    var energyLow = false
        private set

    /** Unlock lists kept exactly as the web save has them, so exported saves load there. */
    val resourcesUnlocked: MutableList<String> = mutableListOf()
    val tabsUnlocked: MutableList<String> = mutableListOf()

    init {
        for (t in Content.techs) techUnlocked[t.id] = t.startUnlocked
    }

    // ------------------------------------------------------------------ reads

    fun amount(r: Res) = amounts[r.ordinal]
    fun perSecond(r: Res) = perSecond[r.ordinal]
    fun count(id: String) = counts[id] ?: 0
    fun level(tech: String) = techLevel[tech] ?: 0
    fun researched(tech: String) = level(tech) > 0
    fun isTechUnlocked(tech: String) = techUnlocked[tech] == true

    /** Storage cap; -1 for unlimited, as in the web game. */
    fun storage(r: Res): Double = when (r) {
        Res.Energy -> maxEnergy()
        Res.Science -> -1.0
        else -> storages[r.ordinal]
    }

    fun nextStorage(r: Res) = nextStorages[r.ordinal]

    fun setAmount(r: Res, value: Double) { amounts[r.ordinal] = value }
    fun setStorage(r: Res, value: Double, next: Double) {
        storages[r.ordinal] = value
        nextStorages[r.ordinal] = next
    }

    fun maxEnergy(): Double =
        (Content.ENERGY_BASE_STORAGE + (50000 * batteries[0]) + (500000 * batteries[1]) + (5000000 * batteries[2]) +
            (50000000.0 * batteries[3]) + (500000000.0 * batteries[4])) *
            ((level("batteryEfficiencyResearch") / 100.0) + 1)

    // Values the web game keeps in globals and changes from tech effects.
    private fun charcoalEngineOutput() = if (researched("upgradeEngineTech")) 4.0 else 2.0
    private fun solarPanelOutput() = if (researched("upgradeSolarTech")) 3.0 else 1.5
    private fun resourceTech() = if (researched("upgradeResourceTech")) 2.0 else 1.0

    /** Per-unit output of a machine per second, before efficiency research. */
    fun output(id: String): Double = when (id) {
        "charcoalEngine" -> charcoalEngineOutput()
        "solarPanel" -> solarPanelOutput()
        "pumpjack" -> 10 * resourceTech()
        "heavyDrill" -> 8 * resourceTech()
        "advancedDrill" -> 4 * resourceTech()
        "furnace" -> 4 * resourceTech()
        "laserCutter" -> 6 * resourceTech()
        "lab" -> 0.1
        "labT2" -> 1.0
        "labT3" -> 10.0
        "labT4" -> 100.0
        else -> 1.0
    }

    /** Wood used per second by one charcoal machine. */
    fun woodInput(id: String): Double = when (id) {
        "woodburner" -> 2.0
        "furnace" -> 6 * resourceTech()
        else -> 0.0
    }

    fun resourceMultiplier() = (1 + (level("efficiencyResearch") * 0.01)) * (1 + 0.0)
    fun scienceMultiplier() = (1 + (level("scienceEfficiencyResearch") * 0.02)) * (1 + 0.0)
    fun energyUseMultiplier() = 1 - (level("energyEfficiencyResearch") * 0.01)

    // ------------------------------------------------------------------- loop

    /** One fixed update: production for [delta] seconds. */
    fun tick(delta: Double) {
        refreshPerSec(delta)
        gainResources(delta)
        revealEfficiencyTechs()
    }

    /** The web game's handleOfflineGains: one second's rates applied to the whole time away. */
    fun offlineGains(seconds: Double) {
        if (seconds <= 0) return
        refreshPerSec(1.0)
        gainResources(seconds)
    }

    private fun afterTick(r: Res, delta: Double) = amount(r) + perSecond(r) * delta

    fun energyOutput(delta: Double): Double {
        if (energyLock) return 0.0
        val engines = count("charcoalEngine").toDouble()
        var output = 0.0 + 0.0 + 0.0 + (count("solarPanel") * solarPanelOutput())
        if (afterTick(Res.Charcoal, delta) >= engines * 1 * delta) {
            output += engines * charcoalEngineOutput()
        }
        return output * 1.0
    }

    fun energyUse(): Double {
        if (energyLock) return 0.0
        var use = 0.0
        use += count("pumpjack") * 4.0
        use += count("heavyDrill") * 2.0
        use += count("advancedDrill") * 2.0
        if (charcoalToggled) use += count("furnace") * 3.0
        use += count("laserCutter") * 4.0
        return use * energyUseMultiplier()
    }

    private fun refreshPerSec(delta: Double) {
        val ps = perSecond
        val energyps = energyOutput(delta) - energyUse()
        ps[Res.Energy.ordinal] = energyps

        val deltaEnergyDiff = energyps * delta
        val energy = amount(Res.Energy)
        energyLow = deltaEnergyDiff < 0 && (energy <= 0 || energy < deltaEnergyDiff)

        val mult = resourceMultiplier()
        ps[Res.Oil.ordinal] = count("pump") * 1.0 * mult
        ps[Res.Metal.ordinal] = count("miner") * 1.0 * mult
        ps[Res.Gem.ordinal] = count("gemMiner") * 1.0 * mult
        ps[Res.Charcoal.ordinal] = 0.0
        ps[Res.Wood.ordinal] = count("woodcutter") * 1.0 * mult

        ps[Res.Science.ordinal] = ((count("lab") * 0.1) + (count("labT2") * 1.0) + (count("labT3") * 10.0) +
            (count("labT4") * 100.0) + labT5 * 1000.0) * scienceMultiplier()

        val powered = !energyLow && !energyLock
        if (powered) {
            ps[Res.Oil.ordinal] += (count("pumpjack") * output("pumpjack")) * mult
            ps[Res.Metal.ordinal] += (count("heavyDrill") * output("heavyDrill")) * mult
            ps[Res.Gem.ordinal] += (count("advancedDrill") * output("advancedDrill")) * mult
            ps[Res.Wood.ordinal] += (count("laserCutter") * output("laserCutter")) * mult
            ps[Res.Charcoal.ordinal] -= count("charcoalEngine") * 1.0
        }

        if (charcoalToggled) {
            var woodCost = count("woodburner") * 2.0
            if (powered) woodCost += count("furnace") * woodInput("furnace")
            if (amount(Res.Wood) + perSecond(Res.Wood) >= woodCost) {
                ps[Res.Wood.ordinal] -= woodCost
                ps[Res.Charcoal.ordinal] += count("woodburner") * mult
                if (powered) ps[Res.Charcoal.ordinal] += (count("furnace") * output("furnace")) * mult
            }
        }
    }

    private fun gainResources(delta: Double) {
        for (r in Res.entries) addResource(r, perSecond(r) * delta)
    }

    /** Fast update: the repeatable research appears once science first passes its cost. */
    private fun revealEfficiencyTechs() {
        for (t in Content.techs) {
            if (t.repeatable && (amount(Res.Science) > t.cost || level(t.id) > 0)) techUnlocked[t.id] = true
        }
    }

    private fun addResource(r: Res, count: Double) {
        if (count.isNaN() || abs(count) <= 0) return
        val newValue = amount(r) + count
        val storage = storage(r)
        amounts[r.ordinal] = if (storage >= 0) max(0.0, min(newValue, storage)) else max(0.0, newValue)
    }

    private fun takeResource(r: Res, count: Double) = addResource(r, -count)

    // ---------------------------------------------------------------- actions

    /** The manual "Gain" buttons. Charcoal is made from 2 Wood. */
    fun gain(r: Res) {
        when (r) {
            Res.Energy, Res.Science -> return
            Res.Charcoal -> if (amount(Res.Charcoal) < storage(Res.Charcoal) && amount(Res.Wood) >= 2) {
                addResource(Res.Charcoal, 1.0)
                takeResource(Res.Wood, 2.0)
            }
            else -> if (amount(r) < storage(r)) addResource(r, 1.0)
        }
    }

    fun machineCost(def: MachineDef): List<Pair<Res, Double>> =
        def.cost.map { (r, base) -> r to floor(base * 1.1.pow(count(def.id)) * 1) }

    fun canAfford(costs: List<Pair<Res, Double>>) = costs.all { (r, c) -> amount(r) >= c }

    fun buyMachine(id: String) {
        val def = Content.machine.getValue(id)
        val costs = machineCost(def)
        if (!canAfford(costs)) return
        if (def.group == Group.Science) {
            // getLab* subtract directly instead of through takeResource; the result is the same.
            for ((r, c) in costs) amounts[r.ordinal] -= c
        } else {
            for ((r, c) in costs) takeResource(r, c)
        }
        counts[id] = count(id) + 1
        if (id == "miner" && !researchUnlocked) {
            researchUnlocked = true
            tabsUnlocked += "researchTab"
        }
    }

    fun canDestroy(id: String) = researched("unlockDestruction") && count(id) > 0

    fun destroyMachine(id: String) {
        if (count(id) > 0) counts[id] = count(id) - 1
    }

    /** Resource and Metal cost of the next storage upgrade (Metal is 0 where not needed). */
    fun storageCost(r: Res): Pair<Double, Double> {
        val s = storage(r)
        val metal = if (r in Content.storageNeedsMetal) s / 2.5 * 1 else 0.0
        return s * 1 to metal
    }

    fun upgradeStorage(r: Res) {
        val (own, metal) = storageCost(r)
        if (amount(r) < own || (r in Content.storageNeedsMetal && amount(Res.Metal) < metal)) return
        takeResource(r, own)
        if (r in Content.storageNeedsMetal) takeResource(Res.Metal, metal)
        storages[r.ordinal] = nextStorages[r.ordinal]
        nextStorages[r.ordinal] *= 2
    }

    fun techCost(id: String): Double {
        val def = Content.tech.getValue(id)
        return if (level(id) > 0) floor(def.cost * 1.1.pow(level(id))) else def.cost
    }

    fun techMaxed(id: String): Boolean {
        val max = Content.tech.getValue(id).maxLevel
        return max > 0 && level(id) >= max
    }

    fun buyTech(id: String): Boolean {
        val def = Content.tech[id] ?: return false
        if (techMaxed(id)) return false
        val cost = techCost(id)
        if (amount(Res.Science) < cost) return false
        amounts[Res.Science.ordinal] -= cost
        techLevel[id] = level(id) + 1
        applyTech(def)
        return true
    }

    /** Tech apply(): record unlocked resources and tabs and reveal the follow-up research. */
    fun applyTech(def: TechDef) {
        for (r in def.newResources) if (r !in resourcesUnlocked) resourcesUnlocked += r
        for (t in def.newTabs) if (t !in tabsUnlocked) tabsUnlocked += t
        for (t in def.newTechs) techUnlocked[t] = true
    }

    fun toggleCharcoal() { charcoalToggled = !charcoalToggled }

    fun toggleEnergyLock() { energyLock = !energyLock }

    // ------------------------------------------------------------- visibility

    val oilUnlocked get() = researched("unlockOil")
    val energyUnlocked get() = researched("unlockBasicEnergy")
    val storageUnlocked get() = researched("unlockStorage")
    val machinesUnlocked get() = researched("unlockMachines")
    val spaceUnlocked get() = researched("unlockSolarSystem")

    fun resourceVisible(r: Res): Boolean = when (r) {
        Res.Oil -> oilUnlocked
        Res.Charcoal, Res.Energy -> energyUnlocked
        Res.Science -> researchUnlocked
        else -> true
    }

    fun machineVisible(def: MachineDef): Boolean = when (def.id) {
        "solarPanel" -> researched("unlockSolar")
        "labT2" -> researched("unlockLabT2")
        "labT3" -> researched("unlockLabT3")
        "labT4" -> researched("unlockLabT4")
        else -> def.group == Group.Science || def.tier == 1 || machinesUnlocked
    }

    fun techVisible(id: String) = isTechUnlocked(id) && !techMaxed(id)
}
