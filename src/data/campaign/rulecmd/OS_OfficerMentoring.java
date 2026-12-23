package data.campaign.rulecmd;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI.SkillLevelAPI;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.plugins.OfficerLevelupPlugin;
import com.fs.starfarer.api.util.Misc;
import data.campaign.OS_OfficerFriendship;

/**
 * Handles friendship-driven officer mentoring, War Stories, and Wardroom Tactical Debriefs
 * (combat skill retraining). XP gains and respec credit discounts scale with Camaraderie.
 */
public class OS_OfficerMentoring extends BaseCommandPlugin {

    public static final int RESPEC_SP_COST = 1;
    public static final String OPT_REMOVE_PREFIX = "os_opt_remove_";

    public static final String KEY_LAST_MENTORING_TIMESTAMP = "$os_last_mentoring_ts";
    public static final float MENTORING_COOLDOWN_DAYS = 7.0f;

    public static final long BASE_DINING_FLEET_BONUS_XP = 8000L;
    public static final long BASE_WARSTORIES_FLEET_BONUS_XP = 10000L;

    public static PersonAPI getActiveOfficer(Map<String, MemoryAPI> memoryMap) {
        return OS_PickRandomOfficer.getActiveOfficerFromMemory(memoryMap);
    }

    /** Modest officer XP scaled by level and friendship tier. */
    public static long calculateOfficerXP(PersonAPI officer) {
        if (officer == null || officer.getStats() == null) return 2500L;
        int level = Math.max(1, officer.getStats().getLevel());
        long base = 2500L + (long) (level - 1) * 1000L;
        float mult = OS_OfficerFriendship.getMentoringXpMultiplier(officer);
        return Math.round(base * mult);
    }

    /** Fleet Bonus XP tied specifically to officer friendship & mentoring. */
    public static long calculateFleetBonusXP(PersonAPI officer, long baseBonusXp) {
        if (officer == null) return 0L;
        float mult = OS_OfficerFriendship.getMentoringXpMultiplier(officer);
        return Math.round(baseBonusXp * mult);
    }

