package com.spacecompany.game

/**
 * Content for stage 1 (Earth), ported from the web game's variable.js, resources.js,
 * science.js, data/resourceData.js and data/techData.js. Ids match the web save keys so
 * saves move between the two versions.
 */
enum class Res(val id: String, val title: String) {
    Energy("energy", "Energy"),
    Oil("oil", "Oil"),
    Metal("metal", "Metal"),
    Gem("gem", "Gems"),
    Charcoal("charcoal", "Charcoal"),
    Wood("wood", "Wood"),
    Science("science", "Science");

    companion object {
        fun of(id: String) = entries.first { it.id == id }

        /** Earth resources with storage, in the web game's sidebar order. */
        val earth = listOf(Metal, Gem, Wood, Charcoal, Oil)
    }
}

/** Which part of the game a machine belongs to; drives where it is listed. */
enum class Group { Energy, Science, Resource }

class MachineDef(
    val id: String,
    val name: String,
    val desc: String,
    val group: Group,
    /** The resource this machine produces, or null for energy producers. */
    val produces: Res?,
    /** 1 = always available, 2 = needs Resource Machines. */
    val tier: Int,
    /** Base costs, in the web game's display order. */
    val cost: List<Pair<Res, Double>>,
    /** Energy used per second (tier 2 machines). */
    val energyUse: Double = 0.0,
)

class TechDef(
    val id: String,
    val name: String,
    val desc: String,
    val cost: Double,
    /** Max purchases; -1 for unlimited. */
    val maxLevel: Int = 1,
    /** Unlocked at the start of a new game. */
    val startUnlocked: Boolean = false,
    /** Techs this one makes visible when bought. */
    val newTechs: List<String> = emptyList(),
    /** Entries pushed into the web save's resourcesUnlocked / tabsUnlocked lists. */
    val newResources: List<String> = emptyList(),
    val newTabs: List<String> = emptyList(),
    /** Repeatable upgrade, revealed once science passes its first cost. */
    val repeatable: Boolean = false,
)

object Content {
    const val STORAGE_START = 50.0
    const val ENERGY_BASE_STORAGE = 100000.0

    val machines: List<MachineDef> = listOf(
        // Energy
        MachineDef(
            "charcoalEngine", "Charcoal Engine", "Burns Charcoal to produce a steady source of Energy.",
            Group.Energy, null, 1, listOf(Res.Metal to 50.0, Res.Gem to 25.0),
        ),
        MachineDef(
            "solarPanel", "Solar Panel", "Produces Energy from sunlight, without needing any fuel.",
            Group.Energy, null, 1, listOf(Res.Metal to 30.0, Res.Gem to 35.0),
        ),
        // Oil
        MachineDef(
            "pump", "Small Pump", "Pumps Oil up from the ground.",
            Group.Resource, Res.Oil, 1, listOf(Res.Metal to 60.0, Res.Gem to 20.0),
        ),
        MachineDef(
            "pumpjack", "Pumpjack", "Large machines that extract much more Oil, powered by Energy.",
            Group.Resource, Res.Oil, 2, listOf(Res.Oil to 50.0, Res.Gem to 85.0, Res.Metal to 250.0), energyUse = 4.0,
        ),
        // Metal
        MachineDef(
            "miner", "Miner", "Build a pickaxe for your miner.",
            Group.Resource, Res.Metal, 1, listOf(Res.Metal to 10.0, Res.Wood to 5.0),
        ),
        MachineDef(
            "heavyDrill", "Heavy Drill", "Heavy Drills mine Metal at mass.",
            Group.Resource, Res.Metal, 2, listOf(Res.Metal to 160.0, Res.Gem to 60.0, Res.Oil to 50.0), energyUse = 2.0,
        ),
        // Gems
        MachineDef(
            "gemMiner", "Gem Miner", "Build a pickaxe for your gem miner.",
            Group.Resource, Res.Gem, 1, listOf(Res.Metal to 15.0, Res.Gem to 10.0),
        ),
        MachineDef(
            "advancedDrill", "Advanced Drill", "Advanced Drills mine Gems faster than by hand.",
            Group.Resource, Res.Gem, 2, listOf(Res.Metal to 120.0, Res.Gem to 200.0, Res.Oil to 60.0), energyUse = 2.0,
        ),
        // Charcoal
        MachineDef(
            "woodburner", "Woodburner", "Burns Wood into Charcoal.",
            Group.Resource, Res.Charcoal, 1, listOf(Res.Metal to 10.0, Res.Wood to 5.0),
        ),
        MachineDef(
            "furnace", "Furnace",
            "Electric heaters turn Wood into Charcoal. The extra heat makes the process more efficient.",
            Group.Resource, Res.Charcoal, 2, listOf(Res.Metal to 80.0, Res.Wood to 40.0, Res.Oil to 100.0), energyUse = 3.0,
        ),
        // Wood
        MachineDef(
            "woodcutter", "Woodcutter", "Build an axe for your woodcutter.",
            Group.Resource, Res.Wood, 1, listOf(Res.Metal to 10.0, Res.Wood to 5.0),
        ),
        MachineDef(
            "laserCutter", "Laser Cutter", "Laser Cutters cut through trees quickly.",
            Group.Resource, Res.Wood, 2, listOf(Res.Metal to 50.0, Res.Gem to 90.0, Res.Oil to 40.0), energyUse = 4.0,
        ),
        // Science
        MachineDef(
            "lab", "Home Science Kit", "A small kit for doing experiments at home.",
            Group.Science, Res.Science, 1, listOf(Res.Metal to 20.0, Res.Gem to 15.0, Res.Wood to 10.0),
        ),
        MachineDef(
            "labT2", "High School Science", "A school laboratory with proper equipment.",
            Group.Science, Res.Science, 2, listOf(Res.Metal to 1000.0, Res.Gem to 200.0, Res.Wood to 500.0),
        ),
        MachineDef(
            "labT3", "University Laboratory", "A research university, staffed by real scientists.",
            Group.Science, Res.Science, 3, listOf(Res.Metal to 17000.0, Res.Gem to 4700.0, Res.Wood to 9600.0),
        ),
        // The web game builds this cost from 37,000 Gems although its page says 370,000.
        MachineDef(
            "labT4", "Scientific Observatory", "Observatories study the stars your company will reach.",
            Group.Science, Res.Science, 4, listOf(Res.Metal to 610000.0, Res.Gem to 37000.0, Res.Wood to 926000.0),
        ),
    )

