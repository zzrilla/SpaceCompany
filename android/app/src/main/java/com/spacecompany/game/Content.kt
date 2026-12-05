package com.spacecompany.game

/**
 * Content for Earth and the Solar System, ported from the web game's variable.js, resources.js,
 * solarSystem.js, science.js, data/resourceData.js and data/techData.js. Ids match the web save keys so
 * saves move between the two versions.
 */
enum class Res(val id: String, val title: String) {
    Energy("energy", "Energy"),
    Oil("oil", "Oil"),
    Metal("metal", "Metal"),
    Gem("gem", "Gems"),
    Charcoal("charcoal", "Charcoal"),
    Wood("wood", "Wood"),
    Silicon("silicon", "Silicon"),
    Lunarite("lunarite", "Lunarite"),
    Methane("methane", "Methane"),
    Titanium("titanium", "Titanium"),
    Gold("gold", "Gold"),
    Silver("silver", "Silver"),
    Hydrogen("hydrogen", "Hydrogen"),
    Helium("helium", "Helium"),
    Ice("ice", "Ice"),
    Science("science", "Science"),
    RocketFuel("rocketFuel", "Rocket Fuel");

    companion object {
        fun of(id: String) = entries.first { it.id == id }

        /** Resources with storage, by region, in the web game's sidebar order. */
        val earth = listOf(Metal, Gem, Wood, Charcoal, Oil, Silicon)
        val inner = listOf(Lunarite, Methane, Titanium, Gold, Silver)
        val outer = listOf(Hydrogen, Helium, Ice)
        val stored = earth + inner + outer

        /** Resources found off Earth (and Silicon, which needs Mars' Titanium): shown once explored. */
        val explorable = listOf(Silicon) + inner + outer
    }
}

/** Which part of the game a machine belongs to; drives where it is listed. */
enum class Group { Energy, Battery, Science, Resource, Fuel }

