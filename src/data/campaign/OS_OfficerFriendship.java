package data.campaign;

import java.util.List;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.Misc;

/**
 * Manages officer Camaraderie (0-100%), personality meal preferences, and
 * friendship-driven progression for skill retraining and mentoring XP.
 */
public class OS_OfficerFriendship {

    public static final String KEY_FRIENDSHIP = "$os_friendship";
    public static final String BUFF_ID_OFFICER = "os_officer_camaraderie";

    public static final int THRESHOLD_RETRAIN = 50;
    public static final int THRESHOLD_LOYAL = 75;

    public static final int BASE_RESPEC_CREDITS = 100000;
    public static final int LOYAL_RESPEC_CREDITS = 50000;
    public static final int SURVIVAL_BASE_RESPEC_CREDITS = 50000;
    public static final int SURVIVAL_LOYAL_RESPEC_CREDITS = 25000;
    public static final float SHORE_LEAVE_SYNERGY_DAYS = 2f;

    public static boolean isSurvivalMode() {
        try {
            return Misc.isExtended();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Returns true if the officer is currently inactive / on leave in the player fleet (0.98.5a reserve duty). */
    public static boolean isOfficerOnLeave(PersonAPI person) {
        if (person == null || com.fs.starfarer.api.Global.getSector() == null
                || com.fs.starfarer.api.Global.getSector().getPlayerFleet() == null
                || com.fs.starfarer.api.Global.getSector().getPlayerFleet().getFleetData() == null) {
            return false;
        }
        OfficerDataAPI data = com.fs.starfarer.api.Global.getSector().getPlayerFleet().getFleetData().getOfficerData(person);
        return data != null && !data.isActivated();
    }

    public static int getFriendship(PersonAPI person) {
        if (person == null) return 0;
        MemoryAPI mem = person.getMemoryWithoutUpdate();
        if (mem == null) return 0;
        if (!mem.contains(KEY_FRIENDSHIP)) {
            mem.set(KEY_FRIENDSHIP, 15);
            return 15;
        }
        return Math.max(0, Math.min(100, mem.getInt(KEY_FRIENDSHIP)));
    }

    public static void setFriendship(PersonAPI person, int value) {
        if (person == null) return;
        MemoryAPI mem = person.getMemoryWithoutUpdate();
        if (mem != null) {
            mem.set(KEY_FRIENDSHIP, Math.max(0, Math.min(100, value)));
        }
    }

    public static int addFriendship(PersonAPI person, int delta, InteractionDialogAPI dialog) {
        if (person == null) return 0;
        int current = getFriendship(person);
        int next = Math.max(0, Math.min(100, current + delta));
        int appliedDelta = next - current;
        setFriendship(person, next);

        if (dialog != null && dialog.getTextPanel() != null && appliedDelta != 0) {
            String tierOld = getTierName(current);
            String tierNew = getTierName(next);

            dialog.getTextPanel().setFontSmallInsignia();
            if (appliedDelta > 0) {
                String deltaStr = "+" + appliedDelta;
                if (!tierOld.equals(tierNew)) {
                    dialog.getTextPanel().addParagraph(
                        person.getNameString() + "'s camaraderie increased by " + deltaStr + "%! Reached " + tierNew + " (" + next + "%).",
                        Misc.getPositiveHighlightColor()
                    );
                    dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), deltaStr + "%", tierNew, next + "%");
                } else {
                    dialog.getTextPanel().addParagraph(
                        person.getNameString() + "'s camaraderie increased by " + deltaStr + "% (Current: " + next + "% - " + tierNew + ").",
                        Misc.getPositiveHighlightColor()
                    );
                    dialog.getTextPanel().highlightInLastPara(Misc.getHighlightColor(), deltaStr + "%", next + "%");
                }
            } else {
                String deltaStr = String.valueOf(appliedDelta);
                if (!tierOld.equals(tierNew)) {
                    dialog.getTextPanel().addParagraph(
                        person.getNameString() + "'s camaraderie decreased by " + deltaStr + "%! Dropped to " + tierNew + " (" + next + "%).",
                        Misc.getNegativeHighlightColor()
                    );
                    dialog.getTextPanel().highlightInLastPara(Misc.getNegativeHighlightColor(), deltaStr + "%", tierNew, next + "%");
                    if (current >= THRESHOLD_RETRAIN && next < THRESHOLD_RETRAIN) {
                        dialog.getTextPanel().addParagraph(
                            "Warning: Camaraderie has fallen below Trusted Comrade. Tactical doctrine retraining is locked until trust is restored.",
                            Misc.getNegativeHighlightColor()
                        );
                    } else if (current >= THRESHOLD_LOYAL && next < THRESHOLD_LOYAL) {
                        dialog.getTextPanel().addParagraph(
                            "Warning: Camaraderie has fallen below Loyal Confidant. The 50% retraining credit discount and +2d Shore Leave synergy are lost until trust is restored.",
                            Misc.getNegativeHighlightColor()
                        );
                    }
                } else {
                    dialog.getTextPanel().addParagraph(
                        person.getNameString() + "'s camaraderie decreased by " + deltaStr + "% (Current: " + next + "% - " + tierNew + ").",
                        Misc.getNegativeHighlightColor()
                    );
                    dialog.getTextPanel().highlightInLastPara(Misc.getNegativeHighlightColor(), deltaStr + "%", next + "%");
                }
            }
            dialog.getTextPanel().setFontInsignia();
        }
        return next;
    }

