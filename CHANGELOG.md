# Changelog

All notable changes to **The Orbiting Spoon** mod for Starsector will be documented in this file.

## Unreleased
### Added
- Regional meals in Survival mode add a crew catering charge equal to half a day of vanilla crew payroll (`Misc.computeTotalCrewSalaryForPlayerFleet() / 60f`). Food shortages still double the base meal price.
- **Survival Mode Respec Scaling:** Wardroom Tactical Debrief credit costs are halved in Survival mode (`50,000` cr base / `25,000` cr Loyal Confidant vs `100,000` / `50,000` standard).
- **On-Leave Reserve Officer Synergy (0.98.5a):** Inactive reserve officers earn `+5%` bonus Camaraderie on non-disliked meals and suffer `5%` less Camaraderie strain during skill retraining (`-5%` to `-15%` instead of `-10%` to `-20%`).

### Changed
- The Spoon Directory Registry table, bar menu tooltip, and custom order screen now display the same live regional meal price (including shortages and Survival catering); Tab 3 Section C and Reviews clearly note base rates (with live Survival catering noted in Section C).
- Registry table now shows full regional prep trade-offs (upsides and downsides) with thousands separators on prices, and `getMapLocation()` prioritizes in-system diners.
- `OS_CustomFoodDialogDelegate` prints fabricator arrival narration before applying Shore Leave buffs, uses `%.1f` for active days remaining, hides the `+5` reputation promise on player-owned colonies, and avoids checking disabled radio buttons when digesting or unable to afford a meal.
- `OS_OfficerFriendship` classifies `[Liked]` / `[Neutral]` / `[Disliked]` strictly by base personality affinity (before native heritage / On Leave bonuses) and uses raw faction IDs for native-heritage matching (`player` / `player_npc` handled properly).
- Officer mentoring XP now uses `OfficerDataAPI.addXP(..., true)` (respecting max-level clamping, mercenary exclusion, and `makeSkillPicks()`), applies Camaraderie before XP consistently in both Dining and War Stories, and updates chat cooldown tooltips.
- `build.sh` supports `STARSECTOR_CORE` / `MODS_DIR` env overrides, tighter classpath globs, `nullglob`, failure cleanup trap, and Java 17 bytecode (`major version: 61`) verification.
- Updated `mod_info.json` author (`thevolkflower`), `LunaSettings.csv` descriptions, `README.md`, and `GDD.md` to match `0.98.5a-RC10` and current mechanics (including accurate mid-save uninstall warning).

### Fixed
- **Double Currency Symbol:** Removed trailing `credits` / `cr` suffixes at 10 `Misc.getDGSCredits()` call sites (which already appends `¢`).
- **Skill Retraining Safeguards:** `performSkillRemoval()` now re-checks `canRetrain()`, rejects `level <= 0` or `level > maxLevel`, avoids re-rolling existing picks (`!data.isMadePicks()`), and warns that unlearning `[Elite]` skills does not refund the elite Story Point.
- **`steady` + Native Disliked Branch:** Fixed unreachable `luddic_path` / `tritachyon` dislike handling for native `steady` officers so it neutralizes to `0%` instead of granting `+20%` while playing complaint dialogue.
- **Crew Meal Dialogue Tracking:** `rules.csv` `orbiting_spoon_chat_crew_meal_*` now checks `$os_shore_leave_faction` (the meal actually eaten) instead of the docked station's `$faction.id`, with dedicated lines for Lobster Feast, Luxury Banquet, and Famine Relief Stew.
- **Hint Clearing & Cache Bugs:** Fixed `syncOnLoad()` clearing `activeHintSlot` before `clearCampaignHint()`, added `hudStyle` and `warnLow` to the hint cache key, and included `isCivilian()` in `computeFleetMemberHash()`.
- **Stored-Ship Cleanup & Salvage Modifier:** `unapplyStatsFromFleet()` now also strips `os_shore_leave` modifiers from mothballed ships in market storage; Pirate salvage buff switched from `modifyPercent(10f)` to vanilla-consistent `modifyFlat(0.10f)`.
- **Misc Fixes:** Switched `OS_OfficerFriendship.isSurvivalMode()` to `Misc.isExtended()`, fixed clamped `addFriendship()` delta display and Loyal Confidant drop warning, switched officers by ID instead of list index, prevented `Level 0` display after Level-1 skill removal, fixed `OS_ModPlugin` double config refresh, marked `OS_ModConfig` cache fields `volatile`, guarded `OS_SpoonDirectoryIntel` review button array lengths and `getMarketFactionId()`, guarded `OS_IsVanillaFaction.execute()`, fixed `rules.csv` Persean `"Captain"` -> `"Skipper"` / `player_npc` lines, and removed dead rule `orbiting_spoon_chat`.

## [1.2.0] - Gameplay Overhaul
### Changed
- **Distinct Regional Pre-Sortie Buffs:** Replaced the identical universal Shore Leave buff with 8 distinct vanilla faction trade-offs (stealth/recon for Tri-Tachyon, Max CR for Sindrian Diktat, repair/recovery for Luddic Church, fuel savings for Persean League, salvage for Pirates, EB/Jump CR reduction for Luddic Path, patrol upkeep/CR recovery for Hegemony, balanced upkeep/CR recovery for Independents/Player).
- **Friendship-Focused Officer Progression:** Removed permanent 5-way stackable campaign fleet passives (`Loyal Confidant` doctrines) and crew-only Bonus XP printing. Camaraderie now directly scales seated Officer Mentoring XP, Fleet Bonus XP (`+10%` / `+25%` / `+50%`), grants `+2 days` Shore Leave synergy, unlocks skill retraining at `50%` (`1 SP + 100k cr`), and cuts retraining credit costs in half at `75%` (`1 SP + 50k cr`).
- **Scaled Cargo Provisions:** Lobster and Luxury banquets now scale lightly with crew count (`1-10` units); Famine Relief Stew now enforces a 30-day per-market cooldown.
- **Unified Single Source of Truth:** Synced faction meal prices (`50` to `600` cr), Camaraderie deltas, durations, and tooltips across the custom food UI, `rules.csv`, and the Spoon Directory Intel.
- **Dynamic Skill Retraining:** Replaced the hardcoded 14-skill list with dynamic combat officer skill detection and fixed a level-loss bug on pre-leveled/cryopod officers with low XP.
- **Streamlined Menu & Reviews:** Removed the redundant fleet telemetry dashboard, the free emergency fuel/supply exploit, unused legacy classes, and repetitive slapstick gags from Bones's Field Notes.

### Fixed
- **Config Disk I/O Bug:** Stopped `OS_ModConfig` from re-reading `orbiting_spoons_config.json` from disk every second when LunaLib is absent.
- **HUD Hint Clearing Bug:** Stopped `OS_ShoreLeaveBuff.clearCampaignHint()` from calling `hintPanel.clearHints()` and wiping other mods' or vanilla HUD hints.
- **Fleet Ship-Swap Detection:** Hashed actual fleet member IDs instead of list size so 1-for-1 ship swaps receive active Shore Leave stats immediately.
- **Legacy Save Cleanup:** Automatically strips any old permanent `os_officer_camaraderie_*` modifiers on game load.

## [1.1.1] - 2026-09-30
- Added native LunaLib & JSON settings support and compact campaign screen status overlay.

## [1.1.0] - 2026-09-09
- Restricted diners to Size 4+ vanilla faction markets and upgraded the Spoon Directory Intel.
