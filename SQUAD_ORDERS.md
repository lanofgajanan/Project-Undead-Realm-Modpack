# All /squad orders

Press **F9** or type `/squad` to open the field tablet. Type `/squad ` and press **Tab** to see the 48 orders. The **Orders** page searches syntax and descriptions. **Open in chat** fills in the order without sending it.

Use `<...>` for a required value and `[...]` for optional values. Omit the brackets. Tab after an order to see relevant IDs, names, roles or coordinates. An ID can be a unique UUID prefix of at least four characters. Use the tablet to select assets without IDs. **Flight control** is for officers and commanders, or the caller of their own prepaid flight. Higher ranks inherit lower ranks.

**Emergency pickup** uses a UH-60 Black Hawk for 72 company RC or one beacon. Run `/squad emergency` to return to base or `/squad emergency 120 -80` for a custom landing site. Prepaid equivalents are `/squad beacon` and `/squad beacon 120 -80`. The held item requires five seconds of continuous use. Direct commands dispatch immediately. Allow 20 seconds for preparation plus travel. Board within 60 seconds.

**Crew example** — `/squad squad <pmc> Raven`, then `/squad crew <pilot> <hull> pilot` with a separate pilot. Park at home with signal and fuel. Bring the unassigned squad within 12 blocks, then run `/squad insert <hull> Raven 120 -80`. Choose a clear site over 40 blocks from home.

**Help** — `/squad help` sends your location to officers. Use `/squad orders` for the directory.

## Tablet

| Order | Access | Effect |
|---|---|---|
| `/squad orders` | Anyone | Browse every order. Tab in chat suggests orders and arguments. |
| `/squad view <0-10>` | Anyone | Flights, company, crew, fleet, bank, support, relay, satellite, goal, jobs, orders. Starts at 0. |
| `/squad roster <2\|3>` | Anyone | Clear selection and list soldiers (2) or vehicles (3). |
| `/squad close` | Anyone | Stop tablet updates. Esc closes the screen. |

## Company

| Order | Access | Effect |
|---|---|---|
| `/squad create <name>` | Anyone | Start a company. Use 2–24 letters, digits, underscores or hyphens. |
| `/squad join <company>` | Invited | Accept a company invitation. |
| `/squad help` | Company | Send your position to online officers and commanders. |
| `/squad leave` | Company | Leave after operations end. The last commander must hand over first. |
| `/squad home` | Commander | Stand on a clear, level 9 by 9 pad in the Overworld to mark home. |
| `/squad invite <player>` | Commander | Invite an online player who has no company. |
| `/squad rank <member> <rank>` | Commander | Choose recruit, member, officer or commander. |
| `/squad handover <member>` | Commander | Promote this member to commander and step down to officer. |
| `/squad kick <member>` | Commander | Remove this member and their registered assets. |
| `/squad disband <name>` | Commander | Type the exact company name. No balance, holds or live operations. |

## Soldiers and vehicles

| Order | Access | Effect |
|---|---|---|
| `/squad select <id>` | Member | Inspect a soldier or vehicle. Tab shows callsigns. |
| `/squad rename <id> <name>` | Commander | Set a callsign of 1–20 letters, digits, underscores or hyphens. |
| `/squad squad <pmc> <name>` | Commander | Give soldiers the same squad name to group them. Up to 20 characters. |
| `/squad crew <pmc> <hull> <role>` | Commander | Assign pilot, driver or gunner. Use crew <pmc> clear to unassign. |
| `/squad move [pmc]` | Officer | Regroup the selected soldier’s squad at your current position. Beyond 64m both ends need signal. |
| `/squad follow [pmc]` | Officer | Alias for move. Regroup once at your position. |
| `/squad hold [pmc]` | Officer | Order the selected squad to hold position. |
| `/squad kit [pmc]` | Member | Hold an A.R.K. within 4m. Without an ID, aim at the soldier. |
| `/squad revive [pmc]` | Member | Revive a downed soldier within 4m and in sight. Aim or supply an ID. |
| `/squad register` | Member | Look directly at an owned vehicle within 7m. |
| `/squad release <hull>` | Commander | Remove this vehicle from the fleet and clear its assignments. |
| `/squad board <hull>` | Member | Empty hand, seated driver and a free seat within 8m. Shift and Use for commander storage. |

## Flights

| Order | Access | Effect |
|---|---|---|
| `/squad emergency [x z]` | Officer | UH-60 Black Hawk. 72 RC at lift. No signal needed. Defaults to home, bed or spawn. |
| `/squad beacon [x z]` | Anyone | UH-60 Black Hawk. One beacon at lift. No company or signal required. Defaults to home, bed or spawn. |
| `/squad hire` | Officer | AH-6 pickup here to home. 36 RC at lift. Requires home and signal. |
| `/squad hiredeploy <x> <z>` | Officer | AH-6 from home. Stand within 32m of home with signal. 45 RC at lift. |
| `/squad extract <hull>` | Officer | Your own pilot flies here and takes you home. Needs fuel and signal. |
| `/squad deploy <hull> <x> <z>` | Officer | Board your aircraft near home. Requires a pilot, fuel, signal and a clear destination. |
| `/squad insert <hull> <squad> <x> <z>` | Officer | Stage free soldiers within 12m of a piloted craft at home. Drop over 40m away by rope or landing, then return. |
| `/squad depart` | Flight control | Leave the boarding area now. |
| `/squad extend` | Flight control | Add 60 seconds to boarding once. |
| `/squad redirect <x> <z>` | Flight control | Change destination in transit before ropes deploy. |
| `/squad return` | Flight control | Turn back toward home during transit. |
| `/squad cancel` | Flight control | Abort or land safely. Fares already spent at takeoff stay spent. |

## Bank

| Order | Access | Effect |
|---|---|---|
| `/squad deposit <RC\|all>` | Member | Deposit mixed credits and bundles. Excess is returned as change. |
| `/squad bundles <count>` | Member | Deposit 9 RC per bundle from your mixed wallet. |
| `/squad withdraw <RC>` | Commander | Take 1–576 available RC. Holds and reserves stay protected. |
| `/squad reserve <RC>` | Commander | Protect company funds from spending. Enter 0 to clear. |
| `/squad cap <RC>` | Commander | Set the daily automatic resupply budget. Zero prevents purchases. |
| `/squad supply` | Commander | Toggle automatic PMC ammo resupply. Uses FOB stock before the daily budget. |

## Support

| Order | Access | Effect |
|---|---|---|
| `/squad tower <name>` | Anyone | Stand two clear blocks away from the tower site. Setup uses your wallet. |
| `/squad recon [x z]` | Anyone | Read satellite contacts for your sector or another location. |
| `/squad job <1-4>` | Anyone | Accept contract 1, 2 or 3. Use 4 to submit or update it. |
| `/squad donate <project>` | Anyone | Contribute held materials to relay, satellite or goal. |
