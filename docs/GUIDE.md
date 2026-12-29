# Dropamarine field guide

How raids and invasions work in detail. The [README](../README.md) covers installation, a quick start and the controls.

## Start a battle

Extract the complete ZIP into the game's mods directory. Enable Dropamarine in the launcher and restart the game.

* Choose **Consider your military options**, then **Invade [colony] (Dropamarine)** with Nexerelin or **Launch ground invasion** in vanilla. Defeat active orbital stations and fleets that oppose the landing. Nearby ships that decline combat can stay in orbit. Bring marines and food. Hidden markets, gas giants and player colonies are excluded. Vanilla requires hostile relations. Nexerelin allows you to confirm hostilities before attacking an eligible faction.
* **Invade [colony] (Nexerelin)** opens Nexerelin's own ground battle. If you have already started that attack and no one has deployed or taken casualties, choose **Switch invasion to Dropamarine** in military options. Only deploying releases the troops Nexerelin reserved. Backing out of planning leaves that attack intact. Finish or withdraw from an active battle in Nexerelin before starting another one.
* Choose a force, click **Deploy** or press **Enter**, then issue orders while paused. Try **A** followed by a click on the street near an objective, then **Space** to start. A large force splits into three wings that advance by separate routes. Right-click an industry to approach and capture it. Use **A** then click the building itself to damage it.

## Read fleet strength

The encounter screen shows ship count and deployment points (DP) beside each fleet name. When space permits, **Held in reserve** also shows DP by class. After a battle, each section shows its own total. Ships listed in multiple sections count once toward the fleet total.

Carriers (CV) count once, regardless of hull size. The other classes are battleships (BB), battlecruisers (BC), other capitals (CAP), cruisers (CA), destroyers (DD), frigates (FF), civilian ships (CIV), stations (STN) and other ships (AUX). The fleet total uses each ship's modified deployment cost and excludes fighter wings, mothballed hulls and the disabled or destroyed section. Ground deployment limits are separate.

## Lead a raid

1. Under **Consider your military options**, choose **Launch a raid**. Pick valuables or disruption, assign marines to your objectives and click **Select**. Choose **1. Launch raid (Dropamarine)** to open the landing planner. **Auto-resolve raid** and the covert story point option both skip tactical combat.
2. Bring marines, food and an active ship. Deploy a force and click an objective in the right panel to locate it. Press **G** for a squad assault or send troops yourself. The first guards are already at the windows. The rest of the garrison can counterattack.
3. Capture a gold site to secure its objectives. For sabotage, you can also attack the building with **A** and inflict half its maximum health in damage. Objectives sharing one facility are secured together. Objectives without a local source use HQ. An off-map industry uses the port if there is one, otherwise HQ.
4. Press **X** or click **Extract** in the command bar to review the secured targets, survivors and time to reach a pickup pad. Choose **1. Extract [Enter]** to commit or **2. Keep fighting [Esc]** to cancel. Confirming locks in your completed targets.
5. Choose **Raid results**, then **Continue**. Bring back at least one survivor to receive the completed objectives through the game's usual raid results. You can leave early with part of the haul. Empty-handed withdrawals and total losses earn no objectives.

In vanilla and Nexerelin, you can raid eligible colonies and stations with their own markets. A station raid takes place on its industrial deck. A station guarding a planet can still allow a quick raid on the colony while blocking an invasion. Finish an ongoing Nexerelin ground battle first.

The target keeps its owner. Raids use the original objective assignments, reward calculations and mission callbacks. Your fleet pays for casualties, equipment losses, food and any fuel or supplies spent on fleet support. Deploying incurs the regular raid cooldown, local alarm and reputation consequences even if you withdraw. Leaving before deployment costs nothing.

## Landing ships

The pads on the left show the names and hulls of up to three ships from your fleet. Ground support ships take priority over transports and liners. If none are available, freighters carry the troops. A fleet with neither uses its active ship with the most spare berths. Ties follow fleet order. Mothballed ships, allies, fighters and stations stay out of the landing force.

One ship uses the center pad and two use the outer pads. Reinforcements return on the same ships. Landing does not remove a ship from your fleet or change its readiness. The deployment limits for marines, equipment and food still apply.