    public static String getTierName(int friendship) {
        if (friendship >= THRESHOLD_LOYAL) {
            return "Loyal Confidant";
        } else if (friendship >= THRESHOLD_RETRAIN) {
            return "Trusted Comrade";
        } else if (friendship >= 25) {
            return "Favorable Colleague";
        } else {
            return "Professional Acquaintance";
        }
    }

    public static boolean canRetrain(PersonAPI person) {
        return getFriendship(person) >= THRESHOLD_RETRAIN;
    }

    public static boolean isLoyal(PersonAPI person) {
        return getFriendship(person) >= THRESHOLD_LOYAL;
    }

    /** Credit cost for Wardroom Tactical Debrief (50% discount at Loyal Confidant; scaled for Survival Mode). */
    public static int getRespecCreditCost(PersonAPI person) {
        if (isSurvivalMode()) {
            return isLoyal(person) ? SURVIVAL_LOYAL_RESPEC_CREDITS : SURVIVAL_BASE_RESPEC_CREDITS;
        }
        return isLoyal(person) ? LOYAL_RESPEC_CREDITS : BASE_RESPEC_CREDITS;
    }

    /** Mentoring & Fleet Bonus XP multiplier tied to officer friendship tier. */
    public static float getMentoringXpMultiplier(PersonAPI person) {
        int fs = getFriendship(person);
        if (fs >= THRESHOLD_LOYAL) return 1.50f;
        if (fs >= THRESHOLD_RETRAIN) return 1.25f;
        if (fs >= 25) return 1.10f;
        return 1.00f;
    }

    /** Grants +2 days Shore Leave duration when dining with a Loyal Confidant or on a base-liked dish. */
    public static float getShoreLeaveBonusDays(PersonAPI officer, String rawFactionId) {
        if (officer == null) return 0f;
        if (isLoyal(officer) || getBaseMealCamaraderieDelta(officer, rawFactionId) >= 15) {
            return SHORE_LEAVE_SYNERGY_DAYS;
        }
        return 0f;
    }

    public static String getFriendshipPerkSummary(PersonAPI person) {
        int fs = getFriendship(person);
        int baseCost = isSurvivalMode() ? SURVIVAL_BASE_RESPEC_CREDITS : BASE_RESPEC_CREDITS;
        int loyalCost = isSurvivalMode() ? SURVIVAL_LOYAL_RESPEC_CREDITS : LOYAL_RESPEC_CREDITS;
        if (fs >= THRESHOLD_LOYAL) {
            return "Loyal Confidant: 50% off Skill Respec (" + Misc.getDGSCredits(loyalCost) + "), +50% Mentoring & Bonus XP, +2d Shore Leave";
        } else if (fs >= THRESHOLD_RETRAIN) {
            return "Trusted Comrade: Skill Respec unlocked (" + Misc.getDGSCredits(baseCost) + "), +25% Mentoring & Bonus XP";
        } else if (fs >= 25) {
            return "Favorable Colleague: +10% Mentoring & Bonus XP (50% unlocks Skill Respec)";
        } else {
            return "Professional Acquaintance: Build to 50% to unlock Skill Respec";
        }
    }

