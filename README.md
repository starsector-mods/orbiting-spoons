# The Orbiting Spoon — A Space Diner & Officer Social Mod
*"Because hyperspace nutrient paste gets old after a few cycles."*

> You slide into a cracked vinyl booth beneath a flickering neon sign. The vents hum with recycled air, cutting through the faint smell of engine grease and sizzling biomass.
> Across the table, your second-in-command rubs their temples, staring down at a lukewarm bowl of spacer's stew.
>
> *"What'll it be, Captain?"*

**The Orbiting Spoon** is a lightweight roleplay and campaign-layer pre-sortie prep mod for Starsector `0.98.5a-RC10` that adds interactive portside diners to Size 4+ vanilla faction spaceports across the Persean Sector.

---

## Key Features

* **Portside Galley & Custom Food Menu UI:**
  * Visit *The Orbiting Spoon* via the Bar menu on any non-hidden **Market Size 4+** vanilla faction spaceport (`hegemony`, `tritachyon`, `sindrian_diktat`, `luddic_church`, `luddic_path`, `persean`, `pirates`, `independent`, `player`, `player_npc`).
  * Dynamic regional pricing (**50–600 cr** base rate, **×2** during local food shortages, plus half a day of vanilla crew payroll in **Survival mode**).

* **8 Distinct Regional Pre-Sortie Buffs (14-Day Trade-Offs):**
  * **Luddic Path (50 cr base):** `-15%` Emergency Burn & Direct Jump CR Cost | `-5%` Daily CR Recovery (Combat Ships).
  * **Pirates (100 cr base):** `+10%` Post-Battle Salvage | `+15%` Sensor Profile.
  * **Hegemony (150 cr base):** `-5%` Supply Upkeep, `+10%` Daily CR Recovery (Combat Ships) | `-5%` Fleet Acceleration.
  * **Luddic Church (200 cr base):** `+15%` Ship Repair Rate, `-10%` Non-Combat Crew Loss | `-5%` Fleet Acceleration.
  * **Independents / Player (200 cr base):** `-5%` Supply Upkeep, `+5%` Daily CR Recovery (Combat Ships) | `+5%` Sensor Profile.
  * **Persean League (350 cr base):** `-10%` Hyperspace Fuel Consumption | `+10%` Sensor Profile.
  * **Tri-Tachyon (450 cr base):** `-10%` Sensor Profile, `+10%` Sensor Range | `+10%` Supply Upkeep.
  * **Sindrian Diktat (600 cr base):** `+5%` Max CR (Combat Ships) | `+15%` Sensor Profile.

* **Cargo Hold Provisions:**
  * **Volturnian Lobster Feast** (`1–10x` Lobster scaled by `ceil(crew / 250)`, 21d): `+5%` Max CR (Combat Ships), `-5%` Supply Upkeep | `+10%` Sensor Profile (`+20%` to `+25%` Camaraderie, `+5%` On Leave).
  * **Domain-Era Vintage Luxury Banquet** (`1–10x` Luxury Goods scaled by `ceil(crew / 250)`, 21d): `+10%` Daily CR Recovery (Combat Ships), `+10%` Ship Repair Rate | `-5%` Fleet Acceleration (`+15%` to `+20%` Camaraderie, `+5%` On Leave).
  * **Communal Famine Relief Stew** (`10x` Food during shortages, 14d, 30-day per-market cooldown): `-5%` Supply Upkeep, `+10%` Ship Repair Rate | `-5%` Fleet Acceleration (`+10%` to `+15%` Camaraderie, `+5%` On Leave, `+5` Faction Reputation on non-player markets).

* **Officer Camaraderie, Mentoring & Skill Retraining:**
  * Switch between seated human bridge officers (or step out to dine with deck crew) to build **Camaraderie** based on personality tastes, native faction heritage (`+5%`, or neutralizes disliked meals to `0%`), and 0.98.5a **On-Leave reserve status** (`+5%` on non-disliked meals).
  * **Favorable Colleague (25%+):** `+10%` Officer Mentoring & Fleet Bonus XP.
  * **Trusted Comrade (50%+):** Unlocks **Wardroom Tactical Debrief** (unlearn any **combat** officer skill for `1 SP + 100,000¢`, or `50,000¢` in Survival mode; `-10%` to `-20%` Camaraderie strain, `5%` less On Leave) and `+25%` Mentoring & Bonus XP.
  * **Loyal Confidant (75%+):** **50% Respec Credit Discount** (`50,000¢` standard / `25,000¢` Survival), `+50%` Mentoring & Bonus XP, and `+2 days` Shore Leave synergy (also triggered by base-liked regional meals and banquets).
  * *Note:* Officer XP follows vanilla `OfficerDataAPI` rules (skips mercenaries and clamps at max level). Unlearning an `[Elite]` skill does **not** refund the Story Point used to make it elite.

* **Cooldowns:**
  * **7 days** digestion cooldown before ordering another meal.
  * **7 days** War Stories mentoring cooldown per officer.
  * **7 days** per-topic chat Camaraderie cooldown per officer (`talk` / `port`).
  * **30 days** per-market Famine Relief Stew cooldown.

* **The Spoon Directory (Fleet Log Intel):**
  * **1. Registry:** Proximity-sorted list of eligible diners with full regional prep trade-offs, live prices (shortage ×2 + Survival catering), and Star Map nearest-diner tracking.
  * **2. Reviews:** *Field Notes: Galley Confidential* by Anton 'Bones' Burndain (with popup full reviews).
  * **3. Morale:** Active Shore Leave status, officer Camaraderie/respec roster, and regional/cargo menu guide.

* **Optional LunaLib & JSON HUD Settings:**
  * Configurable campaign screen HUD overlay (`Compact`, `Minimal`, `Full`, `Off`), low-duration alert color, and smooth fade via LunaLib or `data/config/orbiting_spoons_config.json`.

---

## Compatibility & Requirements

* **Game Version:** Starsector `0.98.5a-RC10` (Java 17 LTS bytecode; uses 0.98.5a Survival and reserve-officer APIs — not compatible with `0.97a` or plain `0.98a`).
* **Dependencies:** None required (**Optional:** LunaLib for in-game HUD settings UI).
* **Save Compatibility:** Safe to **add or update** mid-campaign. **Not safe to uninstall mid-campaign** — the mod registers a persistent Fleet Log Intel entry (`OS_SpoonDirectoryIntel`), memory keys, and active stat modifiers in savegames; removing it mid-save will cause XStream deserialization errors on load.
* **Faction Scope:** Size 4+ non-hidden vanilla faction spaceports only.

---

## Source Code & Repository

**GitHub Repository:** [https://github.com/starsector-mods/orbiting-spoons](https://github.com/starsector-mods/orbiting-spoons)
