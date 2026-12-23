# The Orbiting Spoon - Game Design Document (GDD)

**A Campaign-Layer Pre-Sortie Prep & Officer Mentoring Mod for Starsector 0.98.5a-RC10 (Vanilla Factions)**

---

## 1. High Concept

*The Orbiting Spoon* adds a portside diner to Size 4+ Core Vanilla spaceports where captains can:
1. Order **distinct regional pre-sortie meals** (14-day situational trade-offs) tailored to their next operation.
2. Spend looted/hauled **cargo provisions** (Volturnian Lobster, Luxury Goods, or Food during shortages) for extended banquets or humanitarian relief.
3. Build **Officer Camaraderie** with a seated officer to boost **mentoring/Bonus XP** and unlock discounted **combat skill retraining**.

---

## 2. Core Mechanics

### 2.1 Eligibility (Vanilla Core Spaceports)
- Accessible via the spaceport Bar menu on **Market Size 4+** non-hidden colonies owned by **Vanilla Factions** (`hegemony`, `tritachyon`, `sindrian_diktat`, `luddic_church`, `luddic_path`, `persean`, `pirates`, `independent`, `player`, `player_npc`).

### 2.2 Regional Pre-Sortie Meals (14-Day Situational Trade-Offs)
Base prices below are **×2 during local food shortages**, plus **Survival crew catering** equal to half a day of vanilla crew payroll (`Misc.computeTotalCrewSalaryForPlayerFleet() / 60f`):
- **Luddic Path (50 cr base):** `-15%` Emergency Burn & Direct Jump CR Cost | `-5%` Daily CR Recovery (Combat Ships)
- **Pirates (100 cr base):** `+10%` Post-Battle Salvage | `+15%` Sensor Profile
- **Hegemony (150 cr base):** `-5%` Supply Upkeep, `+10%` Daily CR Recovery (Combat Ships) | `-5%` Fleet Acceleration
- **Luddic Church (200 cr base):** `+15%` Ship Repair Rate, `-10%` Non-Combat Crew Loss | `-5%` Fleet Acceleration
- **Independent / Player (200 cr base):** `-5%` Supply Upkeep, `+5%` Daily CR Recovery (Combat Ships) | `+5%` Sensor Profile
- **Persean League (350 cr base):** `-10%` Hyperspace Fuel Consumption | `+10%` Sensor Profile
- **Tri-Tachyon (450 cr base):** `-10%` Sensor Profile, `+10%` Sensor Range | `+10%` Supply Upkeep
- **Sindrian Diktat (600 cr base):** `+5%` Max CR (Combat Ships) | `+15%` Sensor Profile

### 2.3 Cargo Hold Provisions
- **Volturnian Lobster Feast** (`1–10x` Lobster via `ceil(crew / 250)`, 21d): `+5%` Max CR (Combat Ships), `-5%` Supply Upkeep | `+10%` Sensor Profile (`+20%` to `+25%` Camaraderie, `+5%` On Leave).
- **Domain-Era Luxury Banquet** (`1–10x` Luxury Goods via `ceil(crew / 250)`, 21d): `+10%` Daily CR Recovery (Combat Ships), `+10%` Ship Repair Rate | `-5%` Fleet Acceleration (`+15%` to `+20%` Camaraderie, `+5%` On Leave).
- **Communal Famine Relief Stew** (`10x` Food during shortages, 14d, 30-day per-market cooldown): `-5%` Supply Upkeep, `+10%` Ship Repair Rate | `-5%` Fleet Acceleration (`+10%` to `+15%` Camaraderie, `+5%` On Leave, `+5` Faction Reputation on non-player markets).

### 2.4 Officer Camaraderie, Mentoring XP & Skill Retraining
Dining and swapping war stories apply to your **seated officer** (non-AI human officers; Officer XP uses `OfficerDataAPI.addXP()`, skipping mercenaries and clamping at max level):
- **Favorable Colleague (25%+):** `+10%` Officer Mentoring & Fleet Bonus XP.
- **Trusted Comrade (50%+):** Unlocks **Wardroom Tactical Debrief** (unlearn any combat officer skill for `1 SP + 100,000¢` standard / `50,000¢` Survival) and `+25%` Mentoring & Bonus XP.
- **Loyal Confidant (75%+):** **50% Respec Credit Discount** (`1 SP + 50,000¢` standard / `25,000¢` Survival), `+50%` Mentoring & Bonus XP, and `+2 days` Shore Leave duration (also granted by base-liked regional meals and banquets).
- **Native Heritage Bonus:** `+5%` on non-disliked meals matching the officer's faction; neutralizes disliked native meals to `0%` (`player` and `player_npc` treated as one faction).
- **On-Leave Reserve Officer Synergy (0.98.5a):** Inactive reserve officers earn `+5%` Camaraderie on non-disliked meals and suffer `5%` less retraining strain (`-5%` to `-15%` instead of `-10%` to `-20%`).
- **Elite Skills:** Unlearning an `[Elite]` skill does not refund the Story Point used to elite it.

### 2.5 Cooldowns
- **7 days** digestion cooldown after ordering any meal.
- **7 days** War Stories mentoring cooldown per officer.
- **7 days** per-topic chat Camaraderie cooldown per officer (`talk` / `port`).
- **30 days** per-market Famine Relief Stew cooldown.

### 2.6 The Spoon Directory (Intel)
- Fleet Log Intel item (`OS_SpoonDirectoryIntel`) with 3 tabs:
  1. **Registry:** Proximity-sorted eligible diners, full regional prep trade-offs, live prices, and Star Map nearest-diner tracking.
  2. **Reviews:** *Field Notes: Galley Confidential* by Anton 'Bones' Burndain (with popup full reviews).
  3. **Morale:** Active Shore Leave status, officer Camaraderie/retraining roster, and regional/cargo menu guide.
- **Save Safety:** Safe to add/update mid-save; **not** safe to remove mid-campaign due to persistent Intel/memory state.