    public static String getPersonalityId(PersonAPI person) {
        if (person == null || person.getPersonalityAPI() == null) return "steady";
        return person.getPersonalityAPI().getId().toLowerCase().trim();
    }

    private static boolean isNativeFaction(PersonAPI officer, String rawFactionId) {
        if (officer == null || officer.getFaction() == null || rawFactionId == null) return false;
        String officerFaction = officer.getFaction().getId().toLowerCase().trim();
        String marketFaction = rawFactionId.toLowerCase().trim();
        if ("player_npc".equals(marketFaction)) marketFaction = "player";
        if ("player_npc".equals(officerFaction)) officerFaction = "player";
        return officerFaction.equals(marketFaction);
    }

    /** Base personality affinity delta before native heritage and On Leave bonuses. */
    public static int getBaseMealCamaraderieDelta(PersonAPI officer, String rawFactionId) {
        if (officer == null) return 10;
        String p = getPersonalityId(officer);
        String f = data.campaign.buffs.OS_ShoreLeaveBuff.normalizeFactionKey(rawFactionId);

        if ("lobster_feast".equals(f)) {
            return ("cautious".equals(p) || "timid".equals(p)) ? 20 : 25;
        }
        if ("luxury_feast".equals(f)) {
            return ("cautious".equals(p) || "timid".equals(p) || "steady".equals(p)) ? 20 : 15;
        }
        if ("famine_stew".equals(f)) {
            return ("timid".equals(p) || "steady".equals(p)) ? 15 : 10;
        }

        switch (p) {
            case "reckless":
                if ("pirates".equals(f) || "independent".equals(f) || "sindrian_diktat".equals(f)) return 15;
                if ("tritachyon".equals(f) || "luddic_path".equals(f) || "persean".equals(f)) return -5;
                return 10;

            case "timid":
                if ("luddic_church".equals(f) || "independent".equals(f)) return 15;
                if ("pirates".equals(f) || "luddic_path".equals(f) || "sindrian_diktat".equals(f)) return -5;
                return 10;

            case "aggressive":
                if ("hegemony".equals(f) || "sindrian_diktat".equals(f) || "pirates".equals(f)) return 15;
                if ("luddic_path".equals(f) || "tritachyon".equals(f) || "luddic_church".equals(f)) return -5;
                return 10;

            case "cautious":
                if ("tritachyon".equals(f) || "persean".equals(f) || "hegemony".equals(f)) return 15;
                if ("pirates".equals(f) || "independent".equals(f) || "luddic_path".equals(f)) return -5;
                return 10;

            case "steady":
            default:
                if ("luddic_path".equals(f) || "tritachyon".equals(f)) return -5;
                if ("independent".equals(f) || "hegemony".equals(f)) return 15;
                return 10;
        }
    }

    public static int getMealCamaraderieDelta(PersonAPI officer, String rawFactionId) {
        if (officer == null) return 10;
        String f = data.campaign.buffs.OS_ShoreLeaveBuff.normalizeFactionKey(rawFactionId);
        int onLeaveBonus = isOfficerOnLeave(officer) ? 5 : 0;

        if ("lobster_feast".equals(f) || "luxury_feast".equals(f) || "famine_stew".equals(f)) {
            return getBaseMealCamaraderieDelta(officer, rawFactionId) + onLeaveBonus;
        }

        boolean isNative = isNativeFaction(officer, rawFactionId);
        int baseAffinity = getBaseMealCamaraderieDelta(officer, rawFactionId);

        if (baseAffinity < 0) {
            return isNative ? 0 : baseAffinity;
        }

        int nativeBonus = isNative ? 5 : 0;
        return baseAffinity + nativeBonus + onLeaveBonus;
    }