## Fleet support

After landing in a raid or invasion, press **B**. Each order shows the responding ship, its cost and how many ships are ready. If all are rearming, the timer shows when the first ship will be ready. Hover over an order to see its rearm time.

Choose an order and click within 22 cells of friendly troops. Airdrops have a longer reach. Hold **Shift** as you click or finish dragging to keep the order selected while another ship can answer. You can mark several targets while paused. Right-click, **Esc** or **B** ends targeting and leaves accepted orders in place.

| Ship | Order | Cargo per use | Rearm | Effect |
| --- | --- | --- | --- | --- |
| Carrier with a combat wing | Air strike **[C]** | 10 fuel | 35s | After one second, the wing strafes the marked lane or drops three bombs. Drag from the center to aim the run, or click for a horizontal pass. |
| Cruiser or capital warship | Orbital fire **[O]** | 25 fuel | 45s | One shell hits after three seconds. Aim inside a hostile building to damage it. Capital ships fire a heavier shell. |
| Destroyer | Jam defenses **[J]** | 3 supplies | 28s | Brackets mark eligible vehicles, turrets and drone operators. After one second, the pulse disables drones, vehicle weapons and turrets for five seconds. Infantry keep their guns. If all targets leave before the pulse, the ship stays ready and spends nothing. |
| Frigate | Smoke screen **[S]** | 2 supplies | 20s | After one second, smoke protects exposed infantry for nine seconds. They take 30% less damage from direct fire originating outside the screen. Smoke adds nothing to existing cover and offers no protection from flames or blasts. |
| Troop transport or ground support ship | Airdrop **[D]** | 6 fuel + 2 supplies | 30s | Lands eight reserve marines after three seconds. They use 8 DP, eat normal rations and need to extract with everyone else. |

**Each ship rearms independently.** You can keep calling for support as long as you have ready ships and cargo. With ten ready cruisers, one orbital order leaves nine ready to fire immediately. Each ship's timer starts when you give the order and advances in battle time. A ship that can both bombard and launch fighters shares one timer across those roles. The fleet prefers a dedicated cruiser for bombardment to keep the carrier available.

**Fuel and supplies** shown in the panel exclude cargo reserved for pending orders. The fleet spends that cargo once when the action takes effect, even if a strike misses or you later withdraw. An aborted order releases the reservation. Loot from the current raid becomes available after the battle.

**Orbital targeting.** The inner ring marks the lethal area for exposed enemy marines at impact. Damage falls toward the outer edge. Armor and cover can help units survive. The garrison sees the three-second warning. Marines look for cover, militia scatter later, tanks reverse and mechs sidestep. Lead a moving column or suppress defenders to slow their escape. The battle log reports kills for shells that land together. Orbital defenses can prevent bombardment even when a quick raid is allowed.

**Airdrops.** Mark clear ground within 26 cells of your troops or 18 cells of a secured, uncontested site. Keep enemies at least six cells away until touchdown. If the zone closes or a regular wave takes the last reserves or DP, the transport turns back without spending cargo. **Drop more troops [R]** still uses the regular landing pads and normal deployment limits. Support cooldowns and cargo costs do not apply to these waves.

## Battlefield overview

Click a site in the right panel to inspect it. **Home** restores the overview and its side panels. Zoom in to see the individual troops, tracked hulls and turrets. Cyan marks your troops and orange marks the garrison.

The battlefield reads Starsector's fonts directly from the installed game. Orbitron labels the controls and headings, Insignia displays descriptions and tooltips, and Victor marks objectives and troop counts on the map. The interface selects font sizes to match your display scale. Yellow numbers, underlined letters and bracketed keys show shortcuts. Hover over an objective to check its condition and capture progress.

Press **T** to inspect terrain. Red marks blocked ground and blue marks infantry-only passages. Hover over a position to see nearby lines of sight in cyan. Gold marks positions with cover against fire from your cursor. The overlay follows the current battlefield, including destroyed terrain. The preview covers the nearest 22 cells. Actual weapon range varies.

Roads connect compound gates, with a second approach from the landing zone. Rocky and wooded ridges block movement and direct fire. Use the shoulders for cover, flank through gaps or break the ridge with heavy fire.