    val machine: Map<String, MachineDef> = machines.associateBy { it.id }

    val techs: List<TechDef> = listOf(
        TechDef(
            "unlockStorage", "Storage Upgrades",
            "Build storage upgrades to raise the most of each resource you can hold at once.",
            5.0, startUnlocked = true, newTechs = listOf("unlockOil"),
        ),
        TechDef(
            "unlockBasicEnergy", "Basic Energy Production",
            "Produce power from steam engines, using Charcoal made from Wood.",
            20.0, startUnlocked = true,
            newTechs = listOf("unlockSolar", "unlockMachines", "upgradeEngineTech"),
            newResources = listOf("energyNav", "charcoalNav"),
        ),
        TechDef(
            "unlockOil", "Oil Processing",
            "Extract Oil from the ground. It fuels advanced machines that gather resources.",
            30.0, newResources = listOf("oilNav"),
        ),
        TechDef(
            "unlockSolar", "Solar Panels",
            "Solar Panels make Energy without fuel, but more slowly than other sources.",
            50.0, newTechs = listOf("upgradeSolarTech"),
        ),
        TechDef(
            "unlockMachines", "Resource Machines",
            "Machines gather far more than simple methods but need a constant supply of Energy.",
            100.0, newTechs = listOf("unlockSolarSystem", "upgradeResourceTech", "unlockDestruction"),
        ),
        TechDef(
            "unlockDestruction", "Destruction of Machines",
            "Lets you dismantle machines, for when you lack the Energy to run them.",
            500.0,
        ),
        TechDef(
            "upgradeResourceTech", "Upgrade Resource Technology",
            "Doubles what your resource machines produce for each unit of Energy.",
            300.0,
        ),
        TechDef(
            "upgradeEngineTech", "Upgrade Engine Technology",
            "Charcoal Engines produce 4 Energy per second instead of 2.",
            1000.0,
        ),
        TechDef(
            "upgradeSolarTech", "Upgrade Solar Technology",
            "Solar Panels produce 3 Energy per second instead of 1.5.",
            5000.0, newTechs = listOf("unlockBatteries"),
        ),
        TechDef(
            "unlockSolarSystem", "Space",
            "Space travel: launch rockets and open a whole new field of research.",
            500.0, newTechs = listOf("unlockLabT2", "unlockRocketFuelT2"), newTabs = listOf("solarSystemTab"),
        ),
        TechDef(
            "unlockLabT2", "Tier 2 Science",
            "Increase your science production drastically.",
            500.0, newTechs = listOf("unlockLabT3"),
        ),
        TechDef(
            "unlockLabT3", "Tier 3 Science",
            "The third tier of science production, far beyond the previous ones.",
            3000.0, newTechs = listOf("unlockLabT4"),
        ),
        TechDef(
            "unlockLabT4", "Tier 4 Science",
            "The fourth tier of science production, ten times the previous tier.",
            50000000.0,
        ),
        TechDef(
            "efficiencyResearch", "Resource Efficiency",
            "Increases resource income by 1% per purchase.",
            100000.0, maxLevel = -1, repeatable = true,
        ),
        TechDef(
            "scienceEfficiencyResearch", "Science Efficiency",
            "Increases science production by 2% per purchase.",
            10000000.0, maxLevel = -1, repeatable = true,
        ),
        TechDef(
            "energyEfficiencyResearch", "Energy Efficiency",
            "Machines use 1% less Energy per purchase.",
            10000000.0, maxLevel = 25, repeatable = true,
        ),
        TechDef(
            "batteryEfficiencyResearch", "Battery Efficiency",
            "Increases Energy storage by 1% per upgrade.",
            100000000.0, maxLevel = 200, repeatable = true,
        ),
    )

    val tech: Map<String, TechDef> = techs.associateBy { it.id }

    /** Storage upgrades that cost Metal besides the resource itself (Metal / 2.5). */
    val storageNeedsMetal = setOf(Res.Oil, Res.Gem, Res.Charcoal, Res.Wood)
}