    public static String getOfficerFoodPreferenceHint(PersonAPI officer, String rawFactionId) {
        if (officer == null) return "";
        String p = getPersonalityId(officer);
        String f = data.campaign.buffs.OS_ShoreLeaveBuff.normalizeFactionKey(rawFactionId);
        int baseDelta = getBaseMealCamaraderieDelta(officer, rawFactionId);
        int delta = getMealCamaraderieDelta(officer, rawFactionId);
        boolean isNative = isNativeFaction(officer, rawFactionId);
        boolean onLeave = isOfficerOnLeave(officer);

        String leaveNote = (onLeave && delta >= 0 && !(baseDelta < 0 && !isNative)) ? " (+5% On Leave bonus)" : "";
        if ("lobster_feast".equals(f)) {
            return "[Banquet | +" + delta + "% Camaraderie] Fresh Volturnian catch prized across the wardroom." + leaveNote;
        }
        if ("luxury_feast".equals(f)) {
            return "[Banquet | +" + delta + "% Camaraderie] Pre-Collapse vintage that builds deep wardroom trust." + leaveNote;
        }
        if ("famine_stew".equals(f)) {
            return "[Relief | +" + delta + "% Camaraderie] Feeding starving dockers earns strong officer respect." + leaveNote;
        }

        String tag;
        if (baseDelta >= 15) {
            tag = "[Liked | +" + delta + "% Camaraderie]";
        } else if (baseDelta < 0) {
            tag = isNative ? "[Neutral | " + (delta >= 0 ? "+" : "") + delta + "% Camaraderie]" : "[Disliked | " + delta + "% Camaraderie]";
        } else {
            tag = "[Neutral | +" + delta + "% Camaraderie]";
        }

        String reason;
        switch (p) {
            case "reckless":
                reason = baseDelta >= 15 ? "Enjoys heavy heat, charred meat, and strong spirits."
                       : baseDelta < 0 ? "Dislikes sterile synth-gel, bland broth, and fussy finger food."
                       : "Takes any hot plate before the next burn.";
                break;
            case "timid":
                reason = baseDelta >= 15 ? "Prefers warm hearth food and a quiet booth away from alarms."
                       : baseDelta < 0 ? "Wary of dive grease, blistering spices, and harsh rations."
                       : "Appreciates a quiet, uninterrupted meal.";
                break;
            case "aggressive":
                reason = baseDelta >= 15 ? "Wants dense protein and sharp spice to fuel the next sortie."
                       : baseDelta < 0 ? "Has no patience for watery broth, synth-gel, or sweet pastry."
                       : "Treats standard fare as functional fuel.";
                break;
            case "cautious":
                reason = baseDelta >= 15 ? "Prefers sealed rations, clean prep, and predictable nutrition."
                       : baseDelta < 0 ? "Distrusts uninspected grease and unfiltered water."
                       : "Accepts reliable standard fare.";
                break;
            case "steady":
            default:
                reason = baseDelta >= 15 ? "Values honest naval staples and familiar regional cooking."
                       : baseDelta < 0 ? "Skeptical of synthetic cubes and punitive starvation broth."
                       : "Appreciates breaking bread together over a hot plate.";
                break;
        }

        String nativeNote = isNative ? (baseDelta < 0 ? " (Native heritage offsets dislike)" : " (+5% Native heritage bonus)") : "";
        String onLeaveTag = (onLeave && baseDelta >= 0) ? " (+5% On Leave bonus)" : "";
        return tag + " " + reason + nativeNote + onLeaveTag;
    }