## Taking a district

Select troops and press **G** to put them under squad command. Infantry form squads of up to eight and armor forms groups of up to three. A gold chevron marks a selected leader at close zoom. The orange strip above it shows suppression. Incoming fire and casualties can break a squad, turning the chevron orange as survivors fall back to regroup. A manual order takes the selected units out of squad command.

Squads gather along the approach to a target before launching together. One fire team covers the other as it moves. Leaders seek positions that protect their troops while giving them a shot. Squads secure a captured site and leave a guard when they can spare one. Watch the arrows on the map for enemy reserves moving to retake ground.

Squads on both sides weigh exposure when choosing a route around a ridge. A bend in the order arrow shows the flank they chose. Destroying the ridge can open a shorter approach. Garrison troops can wait in cover and hold fire until your column crosses their sights. During a raid, a triggered ambush or a secured target can send defenders toward the route back to your ships. Watch for contact markers and keep a squad covering the way home.

Tanks and mechs spread into staggered ranks at their destination. They queue for narrow gaps, give each other room to turn and take separate firing positions. When a building falls, armor with a queued capture order advances onto the newly cleared ground.

Under **Advance [G]**, a stalled vehicle can peel off to find another firing angle. A badly damaged vehicle under fire can reverse toward cover. To order demolition and capture together, select armor, press **Breach [V]** and click an enemy facility. Only the selected tanks and mechs receive this order. Right-click or press **Esc** to cancel targeting. For a clean capture, send infantry through the doors instead.

**Right-click a building** to send infantry through the doors. Pairs stack at thresholds, check opposite corners and spread out to the windows. Armor stays outside. Press **I** to inspect the rooms. Window cover reduces small-arms damage. Flames, rockets and shells spread inside a room, and a collapsing building can injure everyone in it.

Outnumber the enemy in the capture area and clear hostile infantry from the objective building. The flag falls to neutral before it rises for the new owner. Neutral sites have no active turrets. A gold center mark on the capture bar means both sides are present. In invasions, holding more than half the objectives after the first minute drains enemy morale. The same rule applies to your force.

## Fleet and reserves

During combat, click **Drop more troops [R]** next to **Hold**. The battle pauses while you choose the next wave. Click **Drop troops** or press **Enter** to land the selected units, give them orders and press **Space** to resume. **Back to fight**, **R** or **Esc** cancels a pending wave and restores the previous pause state while you still have troops in the field.

The button shows free deployment points and how many marines can land. If a wave cannot land, check the reason shown there. Securing sites can raise the deployment limit. Reinforcements stop when you confirm withdrawal or extraction.

| Unit | Marines | Heavy Armaments | Deployment points |
| --- | ---: | ---: | ---: |
| Marine | 1 | 0 | 1 |
| Heavy infantry | 1 | 1 | 2 |
| Tank | 3 | 5 | 10 |
| Assault mech | 1 | 10 | 15 |
| Heavy mech | 2 | 20 | 30 |

Choose **Mixed**, **Armor** or **Infantry** for each wave. A preset replaces the pending selection. You can edit it before deploying. **Armor** spends as many available deployment points as possible on tanks and mechs, favoring an even split of points when several mixes fit. With 450 DP, 65 marines, 275 armaments and 7 food, for example, you can land 15 tanks, 10 assault mechs and 5 heavy mechs.

Armor can capture objectives from the perimeter. Enemy infantry inside a building can stop a capture. Send an infantry wave to preserve the facility, or use **A + click** to demolish it and **Shift + right-click** to queue an advance into the ruins. Damaging industries can disrupt production after the battle.

Food costs one unit per ten personnel, rounded up across all waves. Deploying one marine and then nine more costs one food in total. There is no ongoing supply drain. The campaign stays paused. Troops and equipment are reserved from cargo as they land. On exit, losses and food are deducted once. Survivors and their gear remain in the fleet.

The planner's **Garrison** total counts everyone on the ground and in reserve. Marines include vehicle crews. Militia appear separately and fire more slowly. Nexerelin's combat strength figures give different weights to militia, marines and heavy units, so they can differ from this headcount.

