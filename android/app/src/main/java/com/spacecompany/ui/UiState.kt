package com.spacecompany.ui

import androidx.compose.runtime.Immutable
import com.spacecompany.game.Content
import com.spacecompany.game.Game
import com.spacecompany.game.Group
import com.spacecompany.game.MachineDef
import com.spacecompany.game.Res

/** Immutable view of the game published to the UI after every update. */
@Immutable
data class GameUi(
    val resources: List<ResourceUi>,
    val energy: ResourceUi,
    val science: ResourceUi,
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
            costs = cost,
            affordable = cost.all { it.enough },
            canDestroy = def.group != Group.Science && canDestroy(def.id),
        )
    }

    fun resource(r: Res, machines: List<MachineDef>): ResourceUi {
        val upgrade = if (storageUnlocked && r in Res.earth) {
            val (own, metal) = storageCost(r)
            val list = buildList {
                add(CostUi(r, own, amount(r) >= own))
                if (metal > 0) add(CostUi(Res.Metal, metal, amount(Res.Metal) >= metal))
            }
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

    return GameUi(
        resources = Res.earth.map { resource(it, byResource[it].orEmpty()) },
        energy = resource(Res.Energy, Content.machines.filter { it.group == Group.Energy }),
        science = resource(Res.Science, emptyList()),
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
    )
}