    public static String getMealReactionText(PersonAPI officer, String factionId) {
        if (officer == null) return "";
        String p = getPersonalityId(officer);
        String f = data.campaign.buffs.OS_ShoreLeaveBuff.normalizeFactionKey(factionId);
        String name = officer.getNameString();

        switch (p) {
            case "reckless":
                if ("lobster_feast".equals(f)) {
                    return name + " cracks a claw with practiced ease. \"Fresh ocean catch in the middle of a broken sector. Meals like this remind you why you fight to survive another burn.\"";
                } else if ("luxury_feast".equals(f)) {
                    return name + " eyes the amber vintage against the booth light. \"Pre-Collapse stock, untouched by recycled water. We might catch a torpedo volley tomorrow, Captain, so let's drink the good stuff tonight.\"";
                } else if ("famine_stew".equals(f)) {
                    return name + " scoops up the thick broth with a crust of bread. \"Hot, heavy, and real. Good on you for feeding the dockers.\"";
                } else if ("tritachyon".equals(f)) {
                    return name + " pokes the shimmering amino-cube with grim disgust. \"Tastes like the emergency paste we chewed when my frigate lost life support.\"";
                } else if ("luddic_path".equals(f)) {
                    return name + " prods the watery turnip mash. \"I've drifted on battery power eating worse, Captain, but there's no honor in starving your officers before a fight.\"";
                } else if ("persean".equals(f)) {
                    return name + " eyes the miniature skewers. \"Looks pretty on a League salon table, but it won't keep your blood warm when the drive vents.\"";
                } else if ("pirates".equals(f)) {
                    return name + " grins through the smoke, pulling meat off charred ribs. \"Smells like sulfur and strips reactor carbon. Real void-rat fuel.\"";
                } else if ("sindrian_diktat".equals(f)) {
                    return name + " downs the fiery liquor without blinking. \"Peppers hot enough to sear your lungs. Wakes up a watchstander faster than a battle klaxon.\"";
                } else if ("independent".equals(f)) {
                    return name + " drains half the scalding coffee. \"Heavy beef, dense starch, and coffee strong enough to wake a dead helmsman.\"";
                }
                return name + " clears their plate and leans back. \"Hot food and turning engines, Captain. I'm ready for whatever's out there.\"";

            case "timid":
                if ("lobster_feast".equals(f)) {
                    return name + " exhales quietly over the butter-poached lobster. \"After hours of proximity pings on escort duty, sitting down to a meal like this actually settles my hands.\"";
                } else if ("luxury_feast".equals(f)) {
                    return name + " sips the pre-Collapse vintage with quiet appreciation. \"A peaceful table away from combat stations—best medicine a skipper can ask for.\"";
                } else if ("famine_stew".equals(f)) {
                    return name + " breaks bread over the communal bowl. \"Good to keep vulnerable people fed when we can, Captain.\"";
                } else if ("pirates".equals(f)) {
                    return name + " eyes the smoking platter and armed corsairs nervously. \"Unsealed grease in a volatile dive... I'll stick to water, Captain.\"";
                } else if ("luddic_path".equals(f)) {
                    return name + " pushes the cloudy tin cup aside. \"Living on thin root water is a recipe for pilot fatigue when the missiles start flying.\"";
                } else if ("sindrian_diktat".equals(f)) {
                    return name + " wipes their brow after a cautious bite. \"Too much heat, Captain, and that liquor will slow my reflexes on the point-defense grid.\"";
                } else if ("luddic_church".equals(f)) {
                    return name + " leans back with visible relief, savoring the warm sourdough and cider. \"Fresh bread, real butter, and quiet. Thank you, Captain.\"";
                } else if ("independent".equals(f)) {
                    return name + " warms their hands around the coffee mug. \"Simple, hearty, and no incoming ordnance warnings.\"";
                }
                return name + " eats steadily, keeping an eye on the exits. \"Good, wholesome food, Captain. Nice to catch a breath before the next sortie.\"";

            case "aggressive":
                if ("lobster_feast".equals(f)) {
                    return name + " dismantles the lobster tail efficiently. \"Feed the wardroom like victors, Captain. Now let's put that morale on the enemy's throat.\"";
                } else if ("luxury_feast".equals(f)) {
                    return name + " cuts into the cured game. \"Good provisions keep the gun crews sharp. Let's turn this into forward momentum.\"";
                } else if ("famine_stew".equals(f)) {
                    return name + " finishes the dense stew without hesitation. \"Fills the tank and keeps the dockers on our side.\"";
                } else if ("luddic_path".equals(f)) {
                    return name + " pushes the tin tray away. \"Watery turnip broth. My division needs real protein, not ascetic starvation.\"";
                } else if ("tritachyon".equals(f)) {
                    return name + " slices the synth-fillet with cold disdain. \"Hits the numbers on a corporate datapad, does nothing for the blood.\"";
                } else if ("luddic_church".equals(f)) {
                    return name + " eyes the sweet pastries impatiently. \"Wholesome enough, Captain, but comfort food breeds hesitation.\"";
                } else if ("hegemony".equals(f)) {
                    return name + " cuts through the dense iron brisket with approval. \"Heavy protein and chicory coffee. Proper combat fuel.\"";
                } else if ("sindrian_diktat".equals(f)) {
                    return name + " strips a spiced skewer clean. \"Clears the sinuses and sharpens the edge. That's vanguard fuel.\"";
                } else if ("pirates".equals(f)) {
                    return name + " makes quick work of the charred ribs. \"Direct heat, dense meat, no ceremonial nonsense.\"";
                }
                return name + " finishes with disciplined speed and checks their chrono. \"Solid fuel, Captain. Ready to undock.\"";

            case "cautious":
                if ("lobster_feast".equals(f)) {
                    return name + " inspects the catch before dining, nodding with satisfaction. \"Clean cold-chain logistics from Volturn. Lean protein, zero spoilage risk.\"";
                } else if ("luxury_feast".equals(f)) {
                    return name + " checks the hermetic seals before pouring. \"Intact Domain preservation across cycles. Reliable provisions keep bridge watches alert.\"";
                } else if ("famine_stew".equals(f)) {
                    return name + " takes a measured portion. \"Long boiling ensures sterilization, and port goodwill protects our supply lines.\"";
                } else if ("pirates".equals(f)) {
                    return name + " slides the unsealed platter away. \"Uninspected meat in a poorly ventilated asteroid dive is an unforced medical casualty waiting to happen.\"";
                } else if ("independent".equals(f)) {
                    return name + " blots surface grease with a napkin. \"Traditional comfort, Captain, though heavy sodium slows bridge reflexes in an emergency scramble.\"";
                } else if ("luddic_path".equals(f)) {
                    return name + " declines the murky broth. \"Unfiltered cistern water before a sortie violates basic fleet hygiene.\"";
                } else if ("tritachyon".equals(f)) {
                    return name + " approves of the sealed composite tray. \"Hermetically sealed, standardized nutrition, zero contaminants. Sound logistics.\"";
                } else if ("persean".equals(f)) {
                    return name + " savors the lean skewers and citrus water. \"Clean preparation and verified water purity. Keeps the command team sharp.\"";
                } else if ("hegemony".equals(f)) {
                    return name + " nods over the stamped ration tin. \"Tamper-evident seals and predictable shelf life. Exactly what a watchstander needs.\"";
                }
                return name + " paces each bite methodically. \"Clean, balanced fuel, Captain.\"";

            case "steady":
            default:
                if ("lobster_feast".equals(f)) {
                    return name + " raises a glass in quiet respect. \"An extraordinary spread, Captain. A wardroom that breaks bread together holds the line together.\"";
                } else if ("luxury_feast".equals(f)) {
                    return name + " pauses over the vintage with quiet reverence. \"A rare reminder of what humanity built before the Collapse.\"";
                } else if ("famine_stew".equals(f)) {
                    return name + " sits quietly among the dockworkers. \"A captain who remembers the deckhands is a captain worth following.\"";
                } else if ("luddic_path".equals(f)) {
                    return name + " stirs the cloudy broth patiently. \"Asceticism has its place, Captain, but thin water won't keep hands steady on the controls.\"";
                } else if ("tritachyon".equals(f)) {
                    return name + " chews the synth-cube impassively. \"Keeps the body running, Captain, though it's missing the soul of a real mess hall.\"";
                } else if ("independent".equals(f)) {
                    return name + " leans back with a quiet nod. \"Honest spacer fare, Captain. Stew, hot bread, and black coffee—what opened the hyper-lanes.\"";
                } else if ("hegemony".equals(f)) {
                    return name + " nods calmly over the ration tin. \"Dependable naval commissary fare. The crew knows what to expect.\"";
                } else if (isNativeFaction(officer, factionId)) {
                    return name + " pauses with a faint smile as the aroma rises. \"Taste of home, Captain. Means a lot after cycles in the dark.\"";
                }
                return name + " clears their plate with quiet gravity. \"Good hot food, Captain. Ready when you are.\"";
        }
    }