class MachineDef(
    val id: String,
    val name: String,
    val desc: String,
    val group: Group,
    /** The resource this machine produces, or null for energy producers. */
    val produces: Res?,
    /** 1 = basic, 2 = needs Energy (and, on Earth, Resource Machines). */
    val tier: Int,
    /** Base costs, in the web game's display order. */
    val cost: List<Pair<Res, Double>>,
    /** Energy used per second (tier 2 machines). */
    val energyUse: Double = 0.0,
    /** Paid by subtracting directly, as the web game's labs and fuel machines are. */
    val directCost: Boolean = false,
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
        MachineDef(
            "methaneStation", "Methane Power Station", "Burns powerful Methane from Venus to satisfy all your power needs.",
            Group.Energy, null, 1, listOf(Res.Lunarite to 110.0, Res.Titanium to 90.0),
        ),
        MachineDef(
            "fusionReactor", "Fusion Reactor",
            "Fuses light atomic nuclei into heavier ones, the reaction that powers stars.",
            Group.Energy, null, 1, listOf(Res.Lunarite to 30000.0, Res.Titanium to 20000.0, Res.Silicon to 15000.0),
        ),
        // Batteries
        MachineDef(
            "battery", "Battery", "Raises Energy storage by 50,000.",
            Group.Battery, null, 1, listOf(Res.Metal to 50000.0, Res.Gem to 50000.0, Res.Lunarite to 30000.0),
        ),
        MachineDef(
            "batteryT2", "T2 Battery", "Raises Energy storage by 500,000.",
            Group.Battery, null, 2, listOf(Res.Metal to 550000.0, Res.Gem to 550000.0, Res.Lunarite to 330000.0),
        ),
        MachineDef(
            "batteryT3", "T3 Battery", "Raises Energy storage by 5,000,000.",
            Group.Battery, null, 3, listOf(Res.Metal to 5500000.0, Res.Gem to 5500000.0, Res.Lunarite to 3300000.0),
        ),
        MachineDef(
            "batteryT4", "T4 Battery", "Raises Energy storage by 50,000,000.",
            Group.Battery, null, 4, listOf(Res.Metal to 55000000.0, Res.Gem to 55000000.0, Res.Lunarite to 33000000.0),
        ),
        // Silicon
        MachineDef(
            "blowtorch", "Empowered Blowtorch",
            "Instantly turns sand into Silicon, on a small scale. Building one takes off-world materials.",
            Group.Resource, Res.Silicon, 1, listOf(Res.Titanium to 30.0, Res.Lunarite to 150.0),
        ),
        MachineDef(
            "scorcher", "Seaside Scorcher", "Almost melts stretches of beach to get Silicon at a larger scale.",
            Group.Resource, Res.Silicon, 2, listOf(Res.Oil to 1600.0, Res.Gem to 1200.0, Res.Lunarite to 500.0), energyUse = 18.0,
        ),
        // Lunarite
        MachineDef(
            "moonWorker", "Native Moon Worker", "Bribe local workers to mine your Lunarite.",
            Group.Resource, Res.Lunarite, 1, listOf(Res.Gem to 500.0),
        ),
        MachineDef(
            "moonDrill", "Low-Gravity Drill", "These drills practically float.",
            Group.Resource, Res.Lunarite, 2, listOf(Res.Oil to 400.0, Res.Gem to 600.0, Res.Metal to 1000.0), energyUse = 20.0,
        ),
        // Methane
        MachineDef(
            "vacuum", "Vacuum Cleaner", "Sucks in Methane and cleans the planet at the same time.",
            Group.Resource, Res.Methane, 1, listOf(Res.Gem to 500.0, Res.Lunarite to 50.0),
        ),
        MachineDef(
            "suctionExcavator", "Suction Excavator", "Sucks more than anything.",
            Group.Resource, Res.Methane, 2, listOf(Res.Oil to 600.0, Res.Gem to 800.0, Res.Lunarite to 100.0), energyUse = 16.0,
        ),
        // Titanium
        MachineDef(
            "explorer", "Explorer", "Explorers search the surface of Mars for Titanium uncovered by its winds.",
            Group.Resource, Res.Titanium, 1, listOf(Res.Gem to 1000.0),
        ),
        MachineDef(
            "lunariteDrill", "Lunarite Drill", "Powerful enough to mine Titanium out of the Martian crust.",
            Group.Resource, Res.Titanium, 2, listOf(Res.Oil to 1000.0, Res.Gem to 800.0, Res.Lunarite to 200.0), energyUse = 13.0,
        ),
        // Gold
        MachineDef(
            "droid", "Rocket Droid", "Powered by Methane, this droid scouts the asteroids for Gold deposits.",
            Group.Resource, Res.Gold, 1, listOf(Res.Methane to 50.0, Res.Lunarite to 200.0),
        ),
        MachineDef(
            "destroyer", "Asteroid Destroyer", "Mines through asteroids to find Gold, far better than a droid.",
            Group.Resource, Res.Gold, 2, listOf(Res.Oil to 1000.0, Res.Gem to 1500.0, Res.Lunarite to 500.0), energyUse = 19.0,
        ),
        // Silver
        MachineDef(
            "scout", "Scout Ship", "Searches the asteroid field for Silver embedded in the rock.",
            Group.Resource, Res.Silver, 1, listOf(Res.Titanium to 20.0, Res.Lunarite to 100.0),
        ),
        MachineDef(
            "spaceLaser", "Interplanetary Laser", "Cuts through asteroids to reach the Silver in their cores.",
            Group.Resource, Res.Silver, 2, listOf(Res.Oil to 1200.0, Res.Gem to 900.0, Res.Lunarite to 350.0), energyUse = 24.0,
        ),
        // Hydrogen
        MachineDef(
            "collector", "Hydrogen Collector", "Travels around Jupiter gathering Hydrogen to bring back to Earth.",
            Group.Resource, Res.Hydrogen, 1, listOf(Res.Titanium to 4800.0, Res.Lunarite to 6000.0),
        ),
        MachineDef(
            "magnet", "Gaseous Magnet", "Draws Hydrogen in to raise the amount collected.",
            Group.Resource, Res.Hydrogen, 2, listOf(Res.Gold to 6600.0, Res.Titanium to 9600.0, Res.Lunarite to 10800.0), energyUse = 63.0,
        ),
        // Helium
        MachineDef(
            "drone", "Helium Drone", "Finds spots rich in Helium on Saturn and slowly mines them.",
            Group.Resource, Res.Helium, 1, listOf(Res.Silicon to 6000.0, Res.Lunarite to 8400.0),
        ),
        MachineDef(
            "tanker", "Helium Tanker", "Carries large loads of Helium from Saturn to Earth.",
            Group.Resource, Res.Helium, 2, listOf(Res.Silicon to 8400.0, Res.Titanium to 10200.0, Res.Lunarite to 12600.0), energyUse = 72.0,
        ),
        // Ice
        MachineDef(
            "icePick", "Ice Pickaxe", "The simplest, cheapest and slowest way of mining frozen water.",
            Group.Resource, Res.Ice, 1, listOf(Res.Gem to 19300.0, Res.Lunarite to 17800.0),
        ),
        MachineDef(
            "iceDrill", "Ice Drill", "Gathers far more Ice than a pickaxe, but runs on electricity.",
            Group.Resource, Res.Ice, 2, listOf(Res.Silicon to 19600.0, Res.Titanium to 21200.0, Res.Lunarite to 23900.0), energyUse = 83.0,
        ),
        // Rocket fuel
        MachineDef(
            "chemicalPlant", "Chemical Plant", "Makes Rocket Fuel automatically from Oil and Charcoal.",
            Group.Fuel, Res.RocketFuel, 1, listOf(Res.Metal to 1000.0, Res.Gem to 750.0, Res.Oil to 500.0), directCost = true,
        ),
        MachineDef(
            "oxidisation", "Oxidisation Chamber", "Makes Rocket Fuel faster and more efficiently than chemical plants.",
            Group.Fuel, Res.RocketFuel, 2, listOf(Res.Metal to 12000.0, Res.Gem to 8300.0, Res.Oil to 6800.0), directCost = true,
        ),
        MachineDef(
            "hydrazine", "Hydrazine Catalyst",
            "Speeds up the reactions that make Rocket Fuel, using greenhouse gases such as Methane.",
            Group.Fuel, Res.RocketFuel, 3, listOf(Res.Titanium to 140000.0, Res.Silicon to 96300.0, Res.Gold to 78600.0), directCost = true,
        ),
        // Science
        MachineDef(
            "lab", "Home Science Kit", "A small kit for doing experiments at home.",
            Group.Science, Res.Science, 1, listOf(Res.Metal to 20.0, Res.Gem to 15.0, Res.Wood to 10.0), directCost = true,
        ),
        MachineDef(
            "labT2", "High School Science", "A school laboratory with proper equipment.",
            Group.Science, Res.Science, 2, listOf(Res.Metal to 1000.0, Res.Gem to 200.0, Res.Wood to 500.0), directCost = true,
        ),
        MachineDef(
            "labT3", "University Laboratory", "A research university, staffed by real scientists.",
            Group.Science, Res.Science, 3, listOf(Res.Metal to 17000.0, Res.Gem to 4700.0, Res.Wood to 9600.0), directCost = true,
        ),
        // The web game builds this cost from 37,000 Gems although its page says 370,000.
        MachineDef(
            "labT4", "Scientific Observatory", "Observatories study the stars your company will reach.",
            Group.Science, Res.Science, 4, listOf(Res.Metal to 610000.0, Res.Gem to 37000.0, Res.Wood to 926000.0), directCost = true,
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
            "unlockRocketFuelT2", "Oxidisation",
            "Oxidisation is a more efficient process for making Rocket Fuel.",
            450000.0, newTechs = listOf("unlockRocketFuelT3"), newResources = listOf("rocketFuelT2"),
        ),
        TechDef(
            "unlockRocketFuelT3", "Hydrazine",
            "A Methane compound that speeds up Rocket Fuel production in a Hydrazine Catalyst.",
            3200000.0, newResources = listOf("rocketFuelT3"),
        ),
        TechDef(
            "unlockBatteries", "Tier 1 Batteries",
            "Batteries raise the amount of Energy you can store at once.",
            15000.0, newTechs = listOf("unlockBatteriesT2"), newResources = listOf("batteries", "energyStorageBox"),
        ),
        TechDef(
            "unlockBatteriesT2", "Tier 2 Batteries",
            "Tier 2 Batteries store far more Energy.",
            300000.0, newTechs = listOf("unlockBatteriesT3"), newResources = listOf("batteriesT2"),
        ),
        TechDef(
            "unlockBatteriesT3", "Tier 3 Batteries",
            "Tier 3 Batteries store far more Energy again.",
            3000000.0, newTechs = listOf("unlockBatteriesT4"), newResources = listOf("batteriesT3"),
        ),
        TechDef(
            "unlockBatteriesT4", "Tier 4 Batteries",
            "The largest batteries this side of the Sun.",
            30000000.0, newResources = listOf("batteriesT4"),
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

    /**
     * What a storage upgrade costs besides the resource itself, as a function of the current
     * storage: Metal for Earth resources, Lunarite for the rest, and Metal x4 for Lunarite.
     */
    fun storageExtra(r: Res): Res? = when (r) {
        Res.Oil, Res.Gem, Res.Charcoal, Res.Wood, Res.Lunarite -> Res.Metal
        in Res.stored -> if (r == Res.Metal) null else Res.Lunarite
        else -> null
    }

    fun storageExtraCost(r: Res, storage: Double): Double =
        if (r == Res.Lunarite) storage * 4 * 1 else storage / 2.5 * 1

    val planets: List<Planet> = listOf(
        Planet(
            "Moon", "The Moon", Region.Inner, 20.0, listOf(Res.Lunarite),
            "Our largest satellite holds plenty of Lunarite, left over from when it split from the Earth. " +
                "It is far stronger than Metal and goes into more advanced machines.",
        ),
        Planet(
            "Venus", "Venus", Region.Inner, 50.0, listOf(Res.Methane),
            "The hottest planet, thick with greenhouse gases. Its Methane powers a new kind of power station.",
        ),
        Planet(
            "Mars", "Mars", Region.Inner, 80.0, listOf(Res.Titanium, Res.Silicon),
            "Rusted red and rich in Titanium, which in turn lets you make Silicon on Earth and build Methane power stations.",
        ),
        Planet(
            "AsteroidBelt", "Asteroid Belt", Region.Inner, 200.0, listOf(Res.Gold, Res.Silver),
            "Nearly two million asteroids, where Gold and Silver are easier to reach than on Earth.",
        ),
        Planet(
            "WonderStation", "Wonder Station", Region.Inner, 500.0, emptyList(),
            "A vast, mysterious construct orbiting inside the Asteroid Belt.", laterStage = true,
        ),
        Planet(
            "Jupiter", "Jupiter", Region.Outer, 1000.0, listOf(Res.Hydrogen),
            "The largest of the four gas giants. Its Hydrogen feeds fusion power.",
        ),
        Planet(
            "Saturn", "Saturn", Region.Outer, 2000.0, listOf(Res.Helium),
            "Ringed and the least dense planet of all. You can find Helium here.",
        ),
        Planet(
            "Pluto", "Pluto", Region.Outer, 5000.0, listOf(Res.Ice),
            "A dwarf planet at the far reaches of the Solar System, covered almost entirely in ice.",
        ),
        Planet(
            "KuiperBelt", "Kuiper Belt", Region.Outer, 6000.0, emptyList(),
            "Beyond Pluto, a purple structure with a huge glass dome sits on one of the asteroids.", laterStage = true,
        ),
        Planet(
            "SolCenter", "Sol Center", Region.Outer, 7000.0, emptyList(),
            "A hidden scientific base.", laterStage = true,
        ),
    )

    val planet: Map<String, Planet> = planets.associateBy { it.id }

    /** The rocket: built once, launched with fuel, then reused by just refuelling. */
    val rocketCost = listOf(Res.Metal to 1200.0, Res.Gem to 900.0, Res.Oil to 1000.0)
    const val LAUNCH_FUEL = 20.0
}

enum class Region { Inner, Outer }

/**
 * A place the rocket can explore, as in solarSystem.js explore(). [id] is the web game's name
 * (the save keeps "explore" + id in buttonsHidden and the id with a lowercase first letter in explored).
 */
class Planet(
    val id: String,
    val name: String,
    val region: Region,
    val fuel: Double,
    val resources: List<Res>,
    val desc: String,
    /** Leads to content of a later stage (wonders, the Sol Center). */
    val laterStage: Boolean = false,
) {
    val key: String get() = id.substring(0, 1).lowercase() + id.substring(1)
}
