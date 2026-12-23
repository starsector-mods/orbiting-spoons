package data.campaign.rulecmd;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import data.campaign.OS_OfficerFriendship;
import data.campaign.buffs.OS_ShoreLeaveBuff;

public class OS_PickRandomOfficer extends BaseCommandPlugin {

    public static final String KEY_ACTIVE_OFFICER_ID = "$os_activeDiningOfficerId";
    public static final String OPT_SWITCH_PREFIX = "os_opt_switch_";

    public static class MenuItem {
        public final String optionId;
        public final String name;
        public final int basePrice;

        public MenuItem(String optionId, String name, int basePrice) {
            this.optionId = optionId;
            this.name = name;
            this.basePrice = basePrice;
        }
    }

    public static String getFactionId(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        if (memoryMap != null) {
            MemoryAPI factionMem = memoryMap.get(MemKeys.FACTION);
            if (factionMem != null && factionMem.contains("$id")) {
                String id = factionMem.getString("$id");
                if (id != null && !id.isEmpty()) return id;
            }
            MemoryAPI marketMem = memoryMap.get(MemKeys.MARKET);
            if (marketMem != null && marketMem.contains("$factionId")) {
                String id = marketMem.getString("$factionId");
                if (id != null && !id.isEmpty()) return id;
            }
        }
        if (dialog != null && dialog.getInteractionTarget() != null) {
            if (dialog.getInteractionTarget().getMarket() != null) {
                return dialog.getInteractionTarget().getMarket().getFactionId();
            }
            if (dialog.getInteractionTarget().getFaction() != null) {
                return dialog.getInteractionTarget().getFaction().getId();
            }
        }
        return "independent";
    }

    public static List<MenuItem> getMenuItems(String rawFactionId) {
        String key = OS_ShoreLeaveBuff.normalizeFactionKey(rawFactionId);
        List<MenuItem> items = new ArrayList<>();
        items.add(new MenuItem("orbiting_spoon_open_food_menu", OS_ShoreLeaveBuff.getMealName(key), OS_ShoreLeaveBuff.getMealPrice(key)));
        return items;
    }