    public static int getRetrainingCamaraderieDelta(PersonAPI officer) {
        if (officer == null) return -15;
        int base;
        switch (getPersonalityId(officer)) {
            case "cautious": base = -10; break;
            case "timid": base = -10; break;
            case "steady": base = -15; break;
            case "aggressive": base = -20; break;
            case "reckless": base = -20; break;
            default: base = -15; break;
        }
        // Inactive / On-Leave officers have more time to decompress during retraining (-5% less strain)
        return isOfficerOnLeave(officer) ? Math.min(-5, base + 5) : base;
    }

    public static String getRetrainingReactionText(PersonAPI officer, String skillName) {
        if (officer == null) return "";
        String name = officer.getNameString();
        switch (getPersonalityId(officer)) {
            case "cautious":
                return name + " studies the playback over cooling coffee. \"The telemetry doesn't lie, Captain. Retiring " + skillName + " changes our envelope, but if it improves survival margins, I'll drill the new protocol.\"";
            case "timid":
                return name + " traces the screening perimeter on their slate. \"If dropping " + skillName + " keeps our ships intact, Captain, I'll spend the transit drilling the new arcs.\"";
            case "steady":
                return name + " wipes the tactical slate clean between your plates. \"Overwriting muscle memory from " + skillName + " takes bridge drills, but unity of command comes first.\"";
            case "aggressive":
                return name + " frowns at the telemetry plot before nodding. \"Dropping " + skillName + " goes against instinct, Captain, but I see where you're aiming the spearhead. I'll adapt.\"";
            case "reckless":
                return name + " drains the dregs of their coffee. \"" + skillName + " pulled me out of tight spots, Captain. Letting go stings, but I trust your eye. Tell the gunners to recalibrate.\"";
            default:
                return name + " closes their datapad. \"" + skillName + " is off my roster, Captain. Ready to retrain.\"";
        }
    }