Both armies share a cap of 1,000 active units. Larger garrisons keep the rest in reserve. Relative strength and objective control determine each side's share of 1,000 deployment points, ranging from 400 to 600. Your fleet strength counts the most DP your marines can crew, equip and feed across all waves. Stockpiled weapons beyond that point give no advantage. Losing territory can delay reinforcements without removing units already deployed.

Hover over the deployment bar for the breakdown. Ground support ships and the fleet's planetary operations bonuses improve your side's strength. The colony's increased readiness after raids counts for the defenders. Neither bonus creates troops. Surviving marines gain campaign experience from fighting, with smaller rewards for a failed assault. Plunder uses Starsector's raid experience rules.

## Weapons

Each unit carries a ground version of a Starsector weapon. Which one depends on its place in the squad.

| Unit | Weapons |
| --- | --- |
| Marine | Machine gun or pulse rifle. Two Annihilator rockets per five marines and one anti-armor drone per eight |
| Heavy infantry | Heavy machine gun, flamethrower or heavy blaster. One anti-armor drone per five |
| Tank | Hellbore cannon or Mark IX autocannon, plus a coaxial gun |
| Assault mech | Assault chaingun or pulse laser and 4 Swarmer missiles |
| Heavy mech | High intensity laser or plasma cannon and 2 Harpoon missiles |

Missile racks are finite for both sides. Gunners look for tanks and mechs beyond three cells, wait for a clear shot and launch one round at a time. Other launchers give that round time to reach the same target. Marine rockets lead a moving vehicle and fly straight. Mech missiles track their targets. Guns keep working after the last launch. Machine guns and flames work well against infantry, and flames ignore cover.

**Anti-armor drones** deploy automatically outdoors on both sides. Keep the operator within 10 cells of a tank or mech with a clear line of sight for 0.8 seconds. Use attack-move or hold position. A move order, suppression or loss of sight breaks the lock. Your drones stand down when you withdraw.

Only one drone can lock onto a vehicle at once. Each carries three single-target pulses and needs six seconds to recharge between locks. A full set of hits takes 78 HP off an 800 HP tank for a marine drone or 102 HP for a heavy infantry drone. Hover over a soldier to check its charges or the unit card to check the whole force. Drones count as equipment and take no extra DP. Militia carry none.

**Countering drones.** Keep heavy infantry outdoors within three cells of your armor with a clear view of the vehicle. Use hold or attack-move. An escort automatically draws one pulse into a gold decoy, spending the drone's charge without damaging the vehicle. Both the escort and the protected vehicle need 12 seconds to rearm. Extra escorts cannot chain decoys on the same tank. Hover over selected armor to check protection. Suppression, a move order or withdrawal stops escorts from deploying decoys.

For a push into a defended street, open **Fleet support [B]** and use **Jam defenses [J]** on the marked operators. The pulse takes one second to arrive, so call it before moving into drone range. It breaks active locks without spending a drone charge.

Hover over a unit card during combat to check the ammunition remaining for that type on the ground. Zoom in and hover over a selected unit to check its individual loadout. While paused, you can also inspect unselected units. At close range, empty rails darken and badly damaged vehicles trail smoke.

## Objects and cover

Walls, containers, sheds and bunkers stop everyone until they are shot down. Sandbags, barriers, crates and fences stop only infantry, and tanks and mechs flatten them along with lamps and cars. Infantry takes cover behind objects under fire, which stops about 40% of small arms damage. Fuel tanks burn for a moment, then explode and set off their neighbors.

## Destructible terrain

Select tanks or mechs, press **A** and click a civilian building, depot or outcrop. Repeated hits collapse it and open a route through the rubble. Larger buildings take more. Nearby heavy impacts also count. These obstacles cannot be captured. Market industries use their own health and campaign disruption rules.

Pedestrians seek shelter when the landing starts. Cars keep to their own lane, queue behind each other and turn back at a blockage. They brake or reverse near troops. Armor can crush parked and moving cars, and shell impacts can ignite them. Watch for falling trees on Frostline and Verdant Gap. Wrecks, fallen trees and ruined buildings remain for the battle. The renderer keeps the latest 768 craters and 2,560 track marks. Scenery resets between battles.

## Reading the garrison