    public static List<PersonAPI> getHumanOfficers() {
        List<PersonAPI> humanOfficers = new ArrayList<>();
        if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) return humanOfficers;
        List<OfficerDataAPI> allOfficers = Global.getSector().getPlayerFleet().getFleetData().getOfficersCopy();
        if (allOfficers == null) return humanOfficers;
        for (OfficerDataAPI data : allOfficers) {
            PersonAPI person = data.getPerson();
            if (person != null && !person.isAICore()) {
                humanOfficers.add(person);
            }
        }
        return humanOfficers;
    }

    public static PersonAPI getActiveOfficerFromMemory(Map<String, MemoryAPI> memoryMap) {
        String officerId = null;
        if (memoryMap != null) {
            MemoryAPI local = memoryMap.get(MemKeys.LOCAL);
            if (local != null && local.contains(KEY_ACTIVE_OFFICER_ID)) {
                officerId = local.getString(KEY_ACTIVE_OFFICER_ID);
            }
        }
        if (officerId == null && Global.getSector() != null) {
            MemoryAPI sectorMem = Global.getSector().getMemoryWithoutUpdate();
            if (sectorMem != null && sectorMem.contains(KEY_ACTIVE_OFFICER_ID)) {
                officerId = sectorMem.getString(KEY_ACTIVE_OFFICER_ID);
            }
        }
        if (officerId != null) {
            if ("crew".equals(officerId)) return null;
            if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getFleetData() != null) {
                for (OfficerDataAPI data : Global.getSector().getPlayerFleet().getFleetData().getOfficersCopy()) {
                    if (data.getPerson() != null && !data.getPerson().isAICore() && data.getPerson().getId().equals(officerId)) {
                        return data.getPerson();
                    }
                }
            }
        }
        return null;
    }

    public static void populateMainMenu(InteractionDialogAPI dialog, PersonAPI officer, int humanOfficerCount, String factionId) {
        if (dialog == null) return;
        OptionPanelAPI options = dialog.getOptionPanel();
        options.clearOptions();

        boolean isDigesting = OS_ShoreLeaveBuff.isDigesting();
        float digestionDays = OS_ShoreLeaveBuff.getDigestionDaysRemaining();
        String activeMeal = OS_ShoreLeaveBuff.getMealName(OS_ShoreLeaveBuff.getActiveFaction());

        String normalizedFaction = OS_ShoreLeaveBuff.normalizeFactionKey(factionId);
        String mealName = OS_ShoreLeaveBuff.getMealName(normalizedFaction);
        MarketAPI market = dialog.getInteractionTarget() != null ? dialog.getInteractionTarget().getMarket() : null;
        int finalPrice = OS_ShoreLeaveBuff.getRegionalMealPrice(
                normalizedFaction, market, OS_ShoreLeaveBuff.getSurvivalCateringCost());
        String priceFormatted = String.format("%,d", finalPrice);

        if (officer != null) {
            // CONTEXT A: Dining With Seated Officer (Wardroom Table)
            options.addOption("Order from 'The Orbiting Spoon' with " + officer.getNameString() + "...", "orbiting_spoon_open_food_menu");

            String menuTooltip = "Order a regional pre-sortie meal (" + mealName + " at " + priceFormatted + " credits) or a cargo hold banquet with " + officer.getNameString() + ".\n\n"
                    + "Regional Prep: " + OS_ShoreLeaveBuff.getMealPerkSummary(normalizedFaction)
                    + "\nOfficer Camaraderie & Mentoring XP apply to your seated officer.";
            if (isDigesting) {
                menuTooltip += "\n\n(Note: Your crew is currently digesting leftover " + activeMeal + " [" + String.format("%.1f", digestionDays) + " days remaining].)";
            }
            options.setTooltip("orbiting_spoon_open_food_menu", menuTooltip);

            MemoryAPI officerMem = officer.getMemoryWithoutUpdate();
            boolean talkOnCd = officerMem != null && officerMem.getBoolean("$os_chatted_talk");
            boolean portOnCd = officerMem != null && officerMem.getBoolean("$os_chatted_port");

            options.addOption("Discuss vessel readiness with " + officer.getNameString() + (talkOnCd ? " (chat cooldown)" : ""), "orbiting_spoon_chat_talk");
            options.setTooltip("orbiting_spoon_chat_talk", talkOnCd
                    ? "Converse with " + officer.getNameString() + " about readiness and doctrine (Camaraderie bonus on 7-day cooldown)."
                    : "Converse with " + officer.getNameString() + " about readiness and doctrine (+5% Camaraderie once per week).");

            boolean canMentor = OS_OfficerMentoring.canDoWarStories(officer);
            float daysRem = OS_OfficerMentoring.getWarStoriesDaysRemaining(officer);
            boolean canGainXP = OS_OfficerMentoring.canOfficerGainXP(officer);
            long mentorXP = OS_OfficerMentoring.calculateOfficerXP(officer);
            long bonusXP = OS_OfficerMentoring.calculateFleetBonusXP(officer, OS_OfficerMentoring.BASE_WARSTORIES_FLEET_BONUS_XP);
            String mentorOptId = "orbiting_spoon_mentor_warstories";
            if (canMentor) {
                String xpTag = canGainXP ? " (+" + Misc.getWithDGS(mentorXP) + " XP)" : " (+5% Camaraderie)";
                String xpDesc = Misc.isMercenary(officer)
                        ? "Mercenary officer: no Officer XP. Grants " + Misc.getWithDGS(bonusXP) + " Fleet Bonus XP and +5% Camaraderie (7-day cooldown)."
                        : canGainXP
                            ? "Grants " + Misc.getWithDGS(mentorXP) + " Officer XP, " + Misc.getWithDGS(bonusXP) + " Fleet Bonus XP, and +5% Camaraderie (7-day cooldown)."
                            : "Officer at max level: no Officer XP. Grants " + Misc.getWithDGS(bonusXP) + " Fleet Bonus XP and +5% Camaraderie (7-day cooldown).";
                options.addOption("Exchange war stories & mentor " + officer.getNameString() + xpTag, mentorOptId);
                options.setTooltip(mentorOptId, "Review combat telemetry with " + officer.getNameString() + ". " + xpDesc);
            } else {
                options.addOption("Exchange war stories & mentor " + officer.getNameString() + " [" + String.format("%.1f", daysRem) + "d cooldown]", mentorOptId);
                options.setEnabled(mentorOptId, false);
                options.setTooltip(mentorOptId, "Debriefed recently (" + String.format("%.1f", daysRem) + " days remaining).");
            }

            int respecCost = OS_OfficerFriendship.getRespecCreditCost(officer);
            options.addOption("Hold a Wardroom Tactical Debrief with " + officer.getNameString(), "orbiting_spoon_mentor_menu");
            options.setTooltip("orbiting_spoon_mentor_menu", "Unlearn an unwanted combat skill at 50%+ Camaraderie (1 Story Point & " + Misc.getDGSCredits(respecCost) + "; 50% credit discount at 75% Loyal Confidant).");

            options.addOption("Ask " + officer.getNameString() + " for station tactical assessment" + (portOnCd ? " (chat cooldown)" : ""), "orbiting_spoon_chat_officer_port");
            options.setTooltip("orbiting_spoon_chat_officer_port", portOnCd
                    ? "Get " + officer.getNameString() + "'s assessment of station defenses (Camaraderie bonus on 7-day cooldown)."
                    : "Get " + officer.getNameString() + "'s assessment of station defenses (+5% Camaraderie once per week).");

            if (humanOfficerCount > 1) {
                options.addOption("Turn to speak with another officer at the table...", "orbiting_spoon_switch_officer_menu");
                options.setTooltip("orbiting_spoon_switch_officer_menu", "Switch your seated dining partner to focus Camaraderie, mentoring XP, or skill retraining on another officer.");
            }

            options.addOption("Step out to dine with the deck crew", "os_opt_switch_crew");
            options.setTooltip("os_opt_switch_crew", "Leave the wardroom booth to sit with off-duty deckhands in the general mess hall.");

            options.addOption("Leave the mess hall and return to the concourse", "orbiting_spoon_leave");
            options.setTooltip("orbiting_spoon_leave", "Step back into the spaceport concourse.");
        } else {
            // CONTEXT B: Dining With Crew / Alone
            String marketName = market != null ? market.getName() : "this station";

            options.addOption("Order from 'The Orbiting Spoon' for the fleet...", "orbiting_spoon_open_food_menu");
            String menuTooltip = "Order a regional pre-sortie meal (" + mealName + " at " + priceFormatted + " credits) or a cargo hold banquet for the fleet.\n\n"
                    + "Regional Prep: " + OS_ShoreLeaveBuff.getMealPerkSummary(normalizedFaction);
            if (isDigesting) {
                menuTooltip += "\n\n(Note: Your crew is currently digesting leftover " + activeMeal + " [" + String.format("%.1f", digestionDays) + " days remaining].)";
            }
            options.setTooltip("orbiting_spoon_open_food_menu", menuTooltip);

            options.addOption("Listen to mess hall gossip and check crew spirits", "orbiting_spoon_chat_crew_morale");
            options.addOption("Ask crew's impression of " + marketName, "orbiting_spoon_chat_crew_port");
            options.addOption("Listen to dockside rumors and spacer gossip", "orbiting_spoon_chat_crew_rumors");

            if (OS_ShoreLeaveBuff.isBuffActive()) {
                options.addOption("Hear what the crew thinks of the food", "orbiting_spoon_chat_crew_meal");
            }

            if (humanOfficerCount > 0) {
                options.addOption("Return to the wardroom table with your officers...", "orbiting_spoon_switch_officer_menu");
                options.setTooltip("orbiting_spoon_switch_officer_menu", "Join your bridge officers to build Camaraderie, mentor them, or hold a skill retraining debrief.");
            }

            options.addOption("Leave the mess hall and return to the concourse", "orbiting_spoon_leave");
        }
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        String command = params != null && !params.isEmpty() ? params.get(0).getString(memoryMap) : "start";

        // Dynamic condition check for unlimited 0.98.5a officer roster switching
        if ("is_switch_option".equals(command)) {
            if (memoryMap == null || memoryMap.get(MemKeys.LOCAL) == null) return false;
            String opt = memoryMap.get(MemKeys.LOCAL).getString("$option");
            return opt != null && opt.startsWith(OPT_SWITCH_PREFIX) && !"os_opt_switch_crew".equals(opt);
        }

        if (dialog == null) return false;

        List<PersonAPI> humanOfficers = getHumanOfficers();
        int humanOfficerCount = humanOfficers.size();
        MemoryAPI sectorMem = Global.getSector().getMemoryWithoutUpdate();

        if ("switch_menu".equals(command)) {
            OptionPanelAPI options = dialog.getOptionPanel();
            options.clearOptions();
            dialog.getTextPanel().setFontSmallInsignia();
            dialog.getTextPanel().addParagraph("Select an officer to dine with, mentor, or retrain:", Misc.getHighlightColor());
            dialog.getTextPanel().setFontInsignia();

            for (PersonAPI p : humanOfficers) {
                int fs = OS_OfficerFriendship.getFriendship(p);
                String tier = OS_OfficerFriendship.getTierName(fs);
                String lvlLabel = OS_OfficerMentoring.formatOfficerLevel(p);
                boolean onLeave = OS_OfficerFriendship.isOfficerOnLeave(p);
                String dutyTag = onLeave ? " [On Leave]" : " [Active]";
                String optId = OPT_SWITCH_PREFIX + p.getId();
                options.addOption("Speak with " + p.getNameString() + dutyTag + " (" + lvlLabel + ", " + fs + "% " + tier + ")", optId);
                options.setTooltip(
                    optId,
                    "Duty Status: " + (onLeave ? "Inactive / On Leave (+5% dining Camaraderie on non-disliked meals & 5% less retraining strain)" : "Active Bridge Duty") +
                    "\nPersonality: " + (p.getPersonalityAPI() != null ? p.getPersonalityAPI().getDisplayName() : "Steady") +
                    "\nCamaraderie: " + fs + "% (" + tier + ")" +
                    "\nStatus: " + OS_OfficerFriendship.getFriendshipPerkSummary(p)
                );
            }

            options.addOption("Step away to dine with the deck crew instead", "os_opt_switch_crew");
            options.addOption("Return to the table", "orbiting_spoon_start_dispatch");
            return true;
        }

        if ("switch_to_selected".equals(command) || "switch_to_index".equals(command) || "switch_to".equals(command)) {
            String targetIdStr = null;
            if ("switch_to_selected".equals(command)) {
                if (memoryMap != null && memoryMap.get(MemKeys.LOCAL) != null) {
                    String opt = memoryMap.get(MemKeys.LOCAL).getString("$option");
                    if (opt != null && opt.startsWith(OPT_SWITCH_PREFIX)) {
                        targetIdStr = opt.substring(OPT_SWITCH_PREFIX.length());
                    }
                }
            } else if (params.size() > 1) {
                targetIdStr = params.get(1).getString(memoryMap);
            }
            if (targetIdStr != null && sectorMem != null) {
                if ("crew".equals(targetIdStr) || "-1".equals(targetIdStr)) {
                    sectorMem.set(KEY_ACTIVE_OFFICER_ID, "crew");
                    dialog.getTextPanel().addParagraph(
                        "You step away from the wardroom table to pull up a stool in the general mess hall with the deck crew.",
                        Misc.getTextColor()
                    );
                } else {
                    PersonAPI switched = null;
                    for (PersonAPI p : humanOfficers) {
                        if (targetIdStr.equals(p.getId())) {
                            switched = p;
                            break;
                        }
                    }
                    if (switched == null) {
                        try {
                            int idx = Integer.parseInt(targetIdStr);
                            if (idx >= 0 && idx < humanOfficers.size()) {
                                switched = humanOfficers.get(idx);
                            }
                        } catch (NumberFormatException ignored) {}
                    }
                    if (switched != null) {
                        sectorMem.set(KEY_ACTIVE_OFFICER_ID, switched.getId());
                        dialog.getTextPanel().addParagraph(
                            "You turn your attention across the table to " + switched.getNameString() + ".",
                            Misc.getTextColor()
                        );
                        dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), switched.getNameString());
                    }
                }
            }
            command = "start";
        }

        if ("main_menu".equals(command)) {
            PersonAPI officer = getActiveOfficerFromMemory(memoryMap);
            if (officer != null) {
                dialog.getVisualPanel().showPersonInfo(officer, true);
            } else {
                dialog.getVisualPanel().fadeVisualOut();
            }
            if (memoryMap != null && memoryMap.get(MemKeys.LOCAL) != null) {
                MemoryAPI local = memoryMap.get(MemKeys.LOCAL);
                if (officer != null) {
                    local.set("$os_hasOfficer", true, 0);
                    local.set("$os_officerName", officer.getNameString(), 0);
                    local.set("$os_officerPersonality", OS_OfficerFriendship.getPersonalityId(officer), 0);
                    local.set("$os_officerLevel", Math.max(1, officer.getStats().getLevel()), 0);
                    local.set(KEY_ACTIVE_OFFICER_ID, officer.getId(), 0);
                    local.set("$os_officerFriendship", OS_OfficerFriendship.getFriendship(officer), 0);
                    local.set("$os_officerTier", OS_OfficerFriendship.getTierName(OS_OfficerFriendship.getFriendship(officer)), 0);
                } else {
                    local.set("$os_hasOfficer", false, 0);
                    local.set("$os_officerName", "", 0);
                    local.set("$os_officerPersonality", "steady", 0);
                    local.set("$os_officerLevel", 1, 0);
                    local.set(KEY_ACTIVE_OFFICER_ID, "crew", 0);
                    local.unset("$os_officerFriendship");
                    local.unset("$os_officerTier");
                }
            }
            String factionId = getFactionId(dialog, memoryMap);
            populateMainMenu(dialog, officer, humanOfficerCount, factionId);
            return true;
        }

        if ("open_food_menu".equals(command) || "open_food_ui".equals(command)) {
            dialog.showCustomDialog(840f, 600f, new data.campaign.ui.OS_CustomFoodDialogDelegate(dialog, memoryMap));
            return true;
        }

        // Determine active dining partner
        String savedOfficerId = sectorMem != null && sectorMem.contains(KEY_ACTIVE_OFFICER_ID) ? sectorMem.getString(KEY_ACTIVE_OFFICER_ID) : null;
        PersonAPI chosenPerson = null;
        boolean hasOfficer = false;

        if (!"crew".equals(savedOfficerId) && !humanOfficers.isEmpty()) {
            if (savedOfficerId != null) {
                for (PersonAPI p : humanOfficers) {
                    if (p.getId().equals(savedOfficerId)) {
                        chosenPerson = p;
                        break;
                    }
                }
            }
            if (chosenPerson == null) {
                chosenPerson = humanOfficers.get(0);
                if (sectorMem != null) sectorMem.set(KEY_ACTIVE_OFFICER_ID, chosenPerson.getId());
            }
            hasOfficer = true;
        }

        if (humanOfficers.isEmpty() && sectorMem != null && !"crew".equals(savedOfficerId)) {
            sectorMem.unset(KEY_ACTIVE_OFFICER_ID);
        }

        String officerName = "";
        String officerPersonality = "steady";
        int officerLevel = 1;

        if (!hasOfficer || chosenPerson == null) {
            dialog.getVisualPanel().fadeVisualOut();
        } else {
            officerName = chosenPerson.getNameString();
            officerPersonality = OS_OfficerFriendship.getPersonalityId(chosenPerson);
            officerLevel = Math.max(1, chosenPerson.getStats().getLevel());
            dialog.getVisualPanel().showPersonInfo(chosenPerson, true);
        }

        // Clean up any legacy keys from ENTITY memory scope
        if (memoryMap != null && memoryMap.get(MemKeys.ENTITY) != null) {
            MemoryAPI entityMem = memoryMap.get(MemKeys.ENTITY);
            entityMem.unset("$os_officerPerson");
            entityMem.unset("$os_hasOfficer");
            entityMem.unset("$os_officerName");
            entityMem.unset("$os_officerPersonality");
            entityMem.unset("$os_officerLevel");
            entityMem.unset("$os_crewCount");
            entityMem.unset("$os_multiplier");
            entityMem.unset("$os_multiplierNum");
            entityMem.unset("$os_officerFriendship");
            entityMem.unset("$os_officerTier");
        }

        MarketAPI market = dialog.getInteractionTarget() != null ? dialog.getInteractionTarget().getMarket() : null;
        String marketName = market != null ? market.getName() : "the station";

        if (memoryMap != null && memoryMap.get(MemKeys.LOCAL) != null) {
            MemoryAPI local = memoryMap.get(MemKeys.LOCAL);
            local.set("$marketName", marketName, 0);
            local.set("$os_hasOfficer", hasOfficer, 0);
            local.set("$os_officerName", officerName, 0);
            local.set("$os_officerPersonality", officerPersonality, 0);
            local.set("$os_officerLevel", officerLevel, 0);
            if (chosenPerson != null) {
                local.set(KEY_ACTIVE_OFFICER_ID, chosenPerson.getId(), 0);
                local.set("$os_officerFriendship", OS_OfficerFriendship.getFriendship(chosenPerson), 0);
                local.set("$os_officerTier", OS_OfficerFriendship.getTierName(OS_OfficerFriendship.getFriendship(chosenPerson)), 0);
            } else {
                local.set(KEY_ACTIVE_OFFICER_ID, "crew", 0);
                local.unset("$os_officerFriendship");
                local.unset("$os_officerTier");
            }
        }

        if (sectorMem != null && sectorMem.contains("$os_officerPerson")) {
            sectorMem.unset("$os_officerPerson");
        }

        boolean isInitialEntrance = (params == null || params.isEmpty());
        if (isInitialEntrance && hasOfficer && chosenPerson != null && humanOfficers.size() > 1) {
            dialog.getTextPanel().addParagraph(
                "Your officers grab a broad booth near the fabricator. " + chosenPerson.getNameString() + " sits directly across from you.",
                Misc.getTextColor()
            );
            dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), chosenPerson.getNameString());
        }

        String factionId = getFactionId(dialog, memoryMap);
        populateMainMenu(dialog, chosenPerson, humanOfficerCount, factionId);
        return true;
    }
}
