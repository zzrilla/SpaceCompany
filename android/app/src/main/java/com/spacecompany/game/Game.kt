package com.spacecompany.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The simulation of Earth and the Solar System, a port of the web game's legacy engine:
 * refreshPerSec and gainResources in core.js / resources.js, the get* purchase functions,
 * storage upgrades, the rocket and exploration in solarSystem.js, and Game.tech. Call [tick] with the seconds elapsed, as the web game's fixedUpdate does.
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

    /** Counts of later-stage machines read from the save; these two already count here. */
    var batteryT5 = 0
    var labT5 = 0

    /** The rocket: 1 once built, back to 0 once launched (it is reused with fuel alone). */
    var rocket = 0
    var rocketLaunched = false
    var rocketFuelToggled = true
    /** Places explored, as the web save lists them ("moon", "asteroidBelt"...). */
    val explored: MutableList<String> = mutableListOf()
    /** The web save's list of hidden buttons ("exploreMoon"...); kept so saves round-trip. */
    val buttonsHidden: MutableList<String> = mutableListOf()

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
        Res.Science, Res.RocketFuel -> -1.0
        else -> storages[r.ordinal]
    }

    fun nextStorage(r: Res) = nextStorages[r.ordinal]

    fun setAmount(r: Res, value: Double) { amounts[r.ordinal] = value }
    fun setStorage(r: Res, value: Double, next: Double) {
        storages[r.ordinal] = value
        nextStorages[r.ordinal] = next
    }

    fun maxEnergy(): Double =
        (Content.ENERGY_BASE_STORAGE + (50000.0 * count("battery")) + (500000.0 * count("batteryT2")) +
            (5000000.0 * count("batteryT3")) + (50000000.0 * count("batteryT4")) + (500000000.0 * batteryT5)) *
            ((level("batteryEfficiencyResearch") / 100.0) + 1)

    /** Energy storage one battery of this tier adds, after Battery Efficiency. */
    fun batteryCapacity(id: String): Double = when (id) {
        "battery" -> 50000.0
        "batteryT2" -> 500000.0
        "batteryT3" -> 5000000.0
        else -> 50000000.0
    } * ((level("batteryEfficiencyResearch") / 100.0) + 1)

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
        "methaneStation" -> 23.0
        "fusionReactor" -> 273.0
        "scorcher" -> 9.0
        "moonDrill" -> 10.0
        "suctionExcavator" -> 8.0
        "lunariteDrill" -> 9.0
        "destroyer" -> 8.0
        "spaceLaser" -> 13.0
        "magnet" -> 5.0
        "tanker" -> 11.0
        "iceDrill" -> 9.0
        "chemicalPlant" -> 0.2
        "oxidisation" -> 1.5
        "hydrazine" -> 20.0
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

    private fun c(id: String) = count(id).toDouble()

    fun energyOutput(delta: Double): Double {
        if (energyLock) return 0.0
        val engines = c("charcoalEngine")
        var output = 0.0 + 0.0 + 0.0 + (c("solarPanel") * solarPanelOutput())
        if (afterTick(Res.Charcoal, delta) >= engines * 1 * delta) {
            output += engines * charcoalEngineOutput()
        }
        val stations = c("methaneStation")
        if (afterTick(Res.Methane, delta) >= stations * 6 * delta) {
            output += stations * 23
        }
        val reactors = c("fusionReactor")
        if (afterTick(Res.Hydrogen, delta) >= reactors * 10 * delta &&
            afterTick(Res.Helium, delta) >= reactors * 10 * delta
        ) {
            output += reactors * 273
        }
        return output * 1.0
    }

    /** Energy machines use per second; every machine counts, running or not. */
    fun energyUse(): Double {
        if (energyLock) return 0.0
        var use = 0.0
        use += c("pumpjack") * 4
        use += c("heavyDrill") * 2
        use += c("advancedDrill") * 2
        if (charcoalToggled) use += c("furnace") * 3
        use += c("laserCutter") * 4
        use += c("scorcher") * 18
        use += c("moonDrill") * 20
        use += c("suctionExcavator") * 16
        use += c("lunariteDrill") * 13
        use += c("destroyer") * 19
        use += c("spaceLaser") * 24
        use += c("magnet") * 63
        use += c("tanker") * 72
        use += c("iceDrill") * 83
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
        fun set(r: Res, machine: String) { ps[r.ordinal] = c(machine) * 1 * mult }
        set(Res.Oil, "pump")
        set(Res.Metal, "miner")
        set(Res.Gem, "gemMiner")
        ps[Res.Charcoal.ordinal] = 0.0
        set(Res.Wood, "woodcutter")
        set(Res.Lunarite, "moonWorker")
        set(Res.Methane, "vacuum")
        set(Res.Titanium, "explorer")
        set(Res.Gold, "droid")
        set(Res.Silver, "scout")
        set(Res.Silicon, "blowtorch")
        set(Res.Hydrogen, "collector")
        set(Res.Helium, "drone")
        set(Res.Ice, "icePick")
        ps[Res.RocketFuel.ordinal] = 0.0

        ps[Res.Science.ordinal] = ((c("lab") * 0.1) + (c("labT2") * 1.0) + (c("labT3") * 10.0) +
            (c("labT4") * 100.0) + labT5 * 1000.0) * scienceMultiplier()

        val powered = !energyLow && !energyLock
        if (powered) {
            fun add(r: Res, machine: String) { ps[r.ordinal] += (c(machine) * output(machine)) * mult }
            add(Res.Oil, "pumpjack")
            add(Res.Metal, "heavyDrill")
            add(Res.Gem, "advancedDrill")
            add(Res.Wood, "laserCutter")
            add(Res.Lunarite, "moonDrill")
            add(Res.Methane, "suctionExcavator")
            add(Res.Titanium, "lunariteDrill")
            add(Res.Gold, "destroyer")
            add(Res.Silver, "spaceLaser")
            add(Res.Silicon, "scorcher")
            add(Res.Hydrogen, "magnet")
            add(Res.Helium, "tanker")
            add(Res.Ice, "iceDrill")

            ps[Res.Charcoal.ordinal] -= c("charcoalEngine") * 1
            ps[Res.Methane.ordinal] -= c("methaneStation") * 6
            ps[Res.Hydrogen.ordinal] -= c("fusionReactor") * 10
            ps[Res.Helium.ordinal] -= c("fusionReactor") * 10
        }

        if (charcoalToggled) {
            var woodCost = c("woodburner") * 2
            if (powered) woodCost += c("furnace") * woodInput("furnace")
            if (amount(Res.Wood) + perSecond(Res.Wood) >= woodCost) {
                ps[Res.Wood.ordinal] -= woodCost
                ps[Res.Charcoal.ordinal] += c("woodburner") * mult
                if (powered) ps[Res.Charcoal.ordinal] += (c("furnace") * output("furnace")) * mult
            }
        }

        // Fuel machines run whether or not there is power, as long as their inputs last.
        if (rocketFuelToggled) {
            val oilCost = (c("chemicalPlant") * 20) + (c("oxidisation") * 100)
            val charcoalCost = (c("chemicalPlant") * 20) + (c("oxidisation") * 100)
            if (amount(Res.Oil) + perSecond(Res.Oil) >= oilCost &&
                amount(Res.Charcoal) + perSecond(Res.Charcoal) >= charcoalCost
            ) {
                ps[Res.Oil.ordinal] -= oilCost
                ps[Res.Charcoal.ordinal] -= charcoalCost
                ps[Res.RocketFuel.ordinal] += ((c("chemicalPlant") * 0.2 * 1) + (c("oxidisation") * 1.5)) * mult
            }
            val methaneCost = c("hydrazine") * 520
            if (amount(Res.Methane) + perSecond(Res.Methane) >= methaneCost) {
                ps[Res.Methane.ordinal] -= methaneCost
                ps[Res.RocketFuel.ordinal] += (c("hydrazine") * 20) * mult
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
        if (def.directCost) {
            // getLab* and the fuel machines subtract directly instead of through takeResource.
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

    /** What the next storage upgrade costs: the resource itself, plus Metal or Lunarite for most. */
    fun storageCost(r: Res): List<Pair<Res, Double>> {
        val s = storage(r)
        val extra = Content.storageExtra(r)
        return listOfNotNull(r to s * 1, extra?.let { it to Content.storageExtraCost(r, s) })
    }

    fun upgradeStorage(r: Res) {
        val costs = storageCost(r)
        if (!canAfford(costs)) return
        for ((res, cost) in costs) takeResource(res, cost)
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

    fun toggleRocketFuel() { rocketFuelToggled = !rocketFuelToggled }

    // ----------------------------------------------------------- solar system

    fun canBuildRocket() = rocket == 0 && !rocketLaunched && canAfford(Content.rocketCost)

    /** getRocket: paid by direct subtraction. The page hides the button once a rocket is built. */
    fun buildRocket() {
        if (rocket != 0 || !canAfford(Content.rocketCost)) return
        for ((r, c) in Content.rocketCost) amounts[r.ordinal] -= c
        rocket = 1
    }

    fun canLaunch() = rocket >= 1 && amount(Res.RocketFuel) >= Content.LAUNCH_FUEL

    fun launchRocket() {
        if (!canLaunch()) return
        takeResource(Res.RocketFuel, Content.LAUNCH_FUEL)
        rocket -= 1
        rocketLaunched = true
    }

    fun isExplored(p: Planet) = p.key in explored

    /** Planets show once the rocket is up; the outer ones once the Asteroid Belt is explored. */
    fun planetVisible(p: Planet): Boolean = rocketLaunched && when {
        p.id == "SolCenter" -> "kuiperBelt" in explored
        p.region == Region.Outer -> "asteroidBelt" in explored
        p.id == "WonderStation" -> "asteroidBelt" in explored
        else -> true
    }

    fun canExplore(p: Planet) = planetVisible(p) && !isExplored(p) && amount(Res.RocketFuel) >= p.fuel

    /** solarSystem.js explore(): spend the fuel and record what was found, list by list. */
    fun explore(id: String) {
        val p = Content.planet[id] ?: return
        if (isExplored(p) || amount(Res.RocketFuel) < p.fuel) return
        takeResource(Res.RocketFuel, p.fuel)
        buttonsHidden += "explore" + p.id
        explored += p.key
        when (p.id) {
            "Moon" -> resourcesUnlocked += "collapseInnerPlanet"
            "Venus" -> resourcesUnlocked += "methanePower"
            "WonderStation" -> tabsUnlocked += "wonderTab"
            "Jupiter" -> resourcesUnlocked += listOf("collapseOuterPlanet", "fusionPower")
            "KuiperBelt" -> resourcesUnlocked += "solCenter"
            "SolCenter" -> resourcesUnlocked += "solCenterTopTab"
        }
        for (r in p.resources) resourcesUnlocked += r.id + "Nav"
    }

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
        Res.RocketFuel -> spaceUnlocked
        in Res.explorable -> r.id + "Nav" in resourcesUnlocked
        else -> true
    }

    fun machineVisible(def: MachineDef): Boolean = when (def.id) {
        "solarPanel" -> researched("unlockSolar")
        "labT2" -> researched("unlockLabT2")
        "labT3" -> researched("unlockLabT3")
        "labT4" -> researched("unlockLabT4")
        "methaneStation" -> "methanePower" in resourcesUnlocked
        "fusionReactor" -> "fusionPower" in resourcesUnlocked
        "battery" -> "batteries" in resourcesUnlocked
        "batteryT2" -> "batteriesT2" in resourcesUnlocked
        "batteryT3" -> "batteriesT3" in resourcesUnlocked
        "batteryT4" -> "batteriesT4" in resourcesUnlocked
        "chemicalPlant" -> spaceUnlocked
        "oxidisation" -> "rocketFuelT2" in resourcesUnlocked
        "hydrazine" -> "rocketFuelT3" in resourcesUnlocked
        else -> when {
            def.group == Group.Science -> true
            def.produces != null && def.produces in Res.explorable -> resourceVisible(def.produces)
            else -> def.tier == 1 || machinesUnlocked
        }
    }

    fun techVisible(id: String) = isTechUnlocked(id) && !techMaxed(id)
}
