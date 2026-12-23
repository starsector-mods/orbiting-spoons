package data.campaign.buffs;

import java.awt.Color;
import java.util.List;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.ui.HintPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.util.Misc;
import data.campaign.OS_OfficerFriendship;
import data.campaign.config.OS_ModConfig;

/**
 * Transient campaign script managing active regional Shore Leave pre-sortie buffs.
 * Each vanilla faction diner provides a distinct situational trade-off rather than
 * a single generic stat block.
 */
public class OS_ShoreLeaveBuff implements EveryFrameScript {

    public static final String BUFF_ID = "os_shore_leave";
    public static final String KEY_TIMESTAMP = "$os_shore_leave_timestamp";
    public static final String KEY_DURATION = "$os_shore_leave_duration";
    public static final String KEY_FACTION = "$os_shore_leave_faction";
    public static final String KEY_STATION = "$os_shore_leave_station";

    public static final float DEFAULT_DURATION = 14f;
    public static final float BANQUET_DURATION = 21f;
    public static final float DIGESTION_COOLDOWN_DAYS = 7.0f;

    protected static int activeHintSlot = -1;
    protected static String lastHintText = null;

    protected boolean isDone = false;
    protected float checkTimer = 0f;
    protected transient int lastFleetHash = -1;

    public static String normalizeFactionKey(String factionId) {
        if (factionId == null) return "independent";
        String f = factionId.toLowerCase().trim();
        switch (f) {
            case "hegemony": return "hegemony";
            case "tritachyon":
            case "tri_tachyon": return "tritachyon";
            case "sindrian_diktat":
            case "diktat":
            case "sindrian": return "sindrian_diktat";
            case "luddic_church":
            case "church": return "luddic_church";
            case "luddic_path":
            case "path": return "luddic_path";
            case "pirates":
            case "pirate": return "pirates";
            case "persean":
            case "persean_league":
            case "league": return "persean";
            case "lobster_feast": return "lobster_feast";
            case "luxury_feast": return "luxury_feast";
            case "famine_stew": return "famine_stew";
            default: return "independent";
        }
    }