    public static boolean canDoWarStories(PersonAPI officer) {
        if (officer == null) return false;
        MemoryAPI mem = officer.getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_LAST_MENTORING_TIMESTAMP)) return true;
        long lastTs = mem.getLong(KEY_LAST_MENTORING_TIMESTAMP);
        float elapsed = Global.getSector().getClock().getElapsedDaysSince(lastTs);
        return elapsed >= MENTORING_COOLDOWN_DAYS;
    }

    public static float getWarStoriesDaysRemaining(PersonAPI officer) {
        if (officer == null) return 0f;
        MemoryAPI mem = officer.getMemoryWithoutUpdate();
        if (mem == null || !mem.contains(KEY_LAST_MENTORING_TIMESTAMP)) return 0f;
        long lastTs = mem.getLong(KEY_LAST_MENTORING_TIMESTAMP);
        float elapsed = Global.getSector().getClock().getElapsedDaysSince(lastTs);
        return Math.max(0f, MENTORING_COOLDOWN_DAYS - elapsed);
    }

    public static OfficerDataAPI getOfficerData(PersonAPI officer) {
        if (officer == null || Global.getSector() == null
                || Global.getSector().getPlayerFleet() == null
                || Global.getSector().getPlayerFleet().getFleetData() == null) {
            return null;
        }
        return Global.getSector().getPlayerFleet().getFleetData().getOfficerData(officer);
    }

    public static int getOfficerMaxLevel(PersonAPI officer) {
        if (officer == null) return 5;
        try {
            Object rawPlugin = Global.getSettings().getPlugin("officerLevelUp");
            if (rawPlugin instanceof OfficerLevelupPlugin) {
                return ((OfficerLevelupPlugin) rawPlugin).getMaxLevel(officer);
            }
        } catch (Throwable ignored) {}
        return 5;
    }

    public static boolean canOfficerGainXP(PersonAPI officer) {
        if (officer == null || officer.getStats() == null) return false;
        if (Misc.isMercenary(officer)) return false;
        return officer.getStats().getLevel() < getOfficerMaxLevel(officer);
    }

    public static String formatOfficerLevel(PersonAPI officer) {
        if (officer == null || officer.getStats() == null) return "Lvl 1";
        int lvl = Math.max(1, officer.getStats().getLevel());
        OfficerDataAPI data = getOfficerData(officer);
        if (data != null && data.canLevelUp()) {
            return "Lvl " + lvl + " [Level-Up Ready]";
        }
        return "Lvl " + lvl;
    }

    /**
     * Awards mentoring Officer XP (via OfficerDataAPI so clamping, mercenary exclusion,
     * and level-up picks match vanilla) and friendship-scaled Fleet Bonus XP.
     * Dining without an officer does not print free Fleet Bonus XP.
     */
    public static void awardDiningExperience(InteractionDialogAPI dialog, PersonAPI officer) {
        if (Global.getSector() == null || officer == null || officer.getStats() == null) return;

        OfficerDataAPI data = getOfficerData(officer);
        long officerXP = calculateOfficerXP(officer);

        if (dialog != null && dialog.getTextPanel() != null) {
            dialog.getTextPanel().setFontSmallInsignia();
        }

        if (Misc.isMercenary(officer)) {
            if (dialog != null && dialog.getTextPanel() != null) {
                dialog.getTextPanel().addParagraph(
                    officer.getNameString() + " is a mercenary contractor and does not gain Officer XP.",
                    Misc.getGrayColor()
                );
            }
        } else if (!canOfficerGainXP(officer)) {
            if (dialog != null && dialog.getTextPanel() != null) {
                dialog.getTextPanel().addParagraph(
                    officer.getNameString() + " is already at maximum officer level (" + officer.getStats().getLevel() + ").",
                    Misc.getGrayColor()
                );
            }
        } else if (data != null) {
            boolean couldLevelBefore = data.canLevelUp();
            data.addXP(officerXP, null, true);
            boolean canLevelAfter = data.canLevelUp();
            if (!couldLevelBefore && canLevelAfter && !data.isMadePicks()) {
                data.makeSkillPicks();
            }

            if (dialog != null && dialog.getTextPanel() != null) {
                int fs = OS_OfficerFriendship.getFriendship(officer);
                String tier = OS_OfficerFriendship.getTierName(fs);

                dialog.getTextPanel().addParagraph(
                    officer.getNameString() + " gained " + Misc.getWithDGS(officerXP) + " Officer XP from wardroom mentoring (" + tier + ").",
                    Misc.getPositiveHighlightColor()
                );
                dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), officer.getNameString(), Misc.getWithDGS(officerXP), tier);

                if (!couldLevelBefore && canLevelAfter) {
                    dialog.getTextPanel().addParagraph(
                        officer.getNameString() + " is ready to level up! Allocate their new skill point in your fleet officer screen.",
                        Misc.getPositiveHighlightColor()
                    );
                    dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), "ready to level up");
                }
            }
        }

        if (dialog != null && dialog.getTextPanel() != null) {
            dialog.getTextPanel().setFontInsignia();
        }

        long fleetBonus = calculateFleetBonusXP(officer, BASE_DINING_FLEET_BONUS_XP);
        if (fleetBonus > 0 && Global.getSector().getPlayerStats() != null) {
            Global.getSector().getPlayerStats().setBonusXPGainReason("from dining & mentoring " + officer.getNameString());
            Global.getSector().getPlayerStats().addBonusXP(fleetBonus, true, dialog != null ? dialog.getTextPanel() : null, true);
        }
    }

    /** Dynamically returns all learned combat officer skills (vanilla and modded). */
    public static List<SkillLevelAPI> getLearnedCombatSkills(PersonAPI officer) {
        List<SkillLevelAPI> list = new ArrayList<>();
        if (officer == null || officer.getStats() == null) return list;
        for (SkillLevelAPI sl : officer.getStats().getSkillsCopy()) {
            if (sl.getSkill() != null && sl.getSkill().isCombatOfficerSkill() && sl.getLevel() > 0) {
                list.add(sl);
            }
        }
        return list;
    }

    public static boolean hasSkill(PersonAPI officer, String skillId) {
        if (officer == null || officer.getStats() == null || skillId == null) return false;
        return officer.getStats().getSkillLevel(skillId) > 0;
    }

    private String getSelectedOption(Map<String, MemoryAPI> memoryMap) {
        if (memoryMap == null) return null;
        MemoryAPI local = memoryMap.get(MemKeys.LOCAL);
        if (local != null && local.contains("$option")) {
            return local.getString("$option");
        }
        return null;
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        String action = params != null && !params.isEmpty() ? params.get(0).getString(memoryMap) : "menu";

        // Condition check for dynamic skill removal rule in rules.csv
        if ("is_remove_option".equals(action)) {
            String opt = getSelectedOption(memoryMap);
            return opt != null && opt.startsWith(OPT_REMOVE_PREFIX);
        }

        if (dialog == null) return false;

        PersonAPI officer = getActiveOfficer(memoryMap);
        if (officer == null) {
            dialog.getTextPanel().addParagraph("No officer is currently seated at the table.", Misc.getNegativeHighlightColor());
            OptionPanelAPI options = dialog.getOptionPanel();
            options.clearOptions();
            options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
            return true;
        }

        // Handle conversation friendship boost
        if ("add_chat_friendship".equals(action)) {
            String topic = params.size() > 1 ? params.get(1).getString(memoryMap) : "general";
            String key = "$os_chatted_" + topic;
            MemoryAPI mem = officer.getMemoryWithoutUpdate();
            if (mem != null && !mem.getBoolean(key)) {
                mem.set(key, true, 7.0f);
                OS_OfficerFriendship.addFriendship(officer, 5, dialog);
            }
            return true;
        }

        dialog.getVisualPanel().showPersonInfo(officer, true);

        if ("war_stories".equals(action) || "mentor_warstories".equals(action)) {
            executeWarStories(dialog, officer, memoryMap);
            return true;
        }

        if ("do_remove_selected".equals(action) || "do_remove".equals(action)) {
            String skillId = null;
            if ("do_remove_selected".equals(action)) {
                String opt = getSelectedOption(memoryMap);
                if (opt != null && opt.startsWith(OPT_REMOVE_PREFIX)) {
                    skillId = opt.substring(OPT_REMOVE_PREFIX.length());
                }
            } else if (params.size() > 1) {
                skillId = params.get(1).getString(memoryMap);
            }

            if (skillId != null && hasSkill(officer, skillId) && OS_OfficerFriendship.canRetrain(officer)) {
                performSkillRemoval(dialog, officer, skillId);
            } else if (skillId != null && !OS_OfficerFriendship.canRetrain(officer)) {
                dialog.getTextPanel().addParagraph(
                    "Requires 50% Camaraderie [Trusted Comrade] before " + officer.getNameString() + " will retrain a combat skill.",
                    Misc.getNegativeHighlightColor()
                );
            }
            showDeleterMenu(dialog, officer);
            return true;
        }

        showDeleterMenu(dialog, officer);
        return true;
    }

    private void performSkillRemoval(InteractionDialogAPI dialog, PersonAPI officer, String skillId) {
        if (!OS_OfficerFriendship.canRetrain(officer)) {
            dialog.getTextPanel().addParagraph(
                "Requires 50% Camaraderie [Trusted Comrade] before " + officer.getNameString() + " will retrain a combat skill.",
                Misc.getNegativeHighlightColor()
            );
            return;
        }

        int curLevel = officer.getStats().getLevel();
        int maxLevel = getOfficerMaxLevel(officer);
        if (curLevel <= 0 || curLevel > maxLevel) {
            dialog.getTextPanel().addParagraph(
                "Cannot safely refund a skill point for " + officer.getNameString() + " at level " + curLevel + " (current officer max level: " + maxLevel + ").",
                Misc.getNegativeHighlightColor()
            );
            return;
        }

        int respecCreditCost = OS_OfficerFriendship.getRespecCreditCost(officer);
        int playerSP = (Global.getSector() != null && Global.getSector().getPlayerStats() != null)
                ? Global.getSector().getPlayerStats().getStoryPoints() : 0;
        float playerCredits = (Global.getSector() != null && Global.getSector().getPlayerFleet() != null
                && Global.getSector().getPlayerFleet().getCargo() != null)
                ? Global.getSector().getPlayerFleet().getCargo().getCredits().get() : 0;

        if (playerSP < RESPEC_SP_COST || playerCredits < respecCreditCost) {
            dialog.getTextPanel().addParagraph(
                "You do not have enough Story Points or credits to finance this tactical retraining session.",
                Misc.getNegativeHighlightColor()
            );
            return;
        }

        SkillSpecAPI spec = Global.getSettings().getSkillSpec(skillId);
        String skillName = spec != null ? spec.getName() : skillId;

        // 1. Spend 1 Story Point (100% bonus XP returned)
        if (Global.getSector() != null && Global.getSector().getPlayerStats() != null) {
            Global.getSector().getPlayerStats().spendStoryPoints(
                RESPEC_SP_COST,
                true,
                dialog.getTextPanel(),
                true,
                1f,
                "Unlearned " + skillName + " for " + officer.getNameString() + " during wardroom tactical debrief"
            );
        }

        // 2. Deduct credits (standard: 100k / 50k Loyal; Survival: 50k / 25k Loyal)
        if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getCargo() != null) {
            Global.getSector().getPlayerFleet().getCargo().getCredits().subtract(respecCreditCost);
            AddRemoveCommodity.addCreditsLossText(respecCreditCost, dialog.getTextPanel());
        }

        // 3. Cleanly unlearn skill and guarantee enough XP for the refunded level-up pick
        officer.getStats().setSkillLevel(skillId, 0f);
        officer.getStats().setLevel(curLevel - 1);
        try {
            Object rawPlugin = Global.getSettings().getPlugin("officerLevelUp");
            if (rawPlugin instanceof OfficerLevelupPlugin) {
                long requiredXp = ((OfficerLevelupPlugin) rawPlugin).getXPForLevel(curLevel);
                if (officer.getStats().getXP() < requiredXp) {
                    officer.getStats().setXP(requiredXp);
                }
            }
        } catch (Throwable ignored) {}
        officer.getStats().refreshCharacterStatsEffects();

        // Trigger skill pick generation only if picks have not already been rolled
        OfficerDataAPI data = getOfficerData(officer);
        if (data != null && data.canLevelUp() && !data.isMadePicks()) {
            data.makeSkillPicks();
        }

        // 4. Log feedback & reaction
        dialog.getTextPanel().setFontSmallInsignia();
        dialog.getTextPanel().addParagraph(
            officer.getNameString() + " has unlearned " + skillName + ". 1 skill point refunded for retraining in the fleet officer screen!",
            Misc.getPositiveHighlightColor()
        );
        dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), skillName, "1 skill point refunded");
        dialog.getTextPanel().setFontInsignia();

        String reaction = OS_OfficerFriendship.getRetrainingReactionText(officer, skillName);
        if (!reaction.isEmpty()) {
            dialog.getTextPanel().addParagraph(reaction, Misc.getTextColor());
        }

        // 5. Personality-based Camaraderie strain
        int delta = OS_OfficerFriendship.getRetrainingCamaraderieDelta(officer);
        OS_OfficerFriendship.addFriendship(officer, delta, dialog);
    }

    public static void executeWarStories(InteractionDialogAPI dialog, PersonAPI officer, Map<String, MemoryAPI> memoryMap) {
        if (dialog == null || officer == null) return;

        OptionPanelAPI options = dialog.getOptionPanel();
        options.clearOptions();
        dialog.getVisualPanel().showPersonInfo(officer, true);

        if (!canDoWarStories(officer)) {
            float daysRemaining = getWarStoriesDaysRemaining(officer);
            String daysStr = String.format("%.1f", daysRemaining);
            dialog.getTextPanel().addParagraph(
                officer.getNameString() + " shakes their head with a faint smile. \"We already went through the telemetry logs recently, Captain. Let's make some new combat logs out in the black first.\"",
                Misc.getTextColor()
            );
            dialog.getTextPanel().setFontSmallInsignia();
            dialog.getTextPanel().addParagraph(
                "(Tactical Mentoring on cooldown: " + daysStr + " days remaining before " + officer.getNameString() + " is ready for another session).",
                Misc.getHighlightColor()
            );
            dialog.getTextPanel().setFontInsignia();

            options.addOption("Hold a Wardroom Tactical Debrief (Skill Retraining)", "orbiting_spoon_mentor_menu");
            options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
            return;
        }

        officer.getMemoryWithoutUpdate().set(KEY_LAST_MENTORING_TIMESTAMP, Global.getSector().getClock().getTimestamp());

        String personality = OS_OfficerFriendship.getPersonalityId(officer);
        String narrative;
        switch (personality) {
            case "timid":
                narrative = "You and " + officer.getNameString() + " spread telemetry printouts across the booth, walking through defensive screening angles and missile interception envelopes. " + officer.getNameString() + " relaxes visibly, taking careful notes.";
                break;
            case "cautious":
                narrative = "Over cooling mugs of coffee, you and " + officer.getNameString() + " dissect flux dissipation curves and weapon range brackets from recent sorties, sharpening their standoff judgment.";
                break;
            case "aggressive":
                narrative = "Plates rattle as " + officer.getNameString() + " leans over the table, debating assault vectors and breakthrough timings. You trade hard-won lessons on coordinating alpha-strikes before enemy escorts react.";
                break;
            case "reckless":
                narrative = "Over clattering mugs, " + officer.getNameString() + " grins as you swap close-quarters war stories—quietly drilling when to cycle shields before hull integrity fails.";
                break;
            case "steady":
            default:
                narrative = "You and " + officer.getNameString() + " sit back with warm mugs, comparing notes on bridge discipline under fire and reading battle lines when proximity alarms are screaming.";
                break;
        }

        dialog.getTextPanel().addParagraph(narrative, Misc.getTextColor());

        // Apply Camaraderie before computing XP tier (matches dining flow)
        OS_OfficerFriendship.addFriendship(officer, 5, dialog);

        OfficerDataAPI data = getOfficerData(officer);
        long officerXP = calculateOfficerXP(officer);

        dialog.getTextPanel().setFontSmallInsignia();
        if (Misc.isMercenary(officer)) {
            dialog.getTextPanel().addParagraph(
                officer.getNameString() + " is a mercenary contractor and does not gain Officer XP.",
                Misc.getGrayColor()
            );
        } else if (!canOfficerGainXP(officer)) {
            dialog.getTextPanel().addParagraph(
                officer.getNameString() + " is already at maximum officer level (" + officer.getStats().getLevel() + ").",
                Misc.getGrayColor()
            );
        } else if (data != null) {
            boolean couldLevelBefore = data.canLevelUp();
            data.addXP(officerXP, null, true);
            boolean canLevelAfter = data.canLevelUp();
            if (!couldLevelBefore && canLevelAfter && !data.isMadePicks()) {
                data.makeSkillPicks();
            }

            dialog.getTextPanel().addParagraph(
                officer.getNameString() + " gained " + Misc.getWithDGS(officerXP) + " Officer XP from the mentoring session!",
                Misc.getPositiveHighlightColor()
            );
            dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), officer.getNameString(), Misc.getWithDGS(officerXP));

            if (!couldLevelBefore && canLevelAfter) {
                dialog.getTextPanel().addParagraph(
                    officer.getNameString() + " is ready to level up! A new skill point is available in your fleet officer screen.",
                    Misc.getPositiveHighlightColor()
                );
                dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), "ready to level up");
            }
        }
        dialog.getTextPanel().setFontInsignia();

        long fleetBonus = calculateFleetBonusXP(officer, BASE_WARSTORIES_FLEET_BONUS_XP);
        if (fleetBonus > 0 && Global.getSector() != null && Global.getSector().getPlayerStats() != null) {
            Global.getSector().getPlayerStats().setBonusXPGainReason("from tactical mentoring & war stories with " + officer.getNameString());
            Global.getSector().getPlayerStats().addBonusXP(fleetBonus, true, dialog.getTextPanel(), true);
        }

        if (Global.getSoundPlayer() != null) {
            Global.getSoundPlayer().playUISound("ui_char_level_up", 1f, 1f);
        }

        options.addOption("Hold a Wardroom Tactical Debrief (Skill Retraining)", "orbiting_spoon_mentor_menu");
        options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
    }

    public static void showDeleterMenu(InteractionDialogAPI dialog, PersonAPI officer) {
        OptionPanelAPI options = dialog.getOptionPanel();
        options.clearOptions();

        int friendship = OS_OfficerFriendship.getFriendship(officer);
        String tier = OS_OfficerFriendship.getTierName(friendship);

        if (!OS_OfficerFriendship.canRetrain(officer)) {
            dialog.getTextPanel().addParagraph(
                officer.getNameString() + " shakes their head over their mug. \"We haven't flown together long enough for me to rewrite my combat habits, Captain. Build up our trust over a few more meals and sorties first.\"",
                Misc.getTextColor()
            );
            dialog.getTextPanel().setFontSmallInsignia();
            dialog.getTextPanel().addParagraph(
                "(Requires 50% Camaraderie [Trusted Comrade] to unlock skill retraining; 75% [Loyal Confidant] cuts the credit cost in half. Current: " + friendship + "% [" + tier + "]).",
                Misc.getHighlightColor()
            );
            dialog.getTextPanel().setFontInsignia();

            options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
            return;
        }

        int respecCreditCost = OS_OfficerFriendship.getRespecCreditCost(officer);
        boolean isLoyal = OS_OfficerFriendship.isLoyal(officer);
        int rawLevel = officer.getStats().getLevel();
        int maxLevel = getOfficerMaxLevel(officer);
        int displayLevel = Math.max(1, rawLevel);
        boolean hasPendingPick = getOfficerData(officer) != null && getOfficerData(officer).canLevelUp();
        boolean canSafelyRemove = rawLevel > 0 && rawLevel <= maxLevel;
        List<SkillLevelAPI> learned = getLearnedCombatSkills(officer);
        int currentSkills = learned.size();
        int openSlots = Math.max(0, rawLevel - currentSkills);

        int playerSP = (Global.getSector() != null && Global.getSector().getPlayerStats() != null)
                ? Global.getSector().getPlayerStats().getStoryPoints() : 0;
        float playerCredits = (Global.getSector() != null && Global.getSector().getPlayerFleet() != null
                && Global.getSector().getPlayerFleet().getCargo() != null)
                ? Global.getSector().getPlayerFleet().getCargo().getCredits().get() : 0;

        dialog.getTextPanel().setFontSmallInsignia();
        dialog.getTextPanel().addParagraph(
            "Wardroom Tactical Debrief: " + officer.getNameString() + " (Level " + displayLevel + (hasPendingPick ? " [Level-Up Ready]" : "") + " - Camaraderie: " + friendship + "% [" + tier + "])",
            Misc.getHighlightColor()
        );
        dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), officer.getNameString(), friendship + "% [" + tier + "]");

        String discountTag = isLoyal ? " [Loyal Confidant 50% Discount]" : "";
        dialog.getTextPanel().addParagraph(
            "Available Resources: " + playerSP + " Story Point" + (playerSP == 1 ? "" : "s") + " | " + Misc.getDGSCredits(playerCredits) + " (Cost: " + RESPEC_SP_COST + " SP & " + Misc.getDGSCredits(respecCreditCost) + discountTag + ")",
            Misc.getHighlightColor()
        );
        dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), String.valueOf(playerSP), Misc.getDGSCredits(playerCredits), RESPEC_SP_COST + " SP", Misc.getDGSCredits(respecCreditCost));
        dialog.getTextPanel().setFontInsignia();

        StringBuilder sb = new StringBuilder();
        sb.append(officer.getNameString()).append(" spreads flight-recorder slates across the table.\n\n");
        sb.append("\"Scrubbing ingrained combat reflexes takes hours of telemetry review and bridge drills, Captain. Tell me which doctrine to retire from my regimen.\"\n\n");
        sb.append("Current Combat Skills (").append(currentSkills).append("/").append(Math.max(rawLevel, currentSkills)).append(" slots utilized):\n");
        if (learned.isEmpty()) {
            sb.append("  - No combat skills currently learned");
        } else {
            for (SkillLevelAPI sl : learned) {
                sb.append("  - ").append(sl.getSkill().getName());
                if (sl.getLevel() > 1.0f) sb.append(" [Elite]");
                sb.append("\n");
            }
        }
        if (openSlots > 0) {
            sb.append("\nAvailable unspent skill slots: ").append(openSlots).append(" (Allocate via fleet officer screen)");
        }
        if (hasPendingPick) {
            sb.append("\nPending level-up pick ready in the fleet officer screen.");
        }
        dialog.getTextPanel().addParagraph(sb.toString().trim(), Misc.getTextColor());

        if (!canSafelyRemove) {
            dialog.getTextPanel().addParagraph(
                "Skill retraining unavailable: officer level (" + rawLevel + ") cannot be safely refunded under your current max officer level (" + maxLevel + ").",
                Misc.getNegativeHighlightColor()
            );
        } else if (learned.isEmpty()) {
            dialog.getTextPanel().addParagraph(officer.getNameString() + " has no learned combat skills to forget.", Misc.getGrayColor());
        } else {
            for (SkillLevelAPI sl : learned) {
                String skillId = sl.getSkill().getId();
                String skillName = sl.getSkill().getName();
                boolean isElite = sl.getLevel() > 1.0f;
                String optId = OPT_REMOVE_PREFIX + skillId;

                options.addOption("Forget " + skillName + (isElite ? " [Elite]" : "") + " (" + RESPEC_SP_COST + " SP, " + Misc.getDGSCredits(respecCreditCost) + ")", optId);

                boolean canAffordSP = playerSP >= RESPEC_SP_COST;
                boolean canAffordCredits = playerCredits >= respecCreditCost;
                boolean canAfford = canAffordSP && canAffordCredits;

                String desc = sl.getSkill().getDescription();
                if (desc == null || desc.isEmpty()) desc = "Combat doctrine skill.";

                String costReason = "";
                if (!canAfford) {
                    options.setEnabled(optId, false);
                    if (!canAffordSP && !canAffordCredits) {
                        costReason = "\n\nCannot unlearn: Insufficient resources (Need " + RESPEC_SP_COST + " SP & " + Misc.getDGSCredits(respecCreditCost) + ").";
                    } else if (!canAffordSP) {
                        costReason = "\n\nCannot unlearn: Requires " + RESPEC_SP_COST + " Story Point.";
                    } else {
                        costReason = "\n\nCannot unlearn: Requires " + Misc.getDGSCredits(respecCreditCost) + ".";
                    }
                }

                String eliteWarning = isElite
                        ? "\n\nWarning: Unlearning an Elite skill does NOT refund the Story Point spent to make it elite."
                        : "";
                int strain = OS_OfficerFriendship.getRetrainingCamaraderieDelta(officer);

                options.setTooltip(
                    optId,
                    "Unlearn " + skillName + ".\n\n" + desc +
                    "\n\nRefunds 1 skill point to re-spend in your fleet officer screen." +
                    "\nCost: " + RESPEC_SP_COST + " Story Point (100% bonus XP) and " + Misc.getDGSCredits(respecCreditCost) + discountTag + "." +
                    "\nCamaraderie Strain: " + strain + "%." + eliteWarning + costReason
                );
            }
        }

        options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
    }
}
