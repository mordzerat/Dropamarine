# Dropamarine

**[Download Dropamarine 0.3.15](https://github.com/mordzerat/Dropamarine/releases/download/v0.3.15/Dropamarine-0.3.15.zip)** · **Starsector 0.98.5a-RC10** · [Release notes](https://github.com/mordzerat/Dropamarine/releases/tag/v0.3.15)

Command marines, heavy infantry, tanks and mechs in real time. Raid a colony for specific objectives and get your troops back to the ships, or invade and fight for control of the planet.

Dropamarine works in the vanilla campaign and with [Nexerelin](https://fractalsoftworks.com/forum/index.php?topic=9175.0). You can choose between Dropamarine and Nexerelin's ground battles for each invasion.

![Tanks and mechs cover marines at Frostline's spaceport. The fleet support panel shows five available ships, strike costs and fuel remaining.](docs/battle.png)

[Install](#install) · [First battle](#your-first-battle) · [Fleet support](#fleet-support) · [Units](#units) · [Controls](#controls) · [Questions](#questions)

## What it adds

| | Without Nexerelin | With Nexerelin |
| --- | --- | --- |
| **Raids** | **Launch raid (Dropamarine)** opens tactical planning for colonies and stations with their own markets | The same |
| **Invasions** | **Launch ground invasion** adds planetary conquest to the vanilla campaign | **Invade [colony] (Dropamarine)** appears alongside Nexerelin's own invasion |
| **Garrison** | Estimated from the colony's size, stability and defenses | Nexerelin's own defender counts |
| **Conquest** | Annex, transfer, liberate, plunder or leave | The same choices, using Nexerelin's rules for changing ownership |

- **Battlefields built from the colony.** Its industries become the objectives, and its conditions set the terrain.
- **Fleet strength.** Compare ship counts and total deployment points (DP) directly on the encounter screen. The panel also shows DP by class when space permits.
- **Infantry and armor.** Infantry clear buildings room by room. Tanks and mechs hold the streets or bring the walls down.
- **Up to 1,000 units.** Give orders yourself or let squads advance on their own. You can pause at any time.
- **Extraction.** When you withdraw, troops stop fighting and head for the ships. They have to reach one of the occupied pads marked in cyan. Anyone left behind is lost.

## Install

The [Starsector release announcement](https://fractalsoftworks.com/2026/11/11/starsector-0-98-5a-release/) lists **0.98.5a**. The exact game build required by this mod is **0.98.5a-RC10**. Nexerelin is optional.

1. Download [Dropamarine-0.3.15.zip](https://github.com/mordzerat/Dropamarine/releases/download/v0.3.15/Dropamarine-0.3.15.zip) from the release assets. It includes the compiled mod and its source.
2. With Starsector closed, extract the ZIP into the game's `mods` folder. Check that `mods/Dropamarine/mod_info.json` exists.
3. Enable **Dropamarine** in the launcher and start the game.

This is a development build. Try it in a disposable campaign first.

## Your first battle

Bring marines, food and at least one active ship. Heavy armaments let you field heavy infantry, tanks and mechs.

**To raid a colony or station**, open **Consider your military options**, then **Launch a raid**. Assign marines to your objectives and click **Select**. Choose **1. Launch raid (Dropamarine)** on the confirmation screen. Capture a gold site, press **X** and get at least one marine back to the ships.

**To invade a planet**, defeat any station or fleet blocking the landing. Under **Consider your military options**, choose **Launch ground invasion**, or **Invade [colony] (Dropamarine)** with Nexerelin. Take every objective or break the garrison's morale to win.

### Deploy and command your troops

1. Choose **Mixed**, **Armor** or **Infantry**, then press **Enter** to land. The battle starts paused with your troops selected.
2. Press **G** to let squads advance on their own, or right-click a building to capture it.
3. Press **Space** to start. Use **R** for another wave or **B** to call your fleet.

Leaving the planning screen before you deploy costs nothing. The [field guide](docs/GUIDE.md) covers tactics, reserves, extraction and the campaign consequences.

## Fleet support

Press **B** after landing in a raid or invasion. Pick an order, then click the battlefield. The panel shows the responding ship, available fuel and cooldowns. Right-click or press **Esc** to cancel targeting.

| Order | Ship | Cost | Effect |
| --- | --- | --- | --- |
| **Air strike [C]** | Carrier with a combat wing | 10 fuel | Drag to aim a strafing or bombing run. Click for a horizontal pass. |
| **Orbital fire [O]** | Cruiser or capital warship | 25 fuel | Hit troops or a structure with one shell after three seconds. Orbital defenses can block this even when a quick raid is allowed. |
| **Jam defenses [J]** | Destroyer | No fuel | Silence the highlighted enemy vehicles and turrets for five seconds. If every target leaves before the pulse, you get the call back. |
| **Smoke screen [S]** | Frigate | No fuel | For nine seconds, exposed infantry inside take 30% less direct fire from outside the screen. Flames and blasts still get through. |
| **Airdrop [D]** | Troop transport or ground support ship | 8 reserve marines, 8 DP and normal rations | Mark clear ground near your troops or a secured site. Keep it clear of enemies for three seconds. |

Your fleet shares **three calls per battle**. Wait 20 seconds between calls and 45 seconds before using the same ship again. A ready specialist gets priority, so a cruiser can fire while your carrier stays available. Strikes spend fuel once when they fire. Canceled strikes cost nothing.

**Drop more troops [R]** still uses the regular landing pads and spends no support calls. See the [field guide](docs/GUIDE.md#fleet-support) for targeting ranges and drop zone rules.

## Units

| Unit | Marines | Heavy armaments | Deployment points | Weapons |
| --- | ---: | ---: | ---: | --- |
| Marine | 1 | 0 | 1 | Machine gun, pulse rifle or Annihilator rockets |
| Heavy infantry | 1 | 1 | 2 | Heavy machine gun, flamethrower or heavy blaster |
| Tank | 3 | 5 | 10 | Hellbore cannon or Mark IX autocannon, plus a coaxial gun |
| Assault mech | 1 | 10 | 15 | Assault chaingun or pulse laser, plus Swarmer missiles |
| Heavy mech | 2 | 20 | 30 | High intensity laser or plasma cannon, plus Harpoon missiles |

Each side can have 400 to 600 deployment points on the ground, depending on relative strength and the objectives it holds.

## Controls

| Action | Input |
| --- | --- |
| Add or remove units | Left-click a unit card to add, right-click to remove. Shift changes 10, Ctrl changes 50 |
| Fill or land the force | M for Mixed, A for Armor, N for Infantry, C to clear. Enter deploys the wave |
| Leave before landing | 1 or Esc |
| Select troops | Click or drag a box. Shift adds to selection. Ctrl+A selects all |
| Set or recall a group | Ctrl+1 through Ctrl+9 to set, then press the number or click its button |
| Move, capture or focus fire | Right-click terrain, a building or an enemy |
| Attack move or target a building | A, then click |
| Advance in autonomous squads | G |
| Cycle interiors, roofs and automatic cutaways | I |
| Inspect movement, sight and cover | T, then move the cursor |
| Extract from a raid | X, then 1 or Enter to confirm. Cancel with 2 or Esc |
| Queue orders | Hold Shift while issuing an order |
| Hold position | H |
| Call reinforcements | Drop more troops or R, then Enter to deploy |
| Call fleet support | B after landing, choose an order, then click the map. Right-click or Esc cancels targeting |
| Pause or change speed | Space to pause, F to toggle 1× and 3× |
| Move the camera | Arrow keys, middle-drag, mouse wheel to zoom, click or drag the minimap, Home for the whole map |
| Send troops far away | Right-click the minimap |
| Withdraw from battle | Withdraw or Esc, then 1 or Enter to confirm. Cancel with 2 or Esc |
| Locate the last returning unit | L during withdrawal or extraction |

## Questions

**Does it replace Nexerelin's ground battles?**
No. You choose between them for each invasion. If you have opened a Nexerelin invasion but nobody has landed yet, you can still switch it to Dropamarine.

**Do I have to fight every raid in real time?**
No. Choose **Auto-resolve raid** for the usual campaign outcome. The covert story point option also uses the game's automatic resolution.

**Which colonies can I invade?**
Hidden markets, gas giants and your own colonies are excluded. Without Nexerelin, you must be hostile to the owner. With it, Nexerelin's rules decide who can be invaded.

**What happens if I retreat?**
Confirming withdrawal locks troop orders. You can follow the last returning unit with **L**. A raid still pays for the objectives you secured if at least one marine boards a ship before the deadline.

## More

| Document | What is in it |
| --- | --- |
| [Field guide](docs/GUIDE.md) | Raids, invasions, squads, terrain, reserves and outcomes in detail |
| [Development](docs/DEVELOPMENT.md) | Building, testing, packaging, artwork and sound |
| [Contributing](CONTRIBUTING.md) | How to help, and the agreement that goes with it |
| [Notice](NOTICE.md) | Copyright and the additional license terms |

## License

Copyright (C) 2026 mordzerat. Dropamarine is free software under the [GNU Affero General Public License, version 3](LICENSE), with an exception that allows combining it with Starsector and Nexerelin. You may use, change and pass it on. If you give a changed version to others, you must offer them its source under the same license. [NOTICE.md](NOTICE.md) has the details.

Dropamarine is an unofficial mod. Starsector and its assets belong to Fractal Softworks, and Nexerelin belongs to its authors.