    public static boolean isBuffActive() {
        if (Global.getSector() == null) return false;
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_TIMESTAMP)) return false;
        return getDaysRemaining() > 0f;
    }

    public static String getActiveFaction() {
        if (Global.getSector() == null) return "independent";
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_FACTION)) return "independent";
        return mem.getString(KEY_FACTION);
    }

    public static float getDaysRemaining() {
        if (Global.getSector() == null || Global.getSector().getClock() == null) return 0f;
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_TIMESTAMP)) return 0f;
        long ts = mem.getLong(KEY_TIMESTAMP);
        float duration = mem.contains(KEY_DURATION) ? mem.getFloat(KEY_DURATION) : DEFAULT_DURATION;
        float elapsed = Global.getSector().getClock().getElapsedDaysSince(ts);
        return Math.max(0f, duration - elapsed);
    }

    public static float getDuration() {
        if (Global.getSector() == null) return DEFAULT_DURATION;
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_DURATION)) return DEFAULT_DURATION;
        return mem.getFloat(KEY_DURATION);
    }

    public static boolean isDigesting() {
        if (!isBuffActive()) return false;
        long ts = Global.getSector().getMemoryWithoutUpdate().getLong(KEY_TIMESTAMP);
        float elapsed = Global.getSector().getClock().getElapsedDaysSince(ts);
        return elapsed < DIGESTION_COOLDOWN_DAYS;
    }

    public static float getDigestionDaysRemaining() {
        if (!isBuffActive()) return 0f;
        long ts = Global.getSector().getMemoryWithoutUpdate().getLong(KEY_TIMESTAMP);
        float elapsed = Global.getSector().getClock().getElapsedDaysSince(ts);
        return Math.max(0f, DIGESTION_COOLDOWN_DAYS - elapsed);
    }

    /** Single source of truth for regional meal base prices. */
    public static int getMealPrice(String factionId) {
        switch (normalizeFactionKey(factionId)) {
            case "luddic_path": return 50;
            case "pirates": return 100;
            case "hegemony": return 150;
            case "luddic_church": return 200;
            case "persean": return 350;
            case "tritachyon": return 450;
            case "sindrian_diktat": return 600;
            default: return 200;
        }
    }

    public static boolean hasFoodShortage(MarketAPI market) {
        if (market == null) return false;
        if (market.hasCondition(Conditions.EVENT_FOOD_SHORTAGE)) return true;
        var food = market.getCommodityData(Commodities.FOOD);
        return food != null && food.getDeficitQuantity() > 0;
    }

    /** A regional meal for the crew costs an additional half-day of crew payroll in Survival. */
    public static int getSurvivalCateringCost() {
        if (!Misc.isExtended()) return 0;
        CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
        if (fleet == null || fleet.getCargo() == null || fleet.getFleetData() == null) return 0;
        return Math.max(0, Math.round(Misc.computeTotalCrewSalaryForPlayerFleet() / 60f));
    }

    public static int getRegionalMealPrice(String factionId, MarketAPI market, int survivalCateringCost) {
        int basePrice = getMealPrice(factionId);
        return (hasFoodShortage(market) ? basePrice * 2 : basePrice) + survivalCateringCost;
    }

    /** Single source of truth for base Shore Leave durations. */
    public static float getBaseDuration(String factionId) {
        String key = normalizeFactionKey(factionId);
        if ("lobster_feast".equals(key) || "luxury_feast".equals(key)) {
            return BANQUET_DURATION;
        }
        return DEFAULT_DURATION;
    }

    public static String getMealName(String factionId) {
        switch (normalizeFactionKey(factionId)) {
            case "hegemony": return "Commissary Auxiliary Rations";
            case "tritachyon": return "Executive Synth-Steak Suite";
            case "sindrian_diktat": return "Supreme Executor's Volturnian Feast";
            case "luddic_church": return "Pilgrim's Hearth Harvest Feast";
            case "luddic_path": return "Ascetic Penance Rations";
            case "pirates": return "Fringe Scavenger Platter";
            case "persean": return "Archon's Grand Mezze Banquet";
            case "lobster_feast": return "Volturnian Blue-Shell Lobster Feast";
            case "luxury_feast": return "Domain-Era Vintage Luxury Banquet";
            case "famine_stew": return "Communal Famine Relief Stew";
            default: return "Loaded Spacer's Full-Burn Diner Set";
        }
    }

    public static String getMealPerkSummary(String factionId) {
        switch (normalizeFactionKey(factionId)) {
            case "hegemony":
                return "-5% Supply Upkeep, +10% Daily CR Recovery (Combat Ships) | Downside: -5% Fleet Acceleration";
            case "tritachyon":
                return "-10% Sensor Profile, +10% Sensor Range | Downside: +10% Supply Upkeep";
            case "sindrian_diktat":
                return "+5% Max CR (Combat Ships) | Downside: +15% Sensor Profile";
            case "luddic_church":
                return "+15% Ship Repair Rate, -10% Non-Combat Crew Loss | Downside: -5% Fleet Acceleration";
            case "luddic_path":
                return "-15% Emergency Burn & Direct Jump CR Cost | Downside: -5% Daily CR Recovery (Combat Ships)";
            case "pirates":
                return "+10% Post-Battle Salvage | Downside: +15% Sensor Profile";
            case "persean":
                return "-10% Hyperspace Fuel Consumption | Downside: +10% Sensor Profile";
            case "lobster_feast":
                return "+5% Max CR (Combat Ships), -5% Supply Upkeep | Downside: +10% Sensor Profile";
            case "luxury_feast":
                return "+10% Daily CR Recovery (Combat Ships), +10% Ship Repair Rate | Downside: -5% Fleet Acceleration";
            case "famine_stew":
                return "-5% Supply Upkeep, +10% Ship Repair Rate | Downside: -5% Fleet Acceleration";
            default:
                return "-5% Supply Upkeep, +5% Daily CR Recovery (Combat Ships) | Downside: +5% Sensor Profile";
        }
    }

    public static String getShortPerkSummary(String factionId) {
        switch (normalizeFactionKey(factionId)) {
            case "hegemony": return "-5% Upkeep, +10% CR Rec, -5% Accel";
            case "tritachyon": return "-10% Profile, +10% Sensors, +10% Upkeep";
            case "sindrian_diktat": return "+5% Max CR, +15% Profile";
            case "luddic_church": return "+15% Repair, -10% Crew Loss, -5% Accel";
            case "luddic_path": return "-15% EB/Jump CR, -5% CR Rec";
            case "pirates": return "+10% Salvage, +15% Profile";
            case "persean": return "-10% Hyper Fuel, +10% Profile";
            case "lobster_feast": return "+5% Max CR, -5% Upkeep, +10% Profile";
            case "luxury_feast": return "+10% CR Rec, +10% Repair, -5% Accel";
            case "famine_stew": return "-5% Upkeep, +10% Repair, -5% Accel";
            default: return "-5% Upkeep, +5% CR Rec, +5% Profile";
        }
    }

    public static String getCompactHudPerk(String factionId) {
        switch (normalizeFactionKey(factionId)) {
            case "hegemony": return "-5% Upkeep, +10% CR Rec";
            case "tritachyon": return "-10% Profile, +10% Sensors";
            case "sindrian_diktat": return "+5% Max CR";
            case "luddic_church": return "+15% Repair, -10% Loss";
            case "luddic_path": return "-15% EB/Jump CR";
            case "pirates": return "+10% Salvage";
            case "persean": return "-10% Hyper Fuel";
            case "lobster_feast": return "+5% Max CR, -5% Upkeep";
            case "luxury_feast": return "+10% CR Rec, +10% Repair";
            case "famine_stew": return "-5% Upkeep, +10% Repair";
            default: return "-5% Upkeep, +5% CR Rec";
        }
    }

    public static void applyBuff(InteractionDialogAPI dialog, String factionId, float durationDays) {
        if (Global.getSector() == null) return;
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        if (mem == null) return;

        String key = normalizeFactionKey(factionId);
        boolean wasActive = isBuffActive();

        // Wipe any previous buffs cleanly before applying new spread
        unapplyStatsFromFleet();

        mem.set(KEY_TIMESTAMP, Global.getSector().getClock().getTimestamp());
        mem.set(KEY_DURATION, durationDays);
        mem.set(KEY_FACTION, key);

        if (dialog != null && dialog.getInteractionTarget() != null) {
            String stationName = null;
            if (dialog.getInteractionTarget().getMarket() != null) {
                stationName = dialog.getInteractionTarget().getMarket().getName();
            } else if (dialog.getInteractionTarget().getName() != null) {
                stationName = dialog.getInteractionTarget().getName();
            }
            if (stationName != null && !stationName.isEmpty()) {
                mem.set(KEY_STATION, stationName);
            } else {
                mem.unset(KEY_STATION);
            }
        } else {
            mem.unset(KEY_STATION);
        }

        applyStatsToFleet();
        ensureScriptAdded();

        String mealName = getMealName(key);
        String perkSummary = getMealPerkSummary(key);

        if (dialog != null && dialog.getTextPanel() != null) {
            String daysStr = (int) durationDays + " days";
            if (wasActive) {
                dialog.getTextPanel().addParagraph(
                    "The fleet enjoys a fresh spread of " + mealName + ". Shore leave refreshed for " + daysStr + ".",
                    Misc.getPositiveHighlightColor()
                );
            } else {
                dialog.getTextPanel().addParagraph(
                    "The fleet gathers around the table for " + mealName + ". Shore leave active for " + daysStr + ".",
                    Misc.getPositiveHighlightColor()
                );
            }
            dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), mealName, daysStr);

            dialog.getTextPanel().setFontSmallInsignia();
            dialog.getTextPanel().addParagraph("FLEET PREP: " + perkSummary, Misc.getHighlightColor());
            dialog.getTextPanel().setFontInsignia();
        }

        data.campaign.intel.OS_SpoonDirectoryIntel.addIntelIfNeeded();
        lastHintText = null;
    }

    public static void ensureScriptAdded() {
        if (Global.getSector() == null) return;
        Global.getSector().removeTransientScriptsOfClass(OS_ShoreLeaveBuff.class);
        Global.getSector().addTransientScript(new OS_ShoreLeaveBuff());
    }

    public static void applyStatsToFleet() {
        if (Global.getSector() == null) return;
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet == null || playerFleet.getFleetData() == null) return;

        unapplyStatsFromFleet();
        if (!isBuffActive()) return;

        String key = normalizeFactionKey(getActiveFaction());
        List<FleetMemberAPI> members = playerFleet.getFleetData().getMembersListCopy();

        switch (key) {
            case "hegemony":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getSuppliesPerMonth().modifyPercent(BUFF_ID, -5f, "Hegemony commissary rations");
                    if (!m.isCivilian()) {
                        m.getStats().getBaseCRRecoveryRatePercentPerDay().modifyPercent(BUFF_ID, 10f, "Hegemony commissary rations");
                    }
                }
                playerFleet.getStats().getAccelerationMult().modifyMult(BUFF_ID, 0.95f, "Heavy commissary rations");
                break;

            case "tritachyon":
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, -10f, "Tri-Tachyon nootropic focus");
                playerFleet.getStats().getSensorRangeMod().modifyPercent(BUFF_ID, 10f, "Tri-Tachyon nootropic focus");
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getSuppliesPerMonth().modifyPercent(BUFF_ID, 10f, "Tri-Tachyon stimulant maintenance");
                }
                break;

            case "sindrian_diktat":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing() || m.isCivilian()) continue;
                    m.getStats().getMaxCombatReadiness().modifyFlat(BUFF_ID, 0.05f, "Volturnian feast morale");
                }
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, 15f, "Ostentatious shore leave chatter");
                break;

            case "luddic_church":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getRepairRatePercentPerDay().modifyPercent(BUFF_ID, 15f, "Hearth harvest recovery");
                }
                playerFleet.getStats().getDynamic().getStat(Stats.NON_COMBAT_CREW_LOSS_MULT).modifyMult(BUFF_ID, 0.90f, "Hearth harvest recovery");
                playerFleet.getStats().getAccelerationMult().modifyMult(BUFF_ID, 0.95f, "Post-feast sluggishness");
                break;

            case "luddic_path":
                playerFleet.getStats().getDynamic().getStat(Stats.EMERGENCY_BURN_CR_MULT).modifyMult(BUFF_ID, 0.85f, "Ascetic penance endurance");
                playerFleet.getStats().getDynamic().getStat(Stats.DIRECT_JUMP_CR_MULT).modifyMult(BUFF_ID, 0.85f, "Ascetic penance endurance");
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing() || m.isCivilian()) continue;
                    m.getStats().getBaseCRRecoveryRatePercentPerDay().modifyPercent(BUFF_ID, -5f, "Sparse penance rations");
                }
                break;

            case "pirates":
                playerFleet.getStats().getDynamic().getStat(Stats.BATTLE_SALVAGE_MULT_FLEET).modifyFlat(BUFF_ID, 0.10f, "Scavenger platter grit");
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, 15f, "Rowdy corsair watch");
                break;

            case "persean":
                playerFleet.getStats().getFuelUseHyperMult().modifyMult(BUFF_ID, 0.90f, "League trade-route pacing");
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, 10f, "Merchant convoy chatter");
                break;

            case "lobster_feast":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getSuppliesPerMonth().modifyPercent(BUFF_ID, -5f, "Volturnian lobster banquet");
                    if (!m.isCivilian()) {
                        m.getStats().getMaxCombatReadiness().modifyFlat(BUFF_ID, 0.05f, "Volturnian lobster banquet");
                    }
                }
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, 10f, "Banquet celebrations");
                break;

            case "luxury_feast":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getRepairRatePercentPerDay().modifyPercent(BUFF_ID, 10f, "Pre-Collapse luxury banquet");
                    if (!m.isCivilian()) {
                        m.getStats().getBaseCRRecoveryRatePercentPerDay().modifyPercent(BUFF_ID, 10f, "Pre-Collapse luxury banquet");
                    }
                }
                playerFleet.getStats().getAccelerationMult().modifyMult(BUFF_ID, 0.95f, "Post-banquet sluggishness");
                break;

            case "famine_stew":
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getSuppliesPerMonth().modifyPercent(BUFF_ID, -5f, "Communal famine relief solidarity");
                    m.getStats().getRepairRatePercentPerDay().modifyPercent(BUFF_ID, 10f, "Dockworker goodwill assistance");
                }
                playerFleet.getStats().getAccelerationMult().modifyMult(BUFF_ID, 0.95f, "Heavy relief cauldron stew");
                break;

            default:
                for (FleetMemberAPI m : members) {
                    if (m.isFighterWing()) continue;
                    m.getStats().getSuppliesPerMonth().modifyPercent(BUFF_ID, -5f, "Spacer diner shore leave");
                    if (!m.isCivilian()) {
                        m.getStats().getBaseCRRecoveryRatePercentPerDay().modifyPercent(BUFF_ID, 5f, "Spacer diner shore leave");
                    }
                }
                playerFleet.getStats().getSensorProfileMod().modifyPercent(BUFF_ID, 5f, "Off-duty diner chatter");
                break;
        }
    }

    public static void unapplyStatsFromFleet() {
        if (Global.getSector() == null) return;
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet == null || playerFleet.getFleetData() == null) return;

        // Strip fleet-level stats (including legacy keys from older mod versions)
        playerFleet.getStats().getAccelerationMult().unmodify(BUFF_ID);
        playerFleet.getStats().getAccelerationMult().unmodify(BUFF_ID + "_sindrian");
        playerFleet.getStats().getDynamic().getStat(Stats.EMERGENCY_BURN_CR_MULT).unmodify(BUFF_ID);
        playerFleet.getStats().getDynamic().getStat(Stats.EMERGENCY_BURN_CR_MULT).unmodify(BUFF_ID + "_path");
        playerFleet.getStats().getSensorRangeMod().unmodify(BUFF_ID);
        playerFleet.getStats().getSensorProfileMod().unmodify(BUFF_ID);
        playerFleet.getStats().getFuelUseNormalMult().unmodify(BUFF_ID);
        playerFleet.getStats().getFuelUseHyperMult().unmodify(BUFF_ID);
        playerFleet.getStats().getFuelUseHyperMult().unmodify(BUFF_ID + "_tt_fuel");
        playerFleet.getStats().getDynamic().getStat(Stats.DIRECT_JUMP_CR_MULT).unmodify(BUFF_ID);
        playerFleet.getStats().getDynamic().getStat(Stats.NON_COMBAT_CREW_LOSS_MULT).unmodify(BUFF_ID);
        playerFleet.getStats().getDynamic().getMod(Stats.PLANETARY_OPERATIONS_MOD).unmodifyPercent(BUFF_ID);
        playerFleet.getStats().getDynamic().getStat(Stats.BATTLE_SALVAGE_MULT_FLEET).unmodify(BUFF_ID);
        playerFleet.getStats().getDynamic().getMod(Stats.SUSTAINED_BURN_BONUS).unmodifyFlat(BUFF_ID);
        playerFleet.getStats().getDynamic().getMod(Stats.SUSTAINED_BURN_BONUS).unmodifyFlat(BUFF_ID + "_indie");
        playerFleet.getStats().getDynamic().getMod(Stats.SUSTAINED_BURN_BONUS).unmodifyFlat(BUFF_ID + "_lobster");
        playerFleet.getStats().getDynamic().getStat(Stats.GO_DARK_DETECTED_AT_MULT).unmodify(BUFF_ID);
        playerFleet.getStats().getDynamic().getStat(Stats.GO_DARK_DETECTED_AT_MULT).unmodify(BUFF_ID + "_tt");
        playerFleet.getStats().getDynamic().getStat(Stats.GO_DARK_DETECTED_AT_MULT).unmodify(BUFF_ID + "_lux");
        playerFleet.getStats().getFleetwideMaxBurnMod().unmodifyFlat(BUFF_ID);

        // Strip ship-level stats from active fleet
        for (FleetMemberAPI m : playerFleet.getFleetData().getMembersListCopy()) {
            unapplyStatsFromMember(m);
        }

        // Also strip from mothballed/stored player ships so removed vessels do not retain expired buffs
        unapplyStatsFromStoredShips();

        // Always strip legacy permanent officer doctrine modifiers if present
        OS_OfficerFriendship.unapplyLoyalBonus(playerFleet);
    }

    private static void unapplyStatsFromMember(FleetMemberAPI m) {
        if (m == null || m.getStats() == null) return;
        m.getStats().getSuppliesPerMonth().unmodify(BUFF_ID);
        m.getStats().getSuppliesPerMonth().unmodify(BUFF_ID + "_lobster");
        m.getStats().getSuppliesPerMonth().unmodify(BUFF_ID + "_lux");
        m.getStats().getMaxCombatReadiness().unmodify(BUFF_ID);
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID);
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID + "_path");
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID + "_gruel");
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID + "_lobster");
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID + "_lux");
        m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(BUFF_ID + "_relief");
        m.getStats().getRepairRatePercentPerDay().unmodify(BUFF_ID);
        m.getStats().getCrewLossMult().unmodify(BUFF_ID);
        m.getStats().getDynamic().getStat(Stats.CORONA_EFFECT_MULT).unmodify(BUFF_ID);
        m.getStats().getSuppliesToRecover().unmodify(BUFF_ID);
    }

    private static void unapplyStatsFromStoredShips() {
        if (Global.getSector() == null || Global.getSector().getEconomy() == null) return;
        for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
            SubmarketAPI storage = market.getSubmarket(Submarkets.SUBMARKET_STORAGE);
            if (storage == null) continue;
            CargoAPI cargo = storage.getCargoNullOk();
            if (cargo == null || cargo.getMothballedShips() == null) continue;
            for (FleetMemberAPI m : cargo.getMothballedShips().getMembersListCopy()) {
                unapplyStatsFromMember(m);
            }
        }
    }

    public static void syncOnLoad() {
        data.campaign.intel.OS_SpoonDirectoryIntel.addIntelIfNeeded();
        if (isBuffActive()) {
            lastHintText = null;
            applyStatsToFleet();
            ensureScriptAdded();
        } else {
            unapplyStatsFromFleet();
            if (Global.getSector() != null) {
                MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
                if (mem != null) {
                    mem.unset(KEY_TIMESTAMP);
                    mem.unset(KEY_DURATION);
                    mem.unset(KEY_FACTION);
                    mem.unset(KEY_STATION);
                    mem.unset("$os_officerPerson");
                }
            }
            clearCampaignHint();
        }
    }

    public static void clearCampaignHint() {
        if (Global.getSector() != null && Global.getSector().getCampaignUI() != null && activeHintSlot >= 0) {
            HintPanelAPI hintPanel = Global.getSector().getCampaignUI().getHintPanel();
            if (hintPanel != null && hintPanel.hasHint(activeHintSlot)) {
                if (!OS_ModConfig.isSmoothFadeOnExpiry()) {
                    hintPanel.setOpacity(activeHintSlot, 0f);
                }
                hintPanel.fadeOutHint(activeHintSlot);
            }
        }
        activeHintSlot = -1;
        lastHintText = null;
    }

    public void updateCampaignHint() {
        if (Global.getSector() == null || Global.getSector().getCampaignUI() == null) return;
        if (Global.getSector().getCampaignUI().isShowingDialog()) return;

        HintPanelAPI hintPanel = Global.getSector().getCampaignUI().getHintPanel();
        if (hintPanel == null) return;

        if (!isBuffActive()) {
            clearCampaignHint();
            return;
        }

        String hudStyle = OS_ModConfig.getHudStatusStyle();
        if (OS_ModConfig.STYLE_OFF.equalsIgnoreCase(hudStyle)) {
            clearCampaignHint();
            return;
        }

        int targetSlot = 0;
        try {
            if (com.fs.starfarer.api.impl.campaign.tutorial.TutorialMissionIntel.isTutorialInProgress()) {
                targetSlot = 1;
            }
        } catch (Throwable ignored) {}

        if (activeHintSlot >= 0 && activeHintSlot != targetSlot) {
            if (hintPanel.hasHint(activeHintSlot)) {
                hintPanel.fadeOutHint(activeHintSlot);
            }
        }
        activeHintSlot = targetSlot;

        String faction = getActiveFaction();
        float remaining = getDaysRemaining();
        String daysStr = String.format("%.1f", remaining);

        boolean warnLow = OS_ModConfig.isWarnLowDuration() && remaining < 1.0f;
        Color durationColor = warnLow ? Misc.getNegativeHighlightColor() : Misc.getHighlightColor();

        String text;
        String[] highlights;
        Color[] highlightColors;

        if (OS_ModConfig.STYLE_MINIMAL.equalsIgnoreCase(hudStyle)) {
            text = "Shore Leave: " + daysStr + "d";
            highlights = new String[]{daysStr + "d"};
            highlightColors = new Color[]{durationColor};
        } else if (OS_ModConfig.STYLE_FULL.equalsIgnoreCase(hudStyle)) {
            String meal = getMealName(faction);
            String perks = getShortPerkSummary(faction);
            text = "Shore Leave (" + meal + "): " + daysStr + "d - " + perks;
            highlights = new String[]{meal, daysStr + "d", perks};
            highlightColors = new Color[]{
                Misc.getHighlightColor(),
                durationColor,
                Misc.getPositiveHighlightColor()
            };
        } else {
            String compactPerk = getCompactHudPerk(faction);
            text = "Shore Leave: " + daysStr + "d (" + compactPerk + ")";
            highlights = new String[]{daysStr + "d", compactPerk};
            highlightColors = new Color[]{
                durationColor,
                Misc.getPositiveHighlightColor()
            };
        }

        String cacheKey = hudStyle + "|" + warnLow + "|" + text;
        if (!cacheKey.equals(lastHintText) || !hintPanel.hasHint(activeHintSlot)) {
            LabelAPI label = hintPanel.setHint(activeHintSlot, text, Misc.getBasePlayerColor());
            if (label != null) {
                label.setHighlight(highlights);
                label.setHighlightColors(highlightColors);
                if (warnLow) {
                    if (!label.isBlinking()) {
                        label.blink(2.0f, 1.5f);
                    }
                } else if (label.isBlinking()) {
                    label.stopBlinking();
                }
            }
            lastHintText = cacheKey;
        }
    }

    private int computeFleetMemberHash(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) return 0;
        int hash = 1;
        for (FleetMemberAPI m : fleet.getFleetData().getMembersListCopy()) {
            if (m.isFighterWing()) continue;
            hash = 31 * hash + (m.getId() != null ? m.getId().hashCode() : 0);
            hash = 31 * hash + (m.isCivilian() ? 1 : 0);
        }
        return hash;
    }

    @Override
    public boolean isDone() {
        return isDone;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(float amount) {
        if (isDone) return;
        if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) return;

        if (!isBuffActive()) {
            unapplyStatsFromFleet();
            MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
            if (mem != null) {
                mem.unset(KEY_TIMESTAMP);
                mem.unset(KEY_DURATION);
                mem.unset(KEY_FACTION);
                mem.unset(KEY_STATION);
            }
            clearCampaignHint();

            if (Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage("Your fleet's Shore Leave prep has worn off.", Misc.getNegativeHighlightColor());
            }

            isDone = true;
            return;
        }

        updateCampaignHint();

        // Sync stats if fleet roster changes (hashing actual member IDs so 1-for-1 ship swaps are detected)
        checkTimer += amount;
        if (checkTimer >= 1.0f) {
            checkTimer = 0f;
            int currentHash = computeFleetMemberHash(Global.getSector().getPlayerFleet());
            if (currentHash != lastFleetHash) {
                lastFleetHash = currentHash;
                applyStatsToFleet();
            }
        }
    }

    /** Called by Java deserialization if an instance was serialized in older savegames. */
    protected Object readResolve() {
        isDone = true;
        return this;
    }
}
