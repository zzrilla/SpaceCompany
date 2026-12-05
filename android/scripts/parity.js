// Plays the original web game in headless Chromium with a simple bot and records what it did
// and snapshots of the game state. The Kotlin ParityTest replays the same actions on the port
// and checks every snapshot matches exactly.
//
// Usage (from the repo root, needs Playwright):
//   node android/scripts/parity.js > android/app/src/test/resources/parity.json
const path = require('path')
const { chromium } = require('playwright')

;(async () => {
    const browser = await chromium.launch()
    const page = await browser.newPage()
    // fixedUpdate normally runs from setInterval on the clock; the bot drives it instead.
    await page.addInitScript(() => {
        window.setInterval = () => 0
    })
    await page.route(/^https?:/, route => route.abort())
    await page.goto('file://' + path.resolve(__dirname, '../../index.html'))
    await page.waitForFunction(() => window.Game && Game.tech && Game.tech.entries.unlockStorage, null, { timeout: 30000 })

    const out = await page.evaluate(() => {
        const D = 0.1
        const TICKS = 30000
        const earth = ['metal', 'gem', 'wood', 'charcoal', 'oil']
        const machines = ['miner', 'gemMiner', 'woodcutter', 'lab', 'woodburner', 'charcoalEngine', 'pump',
            'solarPanel', 'heavyDrill', 'advancedDrill', 'laserCutter', 'pumpjack', 'furnace', 'labT2', 'labT3', 'labT4']
        const tier2 = ['heavyDrill', 'advancedDrill', 'laserCutter', 'pumpjack', 'furnace']
        const techs = ['unlockStorage', 'unlockBasicEnergy', 'unlockOil', 'unlockMachines', 'unlockSolar',
            'upgradeResourceTech', 'unlockSolarSystem', 'unlockLabT2', 'upgradeEngineTech', 'unlockDestruction',
            'unlockLabT3', 'upgradeSolarTech', 'efficiencyResearch']
        const cap = { lab: 25, labT2: 20, labT3: 10, labT4: 3 }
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
            for (const r of [...earth, 'energy', 'science']) {
                s[r] = window[r]
                s[r + 'ps'] = window[r + 'ps']
            }
            for (const r of earth) s[r + 'Storage'] = window[r + 'Storage']
            for (const m of machines) s[m] = window[m]
            for (const t in Game.tech.entries) {
                const e = Game.tech.entries[t]
                if (e.current > 0) s['tech.' + t] = e.current
            }
            s.energyLow = energyLow
            snapshots.push(s)
        }

        for (tick = 0; tick < TICKS; tick++) {
            // Click for resources early on, as a player would.
            if (tick < 4000 && tick % 4 === 0) {
                for (const r of ['metal', 'gem', 'wood']) tryAct('gain:' + r, () => gainResource(r), () => window[r])
                if (Game.tech.isPurchased('unlockBasicEnergy') && tick % 8 === 0) {
                    tryAct('gain:charcoal', () => gainResource('charcoal'), () => window.charcoal)
                }
                if (Game.tech.isPurchased('unlockOil')) tryAct('gain:oil', () => gainResource('oil'), () => window.oil)
            }
            for (const t of techs) {
                const e = Game.tech.entries[t]
                if (!e.unlocked && t !== 'efficiencyResearch') continue
                tryAct('tech:' + t, () => purchaseTech(t), () => e.current)
            }
            if (Game.tech.isPurchased('unlockStorage')) {
                for (const r of earth) {
                    if (window[r] >= window[r + 'Storage']) {
                        const f = window['upgrade' + r[0].toUpperCase() + r.slice(1) + 'Storage']
                        tryAct('storage:' + r, f, () => window[r + 'Storage'])
                    }
                }
            }
            for (const m of machines) {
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
        tick = TICKS
        snapshot()

        // LZString round trip check data for the Kotlin port.
        const sample = JSON.stringify({ metal: 12.5, name: 'Space Company ☄', list: [1, 2, 3], nested: { a: 'aaaaaaaaaaaaaaaaaaaa' } })
        // The web game's own export of the final state, for the import test.
        const save = LZString.compressToBase64(JSON.stringify(Game.save()))
        return { delta: D, ticks: TICKS, actions, snapshots, save, lz: { text: sample, base64: LZString.compressToBase64(sample) } }
    })
    process.stdout.write(JSON.stringify(out))
    await browser.close()
})()
