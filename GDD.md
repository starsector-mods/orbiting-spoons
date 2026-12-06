# The Orbiting Spoon - Game Design Document (GDD)

**A Campaign-Layer Pre-Sortie Prep & Officer Mentoring Mod for Starsector (Vanilla Factions)**

---

## 1. High Concept

*The Orbiting Spoon* adds a portside diner to Size 4+ Core Vanilla spaceports where captains can:
1. Order **distinct regional pre-sortie meals** (14-day situational trade-offs) tailored to their next operation.
2. Spend looted/hauled **cargo provisions** (Volturnian Lobster, Luxury Goods, or Food during shortages) for extended banquets or humanitarian relief.
3. Build **Officer Camaraderie** with a seated officer to boost **mentoring/Bonus XP** and unlock discounted **combat skill retraining**.

---

## 2. Core Mechanics

### 2.1 Eligibility (Vanilla Core Spaceports)
- Accessible via the spaceport Bar menu on **Market Size 4+** non-hidden colonies owned by **Vanilla Factions** (Hegemony, Tri-Tachyon, Sindrian Diktat, Luddic Church, Luddic Path, Persean League, Pirates, Independent, Player).

### 2.2 Regional Pre-Sortie Meals (14-Day Situational Trade-Offs)
- **Luddic Path (50 cr):** `-15%` Emergency Burn & Direct Jump CR Cost | `-5%` Daily CR Recovery
- **Pirates (100 cr):** `+10%` Post-Battle Salvage | `+15%` Sensor Profile
- **Hegemony (150 cr):** `-5%` Supply Upkeep, `+10%` Daily CR Recovery | `-5%` Fleet Acceleration
- **Luddic Church (200 cr):** `+15%` Ship Repair Rate, `-10%` Non-Combat Crew Loss | `-5%` Fleet Acceleration
- **Independent / Player (200 cr):** `-5%` Supply Upkeep, `+5%` Daily CR Recovery | `+5%` Sensor Profile
- **Persean League (350 cr):** `-10%` Hyperspace Fuel Consumption | `+10%` Sensor Profile
- **Tri-Tachyon (450 cr):** `-10%` Sensor Profile, `+10%` Sensor Range | `+10%` Supply Upkeep
- **Sindrian Diktat (600 cr):** `+5%` Max CR (Combat Ships) | `+15%` Sensor Profile

### 2.3 Cargo Hold Provisions
- **Volturnian Lobster Feast** (`1-10x` Lobster scaled by crew, 21d): `+5%` Max CR, `-5%` Supply Upkeep | `+10%` Sensor Profile (`+20%` to `+25%` Camaraderie).
- **Domain-Era Luxury Banquet** (`1-10x` Luxury Goods scaled by crew, 21d): `+10%` Daily CR Recovery, `+10%` Ship Repair Rate | `-5%` Fleet Acceleration (`+15%` to `+20%` Camaraderie).
- **Communal Famine Relief Stew** (`10x` Food during shortages, 14d, 30-day per-market cooldown): `-5%` Supply Upkeep, `+10%` Ship Repair Rate | `-5%` Fleet Acceleration, `+5` Faction Reputation.

### 2.4 Officer Friendship, Mentoring XP & Skill Retraining
Dining and swapping war stories apply to your **seated officer**:
- **Favorable Colleague (25%+):** `+10%` Officer Mentoring & Fleet Bonus XP.
- **Trusted Comrade (50%+):** Unlocks **Wardroom Tactical Debrief** (unlearn any combat officer skill for `1 SP + 100,000 cr`, refunding Elite SP if applicable) and `+25%` Mentoring & Bonus XP.
- **Loyal Confidant (75%+):** **50% Respec Credit Discount** (`1 SP + 50,000 cr`), `+50%` Mentoring & Bonus XP, and `+2 days` Shore Leave duration when dining together.

### 2.5 The Spoon Directory (Intel)
- Fleet Log Intel item tracking all eligible vanilla diners sorted by distance, showing their regional prep perk and price, with Star Map nearest-diner tracking.