On the overview, check the heading above the garrison roster. Hover there or over the enemy morale bar for a briefing. A colony's faction, military facilities, stability and available forces influence its commander's approach.

| Commander | What to expect |
| --- | --- |
| Aggressive | Early counterattacks from forward positions |
| Defensive | Extra protection around headquarters and strongpoints |
| Mobile | Armor waiting near the center to respond on either flank |
| Attritional | Longer holds in cover and counterattacks on lightly held ground |

Reserves can split between threatened sites. Drawing defenders toward one objective can still open another, but check where their armor goes before committing.

For 60 campaign days after an attack the same garrison can remember the busiest approach and the facility that took the most pressure. It can move ambushes and patrols, post guards, or set up crushable sandbags near that route. Try a different landing approach on your next raid. This uses existing forces and leaves the city layout intact. New owners do not inherit the report.

## Withdrawal and extraction

Open the preview with **Extract [X]** in a raid or **Withdraw [Esc]** in an invasion. Cyan lines show sample routes back to occupied pads. Red marks show current enemy fire lanes. **Fastest [F]** is the default. **Safer [D]** looks for a detour with less exposure and adjusts the pickup timer for the trip. The estimate uses current positions. Enemy patrols can move.

With a ready frigate and **2 supplies**, press **S** to mark a stretch of the infantry route in yellow for smoke. **2** or **Esc** cancels the preview without spending supplies or changing orders. Press **1** or **Enter** to commit. The frigate lays the screen automatically.

Once you confirm, every surviving unit heads for a ship. Pending support orders other than smoke are canceled and attack wings break off their runs. You cannot issue new support orders, cancel extraction, redirect troops or send another wave.

The map and minimap mark the occupied pads in cyan. Troops can board at any of these pads. Crossing the edge of the landing area or reaching an empty pad leaves them on the field. Infantry leave their buildings, vehicles stop firing, and all queued orders and group assignments clear. You can still move the camera, pause and change speed. **L** centers the camera on the unit with the longest estimated trip back.

Even on a clear field, survivors must reach the exit. The timer allows for the slowest unit’s route around obstacles. Enemy troops and turrets can still fire. Ships depart as soon as everyone boards or time runs out. Stranded marines and their equipment count as losses. The results list those left behind separately from those who boarded.

## Invasion outcomes

Fresh invasions use Nexerelin's defender counts for that colony, including recent losses. Switching an uncommitted invasion uses the troops Nexerelin already assigned, including any adjustments for unit sizes and militia defections. Standalone play estimates a comparable garrison from market size, stability, military facilities, defenses and local supplies.

Stability influences starting morale. The battlefield uses the colony's industries as objectives and its conditions to select the terrain. Both forces are visible throughout. Hold more units near an objective than the enemy to take it. Defenders guard sites and counterattack. Captures and casualties reduce morale. Taking every objective forces surrender. There is no time limit.

After winning, choose an outcome, then click **Confirm**. Annex the colony, transfer it to a non-hostile faction with a market, liberate a known former owner, plunder goods or leave the colony with its current owner. Standalone play remembers ownership from the first assault. With Nexerelin enabled, Dropamarine checks invasion eligibility and ongoing ground battles, looks up the original owner and uses Nexerelin's conquest routine for ownership changes.

Deploying starts hostilities through Starsector's reputation system. Switching an uncommitted Nexerelin invasion carries over the reputation cost already paid. Nexerelin records a repelled invasion in its failure count and clears that count on conquest. Voluntary withdrawal leaves the count alone.

After an invasion victory, **Plunder** leaves ownership unchanged. Click the raid priority above the outcomes to split the loot effort evenly or favor supplies, food or heavy armaments. Unavailable goods lose their share to the remaining targets. Starsector calculates the loot and temporary market shortages, increases resistance to repeat raids and reports the raid to campaign listeners, including Nexerelin.

Once troops land, even a withdrawal costs food and casualties, causes unrest and reputation loss, and starts the raid cooldown. With Nexerelin enabled, both invasion modes share garrison damage and recovery. A new owner starts with a quarter-strength garrison. Standalone garrisons recover over 60 campaign days. Damage can disrupt eligible industries for 15 to 180 days. Existing longer disruptions are preserved. Protected industries are exempt.