    /**
     * Legacy cleanup method: removes any permanent fleet-wide campaign doctrine modifiers
     * applied by older versions of The Orbiting Spoon so existing saves stay clean.
     */
    public static void unapplyLoyalBonus(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) return;

        String[] personalities = new String[]{"timid", "cautious", "aggressive", "reckless", "steady"};
        for (String p : personalities) {
            stripOfficerKey(fleet, BUFF_ID_OFFICER + "_" + p);
        }

        List<OfficerDataAPI> officers = fleet.getFleetData().getOfficersCopy();
        if (officers != null) {
            for (OfficerDataAPI data : officers) {
                PersonAPI person = data != null ? data.getPerson() : null;
                if (person == null) continue;
                stripOfficerKey(fleet, BUFF_ID_OFFICER + "_" + person.getId());
            }
        }
    }

    private static void stripOfficerKey(CampaignFleetAPI fleet, String buffKey) {
        fleet.getStats().getSensorRangeMod().unmodify(buffKey);
        fleet.getStats().getSensorProfileMod().unmodify(buffKey);
        fleet.getStats().getDynamic().getMod(Stats.SUSTAINED_BURN_BONUS).unmodify(buffKey);
        fleet.getStats().getDynamic().getStat(Stats.BATTLE_SALVAGE_MULT_FLEET).unmodify(buffKey);
        fleet.getStats().getFuelUseHyperMult().unmodify(buffKey);
        fleet.getStats().getDynamic().getStat(Stats.EMERGENCY_BURN_CR_MULT).unmodify(buffKey);
        fleet.getStats().getDynamic().getStat(Stats.DIRECT_JUMP_CR_MULT).unmodify(buffKey);

        for (FleetMemberAPI m : fleet.getFleetData().getMembersListCopy()) {
            m.getStats().getRepairRatePercentPerDay().unmodify(buffKey);
            m.getStats().getSuppliesPerMonth().unmodify(buffKey);
            m.getStats().getBaseCRRecoveryRatePercentPerDay().unmodify(buffKey);
            m.getStats().getDynamic().getStat(Stats.CORONA_EFFECT_MULT).unmodify(buffKey);
        }
    }
}
