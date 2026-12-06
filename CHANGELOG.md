# Changelog

All notable changes to **The Orbiting Spoon** mod for Starsector will be documented in this file.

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
