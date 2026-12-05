package com.spacecompany.ui

import androidx.compose.runtime.Immutable
import com.spacecompany.game.Content
import com.spacecompany.game.Game
import com.spacecompany.game.Group
import com.spacecompany.game.MachineDef
import com.spacecompany.game.Region
import com.spacecompany.game.Res
import com.spacecompany.game.formatCost

/** Immutable view of the game published to the UI after every update. */
@Immutable
data class GameUi(
    val resources: List<ResourceUi>,
    val energy: ResourceUi,
    val batteries: List<MachineUi>,
    val science: ResourceUi,
    val space: SpaceUi,
    val labs: List<MachineUi>,
    val techs: List<TechUi>,
    val completed: List<String>,
    val researchUnlocked: Boolean,
    val energyUnlocked: Boolean,
    val spaceUnlocked: Boolean,
    val charcoalOn: Boolean,
    val gridOn: Boolean,
    val energyLow: Boolean,
    val energyOut: Double,
    val energyUse: Double,
    val canDestroy: Boolean,
    val timePlayed: Double,
    /** Where the company has reached, for the header. */
    val location: String,
)

/** The Solar System tab: fuel, the rocket and the places it can go. */
@Immutable
data class SpaceUi(
    val fuel: ResourceUi,
    val fuelOn: Boolean,
    val rocket: RocketState,
    val rocketCosts: List<CostUi>,
    val canBuildRocket: Boolean,
    val canLaunch: Boolean,
    val planets: List<PlanetUi>,
)

enum class RocketState { NotBuilt, OnPad, Launched }

@Immutable
data class PlanetUi(
    val id: String,
    val name: String,
    val desc: String,
    val region: Region,
    val fuel: Double,
    val resources: List<Res>,
    val visible: Boolean,
    val explored: Boolean,
    val canExplore: Boolean,
    val laterStage: Boolean,
)

@Immutable
data class ResourceUi(
    val res: Res,
    val amount: Double,
    /** -1 for unlimited. */
    val storage: Double,
    val perSecond: Double,
    val visible: Boolean,
    val storageUpgrade: StorageUi?,
    val machines: List<MachineUi>,
) {
    val fraction: Float get() = if (storage > 0) (amount / storage).toFloat().coerceIn(0f, 1f) else 0f
    val full: Boolean get() = storage > 0 && amount >= storage

    /** Seconds until full (rising) or empty (falling); null when steady. */
    val eta: Double?
        get() = when {
            storage <= 0 -> null
            perSecond > 0 && amount < storage -> (storage - amount) / perSecond
            perSecond < 0 && amount > 0 -> amount / -perSecond
            else -> null
        }
}

@Immutable
data class StorageUi(val next: Double, val costs: List<CostUi>, val affordable: Boolean)

@Immutable
data class CostUi(val res: Res, val amount: Double, val enough: Boolean)

/** One flow of a machine, per unit per second: positive produced, negative used. */
@Immutable
data class FlowUi(val res: Res, val perSecond: Double)

@Immutable
data class MachineUi(
    val id: String,
    val name: String,
    val desc: String,
    val count: Int,
    val tier: Int,
    val flows: List<FlowUi>,
    /** Shown in place of flows for machines that don't produce anything (batteries). */
    val note: String? = null,
    val costs: List<CostUi>,
    val affordable: Boolean,
    val canDestroy: Boolean,
)

@Immutable
data class TechUi(
    val id: String,
    val code: String,
    val name: String,
    val desc: String,
    val cost: Double,
    val affordable: Boolean,
    val level: Int,
    val maxLevel: Int,
    val repeatable: Boolean,
)

