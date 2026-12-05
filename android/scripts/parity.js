// Plays the original web game in headless Chromium with simple bots and records what they did
// and snapshots of the game state. The Kotlin ParityTest replays the same actions on the port
// and checks every snapshot matches exactly.
//
// Two games are recorded, each on a fresh page:
//   earth - the first hour or so, with odd moments (toggles, scrapping, long gaps)
//   space - a longer game with big time jumps that builds a rocket and explores the Solar System
//
// Usage (from the repo root, needs Playwright):
//   node android/scripts/parity.js > android/app/src/test/resources/parity.json
const path = require('path')
const { chromium } = require('playwright')

async function record(browser, scenario) {
    const page = await browser.newPage()
    // fixedUpdate normally runs from setInterval on the clock; the bot drives it instead.
    await page.addInitScript(() => {
        window.setInterval = () => 0
    })
    await page.route(/^https?:/, route => route.abort())
    await page.goto('file://' + path.resolve(__dirname, '../../index.html'))
    await page.waitForFunction(() => window.Game && Game.tech && Game.tech.entries.unlockStorage, null, { timeout: 30000 })

    const out = await page.evaluate(scenario => {
        const D = 0.1
        const earth = ['metal', 'gem', 'wood', 'charcoal', 'oil', 'silicon']
        const space = ['lunarite', 'methane', 'titanium', 'gold', 'silver', 'hydrogen', 'helium', 'ice']
        const stored = [...earth, ...space]
        const machines = ['miner', 'gemMiner', 'woodcutter', 'lab', 'woodburner', 'charcoalEngine', 'pump',
            'solarPanel', 'heavyDrill', 'advancedDrill', 'laserCutter', 'pumpjack', 'furnace', 'labT2', 'labT3', 'labT4',
            'moonWorker', 'moonDrill', 'vacuum', 'suctionExcavator', 'explorer', 'lunariteDrill', 'droid', 'destroyer',
            'scout', 'spaceLaser', 'blowtorch', 'scorcher', 'collector', 'magnet', 'drone', 'tanker', 'icePick', 'iceDrill',
            'methaneStation', 'fusionReactor', 'battery', 'batteryT2', 'batteryT3', 'batteryT4',
            'chemicalPlant', 'oxidisation', 'hydrazine']
        const fn = id => window['get' + id[0].toUpperCase() + id.slice(1)]
        const actions = []
        const snapshots = []
        let tick = 0

        const step = delta => {
            refreshPerSec(delta)
            gainResources(delta)
            fixStorageRounding()
        }
        const log = a => actions.push([tick, a])
        // Each action is logged only if it changed something, so failed attempts aren't replayed.
        const tryAct = (label, f, probe) => {
            const before = probe()
            f()
            if (probe() !== before) log(label)
        }
        const snapshot = () => {
            const s = { tick }
            for (const r of [...stored, 'energy', 'science', 'rocketFuel']) {
                s[r] = window[r]
                s[r + 'ps'] = window[r + 'ps']
            }
            for (const r of stored) s[r + 'Storage'] = window[r + 'Storage']
            for (const m of machines) s[m] = window[m]
            for (const t in Game.tech.entries) {
                const e = Game.tech.entries[t]
                if (e.current > 0) s['tech.' + t] = e.current
            }
            s.energyLow = energyLow
            s.rocket = rocket
            s.rocketLaunched = rocketLaunched
            s.explored = explored.join(',')
            s.resourcesUnlocked = resourcesUnlocked.join(',')
            snapshots.push(s)
        }
        const upgradeStorage = r => {
            if (window[r] >= window[r + 'Storage']) {
                const f = window['upgrade' + r[0].toUpperCase() + r.slice(1) + 'Storage']
                tryAct('storage:' + r, f, () => window[r + 'Storage'])
            }
        }
        const buyTechs = list => {
            for (const t of list) {
                const e = Game.tech.entries[t]
                if (!e.unlocked && t !== 'efficiencyResearch') continue
                tryAct('tech:' + t, () => purchaseTech(t), () => e.current)
            }
        }

        let ticks
        if (scenario === 'earth') {
            ticks = 30000
            const earthMachines = machines.slice(0, 16)
            const tier2 = ['heavyDrill', 'advancedDrill', 'laserCutter', 'pumpjack', 'furnace']
            const techs = ['unlockStorage', 'unlockBasicEnergy', 'unlockOil', 'unlockMachines', 'unlockSolar',
                'upgradeResourceTech', 'unlockSolarSystem', 'unlockLabT2', 'upgradeEngineTech', 'unlockDestruction',
                'unlockLabT3', 'upgradeSolarTech', 'efficiencyResearch']
            const producerOf = { collector: 'hydrogen', drone: 'helium', icePick: 'ice' }
            const cap = { lab: 25, labT2: 20, labT3: 10, labT4: 3 }
            for (tick = 0; tick < ticks; tick++) {
                // Click for resources early on, as a player would.
                if (tick < 4000 && tick % 4 === 0) {
                    for (const r of ['metal', 'gem', 'wood']) tryAct('gain:' + r, () => gainResource(r), () => window[r])
                    if (Game.tech.isPurchased('unlockBasicEnergy') && tick % 8 === 0) {
                        tryAct('gain:charcoal', () => gainResource('charcoal'), () => window.charcoal)
                    }
                    if (Game.tech.isPurchased('unlockOil')) tryAct('gain:oil', () => gainResource('oil'), () => window.oil)
                }
                buyTechs(techs)
                if (Game.tech.isPurchased('unlockStorage')) for (const r of earth.slice(0, 5)) upgradeStorage(r)
                for (const m of earthMachines) {
                    if (window[m] >= (cap[m] || 30)) continue
                    if (tier2.includes(m)) {
                        if (!Game.tech.isPurchased('unlockMachines')) continue
                        if (energyps < 6 && m !== 'pumpjack') continue
                    }
                    if ((m === 'charcoalEngine' || m === 'woodburner') && !Game.tech.isPurchased('unlockBasicEnergy')) continue
                    if (m === 'pump' && !Game.tech.isPurchased('unlockOil')) continue
                    if (m === 'solarPanel' && !Game.tech.isPurchased('unlockSolar')) continue
                    if (m === 'labT2' && !Game.tech.isPurchased('unlockLabT2')) continue
                    if (m === 'labT3' && !Game.tech.isPurchased('unlockLabT3')) continue
                    tryAct('buy:' + m, fn(m), () => window[m])
                }
                // A few odd moments: switching things off, destroying machines, long gaps.
                if (tick === 12000 || tick === 12600) tryAct('toggleCharcoal', toggleCharcoal, () => charcoalToggled)
                if (tick === 15000 || tick === 15300) tryAct('toggleEnergy', toggleEnergy, () => globalEnergyLock)
                if (tick === 16000) {
                    tryAct('destroy:charcoalEngine', () => destroyMachine('charcoalEngine'), () => window.charcoalEngine)
                    tryAct('destroy:miner', () => destroyMachine('miner'), () => window.miner)
                }
                if (tick === 20000) { log('step:3600'); step(3600) }
                if (tick === 25000) {
                    log('offline:7200')
                    refreshPerSec(1); gainResources(7200); fixStorageRounding()
                }
                step(D)
                if ((tick + 1) % 500 === 0) snapshot()
            }
        } else {
            ticks = 40000
            const techs = ['unlockStorage', 'unlockBasicEnergy', 'unlockOil', 'unlockMachines', 'unlockSolar',
                'upgradeResourceTech', 'unlockSolarSystem', 'unlockLabT2', 'upgradeEngineTech', 'unlockDestruction',
                'unlockLabT3', 'upgradeSolarTech', 'unlockBatteries', 'unlockRocketFuelT2', 'unlockBatteriesT2',
                'unlockRocketFuelT3', 'efficiencyResearch', 'unlockBatteriesT3']
            // [machine, resource it makes, energy it needs, cap]
            const producers = [
                ['miner', 'metal', 0, 40], ['gemMiner', 'gem', 0, 40], ['woodcutter', 'wood', 0, 40],
                ['woodburner', 'charcoal', 0, 12], ['pump', 'oil', 0, 40],
                ['heavyDrill', 'metal', 2, 40], ['advancedDrill', 'gem', 2, 40], ['laserCutter', 'wood', 4, 40],
                ['pumpjack', 'oil', 4, 40], ['furnace', 'charcoal', 3, 12],
                ['moonWorker', 'lunarite', 0, 25], ['moonDrill', 'lunarite', 20, 20],
                ['vacuum', 'methane', 0, 40], ['suctionExcavator', 'methane', 16, 20],
                ['explorer', 'titanium', 0, 15], ['lunariteDrill', 'titanium', 13, 20],
                ['droid', 'gold', 0, 12], ['destroyer', 'gold', 19, 20],
                ['scout', 'silver', 0, 12], ['spaceLaser', 'silver', 24, 20],
                ['blowtorch', 'silicon', 0, 15], ['scorcher', 'silicon', 18, 20],
                ['collector', 'hydrogen', 0, 12], ['magnet', 'hydrogen', 63, 10],
                ['drone', 'helium', 0, 12], ['tanker', 'helium', 72, 10],
                ['icePick', 'ice', 0, 6], ['iceDrill', 'ice', 83, 10],
            ]
            const producerOf = { collector: 'hydrogen', drone: 'helium', icePick: 'ice' }
            const cap = { lab: 30, labT2: 20, labT3: 15, solarPanel: 120, charcoalEngine: 20, methaneStation: 40,
                fusionReactor: 20, collector: 12, drone: 12, icePick: 6, battery: 4, batteryT2: 2, batteryT3: 1, chemicalPlant: 40, oxidisation: 20, hydrazine: 5 }
            const planets = ['Moon', 'Venus', 'Mars', 'AsteroidBelt', 'WonderStation', 'Jupiter', 'Saturn', 'Pluto',
                'KuiperBelt', 'SolCenter']
            const unlocked = r => earth.slice(0, 3).includes(r) ||
                (r === 'oil' && Game.tech.isPurchased('unlockOil')) ||
                (r === 'charcoal' && Game.tech.isPurchased('unlockBasicEnergy')) ||
                resourcesUnlocked.indexOf(r + 'Nav') >= 0
            const buy = m => { if (window[m] < (cap[m] || 30)) tryAct('buy:' + m, fn(m), () => window[m]) }

            for (tick = 0; tick < ticks; tick++) {
                if (tick < 3000 && tick % 4 === 0) {
                    for (const r of ['metal', 'gem', 'wood']) tryAct('gain:' + r, () => gainResource(r), () => window[r])
                    if (Game.tech.isPurchased('unlockBasicEnergy') && tick % 8 === 0) {
                        tryAct('gain:charcoal', () => gainResource('charcoal'), () => window.charcoal)
                    }
                    if (Game.tech.isPurchased('unlockOil')) tryAct('gain:oil', () => gainResource('oil'), () => window.oil)
                }
                // A handful of clicks on each new space resource, so its first machines come sooner.
                if (tick % 10 === 0) {
                    for (const r of space.concat(['silicon'])) {
                        if (unlocked(r) && window[r] < 40) tryAct('gain:' + r, () => gainResource(r), () => window[r])
                    }
                }
                // The page refreshes every cost once a second; fuel machines are otherwise only
                // repriced when one is bought, so scrapping one would leave a stale price.
                updateFuelProductionCost()
                buyTechs(techs)
                if (resourcesUnlocked.indexOf('batteries') >= 0) {
                    buy('battery')
                    if (resourcesUnlocked.indexOf('batteriesT2') >= 0) buy('batteryT2')
                    if (resourcesUnlocked.indexOf('batteriesT3') >= 0) buy('batteryT3')
                }
                // Outer planet machines first: they cost more than storage would let pile up otherwise.
                for (const m of ['collector', 'drone', 'icePick']) if (unlocked(producerOf[m])) buy(m)
                if (Game.tech.isPurchased('unlockStorage')) for (const r of stored) if (unlocked(r)) upgradeStorage(r)

                // Labs, then power, then production; machines that need power only while there is spare.
                buy('lab')
                if (Game.tech.isPurchased('unlockLabT2')) buy('labT2')
                if (Game.tech.isPurchased('unlockLabT3')) buy('labT3')
                if (Game.tech.isPurchased('unlockBasicEnergy') && charcoalps > 2) buy('charcoalEngine')
                if (Game.tech.isPurchased('unlockSolar')) buy('solarPanel')
                if (resourcesUnlocked.indexOf('methanePower') >= 0 && methaneps > 8) buy('methaneStation')
                if (resourcesUnlocked.indexOf('fusionPower') >= 0 && ((hydrogenps > 12 && heliumps > 12) || hydrogen > 1000000)) buy('fusionReactor')
                for (const [m, r, e, c] of producers) {
                    if (!unlocked(r) || window[m] >= c) continue
                    if (r === 'charcoal' && !Game.tech.isPurchased('unlockBasicEnergy')) continue
                    if (e > 0 && (!Game.tech.isPurchased('unlockMachines') || energyps < e + 1)) continue
                    tryAct('buy:' + m, fn(m), () => window[m])
                }

                // The space programme.
                if (Game.tech.isPurchased('unlockSolarSystem')) {
                    if (oilps > 25 && charcoalps > 25) buy('chemicalPlant')
                    if (resourcesUnlocked.indexOf('rocketFuelT2') >= 0 && ((oilps > 110 && charcoalps > 110) || oil > 1000000)) buy('oxidisation')
                    if (resourcesUnlocked.indexOf('rocketFuelT3') >= 0 && (methaneps > 530 || methane > 1000000)) buy('hydrazine')
                    if (!rocketLaunched) {
                        if (rocket === 0) tryAct('rocket', getRocket, () => rocket)
                        tryAct('launch', launchRocket, () => rocketLaunched)
                    } else {
                        for (const p of planets) {
                            if (buttonsHidden.indexOf('explore' + p) >= 0) continue
                            if (p !== 'Moon' && p !== 'Venus' && p !== 'Mars' && p !== 'AsteroidBelt' &&
                                explored.indexOf('asteroidBelt') < 0) break
                            if (p === 'SolCenter' && explored.indexOf('kuiperBelt') < 0) break
                            tryAct('explore:' + p, () => explore(p), () => explored.length)
                            break
                        }
                    }
                }

                if (tick === 9000 || tick === 9200) tryAct('toggleRocketFuel', toggleRocketFuel, () => rocketFuelToggled)
                if (tick === 21000) tryAct('destroy:chemicalPlant', () => destroyMachine('chemicalPlant'), () => window.chemicalPlant)
                if (tick === 24000 || tick === 24100) tryAct('toggleEnergy', toggleEnergy, () => globalEnergyLock)
                // Long stretches away from the game, as on a phone.
                if (tick % 2500 === 2499) { log('step:1800'); step(1800) }
                // A windfall late on, so the expensive machines (fusion, batteries, hydrazine) get built.
                if (tick === 33000) {
                    log('grant')
                    for (const r of stored) {
                        window[r + 'Storage'] = 10000000
                        window[r + 'NextStorage'] = 20000000
                        window[r] = 10000000
                    }
                    science += 5000000
                }
                if (tick === 30000) {
                    log('offline:14400')
                    refreshPerSec(1); gainResources(14400); fixStorageRounding()
                }
                step(D)
                if ((tick + 1) % 500 === 0) snapshot()
            }
        }
        tick = ticks
        snapshot()
        // The web game's own export of the final state, for the import test.
        const save = LZString.compressToBase64(JSON.stringify(Game.save()))
        return { ticks, actions, snapshots, save }
    }, scenario)
    await page.close()
    return out
}

;(async () => {
    const browser = await chromium.launch()
    const runs = {}
    for (const s of ['earth', 'space']) runs[s] = await record(browser, s)

    // LZString round trip check data for the Kotlin port.
    const page = await browser.newPage()
    await page.route(/^https?:/, route => route.abort())
    await page.goto('file://' + path.resolve(__dirname, '../../index.html'))
    await page.waitForFunction(() => window.LZString, null, { timeout: 30000 })
    const lz = await page.evaluate(() => {
        const text = JSON.stringify({ metal: 12.5, name: 'Space Company ☄', list: [1, 2, 3], nested: { a: 'aaaaaaaaaaaaaaaaaaaa' } })
        return { text, base64: LZString.compressToBase64(text) }
    })
    await browser.close()
    process.stdout.write(JSON.stringify({ delta: 0.1, runs, lz }))
})()