fun Game.snapshot(timePlayed: Double): GameUi {
    val science = amount(Res.Science)
    val mult = resourceMultiplier()

    fun costs(list: List<Pair<Res, Double>>) = list.map { (r, c) -> CostUi(r, c, amount(r) >= c) }

    fun machine(def: MachineDef): MachineUi {
        val flows = buildList {
            when (def.id) {
                "charcoalEngine" -> {
                    add(FlowUi(Res.Energy, output(def.id)))
                    add(FlowUi(Res.Charcoal, -1.0))
                }
                "solarPanel" -> add(FlowUi(Res.Energy, output(def.id)))
                "woodburner" -> {
                    add(FlowUi(Res.Charcoal, mult))
                    add(FlowUi(Res.Wood, -woodInput(def.id)))
                }
                "furnace" -> {
                    add(FlowUi(Res.Charcoal, output(def.id) * mult))
                    add(FlowUi(Res.Wood, -woodInput(def.id)))
                }
                "methaneStation" -> {
                    add(FlowUi(Res.Energy, output(def.id)))
                    add(FlowUi(Res.Methane, -6.0))
                }
                "fusionReactor" -> {
                    add(FlowUi(Res.Energy, output(def.id)))
                    add(FlowUi(Res.Hydrogen, -10.0))
                    add(FlowUi(Res.Helium, -10.0))
                }
                "chemicalPlant", "oxidisation" -> {
                    add(FlowUi(Res.RocketFuel, output(def.id) * mult))
                    val input = if (def.id == "chemicalPlant") 20.0 else 100.0
                    add(FlowUi(Res.Oil, -input))
                    add(FlowUi(Res.Charcoal, -input))
                }
                "hydrazine" -> {
                    add(FlowUi(Res.RocketFuel, output(def.id) * mult))
                    add(FlowUi(Res.Methane, -520.0))
                }
                "battery", "batteryT2", "batteryT3", "batteryT4" -> {}
                else -> {
                    val sci = def.group == Group.Science
                    add(FlowUi(def.produces!!, output(def.id) * if (sci) scienceMultiplier() else mult))
                }
            }
            if (def.energyUse > 0) add(FlowUi(Res.Energy, -def.energyUse * energyUseMultiplier()))
        }
        val cost = costs(machineCost(def))
        return MachineUi(
            id = def.id,
            name = def.name,
            desc = def.desc,
            count = count(def.id),
            tier = def.tier,
            flows = flows,
            note = if (def.group == Group.Battery) "+" + formatCost(batteryCapacity(def.id)) + " Energy storage" else null,
            costs = cost,
            affordable = cost.all { it.enough },
            canDestroy = def.group != Group.Science && def.group != Group.Battery && canDestroy(def.id),
        )
    }

    fun resource(r: Res, machines: List<MachineDef>): ResourceUi {
        val upgrade = if (storageUnlocked && r in Res.stored) {
            val list = costs(storageCost(r))
            StorageUi(nextStorage(r), list, list.all { it.enough })
        } else {
            null
        }
        return ResourceUi(
            res = r,
            amount = amount(r),
            storage = storage(r),
            perSecond = perSecond(r),
            visible = resourceVisible(r),
            storageUpgrade = upgrade,
            machines = machines.filter { machineVisible(it) }.map(::machine),
        )
    }

    val byResource = Content.machines.filter { it.group == Group.Resource }.groupBy { it.produces }

    var code = 0
    val techs = Content.techs.mapNotNull { def ->
        code++
        if (!techVisible(def.id)) return@mapNotNull null
        val cost = techCost(def.id)
        TechUi(
            id = def.id,
            code = "R-%02d".format(code),
            name = def.name,
            desc = def.desc,
            cost = cost,
            affordable = science >= cost,
            level = level(def.id),
            maxLevel = def.maxLevel,
            repeatable = def.repeatable,
        )
    }

    val rocketState = when {
        rocketLaunched -> RocketState.Launched
        rocket >= 1 -> RocketState.OnPad
        else -> RocketState.NotBuilt
    }
    val space = SpaceUi(
        fuel = resource(Res.RocketFuel, Content.machines.filter { it.group == Group.Fuel }),
        fuelOn = rocketFuelToggled,
        rocket = rocketState,
        rocketCosts = costs(Content.rocketCost),
        canBuildRocket = canBuildRocket(),
        canLaunch = canLaunch(),
        planets = Content.planets.map { p ->
            PlanetUi(
                id = p.id,
                name = p.name,
                desc = p.desc,
                region = p.region,
                fuel = p.fuel,
                resources = p.resources,
                visible = planetVisible(p),
                explored = isExplored(p),
                canExplore = !p.laterStage && canExplore(p),
                laterStage = p.laterStage,
            )
        },
    )
    val location = when {
        Content.planets.any { it.region == Region.Outer && !it.laterStage && isExplored(it) } -> "Outer Sol"
        Content.planets.any { isExplored(it) } -> "Inner Sol"
        rocketLaunched -> "Orbit"
        else -> "Earth"
    }

    return GameUi(
        resources = Res.stored.map { resource(it, byResource[it].orEmpty()) },
        energy = resource(Res.Energy, Content.machines.filter { it.group == Group.Energy }),
        batteries = Content.machines.filter { it.group == Group.Battery && machineVisible(it) }.map(::machine),
        science = resource(Res.Science, emptyList()),
        space = space,
        labs = Content.machines.filter { it.group == Group.Science && machineVisible(it) }.map(::machine),
        techs = techs,
        completed = Content.techs.filter { !it.repeatable && researched(it.id) }.map { it.name },
        researchUnlocked = researchUnlocked,
        energyUnlocked = energyUnlocked,
        spaceUnlocked = spaceUnlocked,
        charcoalOn = charcoalToggled,
        gridOn = !energyLock,
        energyLow = energyLow,
        energyOut = energyOutput(0.1),
        energyUse = energyUse(),
        canDestroy = researched("unlockDestruction"),
        timePlayed = timePlayed,
        location = location,
    )
}
