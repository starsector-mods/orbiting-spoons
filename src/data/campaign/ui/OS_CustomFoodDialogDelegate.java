package data.campaign.ui;

import java.util.LinkedHashMap;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomDialogDelegate;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomDialogDelegate;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.campaign.OS_OfficerFriendship;
import data.campaign.buffs.OS_ShoreLeaveBuff;
import data.campaign.rulecmd.OS_OfficerMentoring;
import data.campaign.rulecmd.OS_PickRandomOfficer;

/**
 * Native graphical custom dialog overlay for browsing and ordering pre-sortie meals
 * at "The Orbiting Spoon". Supports distinct regional faction buffs, scaled cargo
 * banquets, famine relief stew (with per-market cooldown), and seated officer palate synergy.
 */
public class OS_CustomFoodDialogDelegate extends BaseCustomDialogDelegate {

    public static final String KEY_FAMINE_RELIEF_CD = "$os_famine_relief_cd";
    public static final float FAMINE_RELIEF_COOLDOWN_DAYS = 30f;

    public static class MealOption {
        public String id;
        public String buffKey;
        public String title;
        public String category;
        public String costString;
        public int creditCost;
        public String commodityId;
        public int commodityCost;
        public String iconSprite;
        public String description;
        public String perkSummary;
        public String durationNote;
        public String officerOpinion;
        public boolean canAfford;
        public String unaffordableReason;
        public float durationDays;
        public boolean isEmergencyRelief;
    }

    private final InteractionDialogAPI dialog;
    private final Map<String, MemoryAPI> memoryMap;
    private final Map<String, MealOption> mealOptions = new LinkedHashMap<>();
    private final Map<String, ButtonAPI> radioButtons = new LinkedHashMap<>();
    private String selectedMealId = null;
    private boolean orderExecuted = false;

    private PersonAPI officer;
    private String rawFactionId;
    private String factionId;
    private boolean isWardroom;

    public OS_CustomFoodDialogDelegate(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        this.dialog = dialog;
        this.memoryMap = memoryMap;

        this.officer = OS_OfficerMentoring.getActiveOfficer(memoryMap);
        if (this.officer == null) {
            this.officer = OS_PickRandomOfficer.getActiveOfficerFromMemory(memoryMap);
        }
        this.rawFactionId = OS_PickRandomOfficer.getFactionId(dialog, memoryMap);
        this.factionId = OS_ShoreLeaveBuff.normalizeFactionKey(this.rawFactionId);
        this.isWardroom = (this.officer != null);

        initMealOptions();
    }

    private int calculateBanquetCommodityCost(int crewCount) {
        if (crewCount <= 0) return 1;
        return Math.max(1, Math.min(10, (int) Math.ceil(crewCount / 250f)));
    }

    private void initMealOptions() {
        mealOptions.clear();

        CampaignFleetAPI playerFleet = Global.getSector() != null ? Global.getSector().getPlayerFleet() : null;
        long playerCredits = (playerFleet != null && playerFleet.getCargo() != null) ? (long) playerFleet.getCargo().getCredits().get() : 0;
        int crewCount = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCrew() : 0;
        int lobsterInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.LOBSTER) : 0;
        int luxuryInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.LUXURY_GOODS) : 0;
        int foodInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.FOOD) : 0;

        int banquetQty = calculateBanquetCommodityCost(crewCount);

        FactionAPI faction = Global.getSector() != null ? Global.getSector().getFaction(rawFactionId) : null;
        if (faction == null && Global.getSector() != null) {
            faction = Global.getSector().getFaction(factionId);
        }
        MarketAPI market = (dialog != null && dialog.getInteractionTarget() != null) ? dialog.getInteractionTarget().getMarket() : null;

        boolean hasFoodShortage = OS_ShoreLeaveBuff.hasFoodShortage(market);
        int survivalCateringCost = OS_ShoreLeaveBuff.getSurvivalCateringCost();

        // 1. Regional Specialty (Single source of truth from OS_ShoreLeaveBuff)
        String regionalMealName = OS_ShoreLeaveBuff.getMealName(factionId);
        int finalRegionalPrice = OS_ShoreLeaveBuff.getRegionalMealPrice(factionId, market, survivalCateringCost);
        float regionalBonusDays = OS_OfficerFriendship.getShoreLeaveBonusDays(officer, rawFactionId);
        float regionalDuration = OS_ShoreLeaveBuff.getBaseDuration(factionId) + regionalBonusDays;

        MealOption regional = new MealOption();
        regional.id = "meal_regional";
        regional.buffKey = factionId;
        regional.title = (isWardroom ? "Wardroom Spread: " : "Fleet Galley Spread: ") + regionalMealName;
        regional.category = "Station Regional Specialty" + (hasFoodShortage ? " [Shortage x2]" : "");
        regional.creditCost = finalRegionalPrice;
        regional.costString = String.format("%,d credits", finalRegionalPrice);

        String crest = (faction != null) ? faction.getCrest() : null;
        if (crest == null || crest.isEmpty()) {
            if (Global.getSector() != null && Global.getSector().getFaction("independent") != null) {
                crest = Global.getSector().getFaction("independent").getCrest();
            }
            if (crest == null || crest.isEmpty()) {
                crest = "graphics/factions/crest_neutral_traders.png";
            }
        }
        regional.iconSprite = crest;
        regional.description = getRegionalDescription(factionId, isWardroom);
        if (survivalCateringCost > 0) {
            regional.description += String.format(" The price includes %,d credits for crew catering in Survival mode.", survivalCateringCost);
        }
        regional.perkSummary = OS_ShoreLeaveBuff.getMealPerkSummary(factionId);
        regional.durationDays = regionalDuration;
        regional.durationNote = (int) regionalDuration + " days" + (regionalBonusDays > 0 ? " (includes +" + (int) regionalBonusDays + "d officer synergy)" : "");

        if (officer != null) {
            regional.officerOpinion = officer.getNameString() + "'s Palate: " + OS_OfficerFriendship.getOfficerFoodPreferenceHint(officer, rawFactionId);
        } else {
            regional.officerOpinion = "Bulk galley preparation for off-duty watchstanders (No seated officer for Camaraderie/Mentoring XP).";
        }

        regional.canAfford = (playerCredits >= finalRegionalPrice);
        regional.unaffordableReason = regional.canAfford ? null :
                "Insufficient credits (Requires " + String.format("%,d", finalRegionalPrice) + " credits; fleet purser has " + String.format("%,d", playerCredits) + ")";

        mealOptions.put(regional.id, regional);

        // 2. Volturnian Lobster Feast (Scaled 1..10 by crew)
        float lobsterBonusDays = OS_OfficerFriendship.getShoreLeaveBonusDays(officer, "lobster_feast");
        float lobsterDuration = OS_ShoreLeaveBuff.getBaseDuration("lobster_feast") + lobsterBonusDays;

        MealOption lobster = new MealOption();
        lobster.id = "meal_lobster";
        lobster.buffKey = "lobster_feast";
        lobster.title = OS_ShoreLeaveBuff.getMealName("lobster_feast");
        lobster.category = "Cargo Hold Provision";
        lobster.commodityId = Commodities.LOBSTER;
        lobster.commodityCost = banquetQty;
        lobster.costString = banquetQty + "x Volturnian Lobster (Holds: " + lobsterInCargo + ")";

        CommoditySpecAPI lobSpec = Global.getSettings() != null ? Global.getSettings().getCommoditySpec(Commodities.LOBSTER) : null;
        lobster.iconSprite = (lobSpec != null) ? lobSpec.getIconName() : "graphics/commodities/lobster.png";

        lobster.description = "Live blue-shell Volturnian lobster pulled from cryo-holds and butter-poached with garlic and sea salt. Scaled to feed your fleet (" + banquetQty + " unit" + (banquetQty == 1 ? "" : "s") + ").";
        lobster.perkSummary = OS_ShoreLeaveBuff.getMealPerkSummary("lobster_feast");
        lobster.durationDays = lobsterDuration;
        lobster.durationNote = (int) lobsterDuration + " days" + (lobsterBonusDays > 0 ? " (includes +" + (int) lobsterBonusDays + "d officer synergy)" : "");

        if (officer != null) {
            lobster.officerOpinion = officer.getNameString() + "'s Palate: " + OS_OfficerFriendship.getOfficerFoodPreferenceHint(officer, "lobster_feast");
        } else {
            lobster.officerOpinion = "High-morale luxury banquet for the fleet (No seated officer for Camaraderie/Mentoring XP).";
        }

        lobster.canAfford = (lobsterInCargo >= banquetQty);
        lobster.unaffordableReason = lobster.canAfford ? null : "Requires " + banquetQty + "x Volturnian Lobster in cargo holds (Holds: " + lobsterInCargo + ")";
        mealOptions.put(lobster.id, lobster);

        // 3. Domain Luxury Banquet (Scaled 1..10 by crew)
        float luxuryBonusDays = OS_OfficerFriendship.getShoreLeaveBonusDays(officer, "luxury_feast");
        float luxuryDuration = OS_ShoreLeaveBuff.getBaseDuration("luxury_feast") + luxuryBonusDays;

        MealOption luxury = new MealOption();
        luxury.id = "meal_luxury";
        luxury.buffKey = "luxury_feast";
        luxury.title = OS_ShoreLeaveBuff.getMealName("luxury_feast");
        luxury.category = "Cargo Hold Provision";
        luxury.commodityId = Commodities.LUXURY_GOODS;
        luxury.commodityCost = banquetQty;
        luxury.costString = banquetQty + "x Luxury Goods (Holds: " + luxuryInCargo + ")";

        CommoditySpecAPI luxSpec = Global.getSettings() != null ? Global.getSettings().getCommoditySpec(Commodities.LUXURY_GOODS) : null;
        luxury.iconSprite = (luxSpec != null) ? luxSpec.getIconName() : "graphics/commodities/luxury_goods.png";

        luxury.description = "Air-locked canisters of pre-Collapse vintages, cured game, and heritage spices unsealed for the table. Scaled to fleet crew (" + banquetQty + " unit" + (banquetQty == 1 ? "" : "s") + ").";
        luxury.perkSummary = OS_ShoreLeaveBuff.getMealPerkSummary("luxury_feast");
        luxury.durationDays = luxuryDuration;
        luxury.durationNote = (int) luxuryDuration + " days" + (luxuryBonusDays > 0 ? " (includes +" + (int) luxuryBonusDays + "d officer synergy)" : "");

        if (officer != null) {
            luxury.officerOpinion = officer.getNameString() + "'s Palate: " + OS_OfficerFriendship.getOfficerFoodPreferenceHint(officer, "luxury_feast");
        } else {
            luxury.officerOpinion = "Pre-Collapse luxury provisions shared across senior decks (No seated officer for Camaraderie/Mentoring XP).";
        }

        luxury.canAfford = (luxuryInCargo >= banquetQty);
        luxury.unaffordableReason = luxury.canAfford ? null : "Requires " + banquetQty + "x Luxury Goods in cargo holds (Holds: " + luxuryInCargo + ")";
        mealOptions.put(luxury.id, luxury);

        // 4. Communal Famine Relief Stew (Shown during food shortage, 30-day per-market cooldown)
        if (hasFoodShortage) {
            boolean onMarketCooldown = market != null && market.getMemoryWithoutUpdate() != null
                    && market.getMemoryWithoutUpdate().getBoolean(KEY_FAMINE_RELIEF_CD);

            float famineBonusDays = OS_OfficerFriendship.getShoreLeaveBonusDays(officer, "famine_stew");
            float famineDuration = OS_ShoreLeaveBuff.getBaseDuration("famine_stew") + famineBonusDays;

            MealOption famine = new MealOption();
            famine.id = "meal_famine";
            famine.buffKey = "famine_stew";
            famine.title = OS_ShoreLeaveBuff.getMealName("famine_stew");
            famine.category = "Emergency Relief [Station Food Crisis]";
            famine.commodityId = Commodities.FOOD;
            famine.commodityCost = 10;
            famine.costString = "10x Food (Holds: " + foodInCargo + ")";

            CommoditySpecAPI foodSpec = Global.getSettings() != null ? Global.getSettings().getCommoditySpec(Commodities.FOOD) : null;
            famine.iconSprite = (foodSpec != null) ? foodSpec.getIconName() : "graphics/commodities/food.png";

            boolean isPlayerMarket = market != null && market.getFaction() != null && market.getFaction().isPlayerFaction();
            String factionName = (market != null && market.getFaction() != null) ? market.getFaction().getDisplayName() : "the station";
            if (isPlayerMarket) {
                famine.description = "Roll 10 pallets of staple grain from your hold into your colony's depleted pantry to feed the dockworkers (30-day cooldown per market; no reputation gain on player-owned markets).";
            } else {
                famine.description = "Roll 10 pallets of staple grain from your hold into the cantina's depleted pantry. Grants +5 Reputation with " + factionName + " (30-day cooldown per market).";
            }
            famine.perkSummary = OS_ShoreLeaveBuff.getMealPerkSummary("famine_stew");
            famine.durationDays = famineDuration;
            famine.durationNote = (int) famineDuration + " days" + (famineBonusDays > 0 ? " (includes +" + (int) famineBonusDays + "d officer synergy)" : "");
            famine.isEmergencyRelief = true;

            if (officer != null) {
                famine.officerOpinion = officer.getNameString() + "'s Palate: " + OS_OfficerFriendship.getOfficerFoodPreferenceHint(officer, "famine_stew");
            } else {
                famine.officerOpinion = "Your crew and local dockworkers share hot bowls in gratitude.";
            }

            if (onMarketCooldown) {
                famine.canAfford = false;
                famine.unaffordableReason = "This station's relief cauldrons were recently stocked (30-day per-market cooldown).";
            } else {
                famine.canAfford = (foodInCargo >= 10);
                famine.unaffordableReason = famine.canAfford ? null : "Requires 10 units of Food in cargo holds (Holds: " + foodInCargo + ")";
            }
            mealOptions.put(famine.id, famine);
        }

        boolean isDigesting = OS_ShoreLeaveBuff.isDigesting();
        selectedMealId = null;
        if (!isDigesting) {
            for (MealOption opt : mealOptions.values()) {
                if (opt.canAfford) {
                    selectedMealId = opt.id;
                    break;
                }
            }
        }
    }

    private String getRegionalDescription(String factionId, boolean isWardroom) {
        switch (OS_ShoreLeaveBuff.normalizeFactionKey(factionId)) {
            case "hegemony":
                return "Thick iron-rich soy stew, dense shipboard hardtack, aged synth-cheese, and scalded black chicory coffee engineered for twelve-hour patrol burns.";
            case "tritachyon":
                return "Laser-seared prime synth-fillet, iridescent amino-gel cubes, and chilled nootropic soda calibrated to sharpen sensor focus and bridge latency.";
            case "sindrian_diktat":
                return "Split Volturnian lobster tail in fiery pepper butter, spiced flatfish skewers, and chilled purple reef wine served under the Lion's banners.";
            case "luddic_church":
                return "Roasted fowl and barley pie, stone-ground sourdough with churned butter, and hot spiced orchard cider—real soil-grown hearth recovery.";
            case "luddic_path":
                return "Boiled wild turnip mash, tough salted mutton, and bitter herbal broth in dented tin kits—austere endurance rations for desperate burns.";
            case "pirates":
                return "Blackened mystery ribs, peppery fungal goulash, and caustic moonshine served on sheet metal over clattering dice games.";
            case "persean":
                return "Rosemary-rubbed lamb skewers, herbed flatbread, saffron waterfowl rice, and chilled Kazeron citrus liqueur for long trade runs.";
            default:
                return "Thick root-vegetable beef stew, golden waffles drenched in butter, and scalded black coffee in chipped ceramic mugs.";
        }
    }

    private String getMealArrivalNarration(String factionId) {
        switch (OS_ShoreLeaveBuff.normalizeFactionKey(factionId)) {
            case "hegemony":
                return "The stamped Domain fabricator shudders with a hydraulic clunk, dispensing heavy trays of iron-rich soy stew, hardtack, and scalding chicory coffee.";
            case "tritachyon":
                return "The retrofitted matte-carbon chassis hums and unseals its magnetic hatch, presenting laser-seared synth-fillet, amino-gel cubes, and chilled nootropic soda.";
            case "sindrian_diktat":
                return "Brass steam pistons hiss open as a polished platter emerges carrying split Volturnian lobster tail in fiery pepper butter and purple reef wine.";
            case "luddic_church":
                return "The Church-consecrated thermal unit unlatches its heavy insulated door, filling the alcove with the scent of roasted barley pie, warm sourdough, and spiced cider.";
            case "luddic_path":
                return "The dented, chip-hammered fabricator groans as its chute dispenses grey penance broth, boiled turnip mash, and tough salted mutton into tin mess kits.";
            case "pirates":
                return "Someone kicks the junk-rigged fabricator. It spits grease smoke and clangs open to dump sizzling blackened ribs, peppery fungal goulash, and caustic moonshine.";
            case "persean":
                return "The restored brass-trimmed fabricator chimes softly, serving rosemary lamb skewers, herbed flatbread, saffron rice, and chilled citrus liqueur.";
            default:
                return "The battered blue Domain fabricator hums reassuringly as its hatch slides forward with thick beef stew, buttered waffles, and scalded black coffee.";
        }
    }

    @Override
    public void createCustomDialog(CustomPanelAPI panel, CustomDialogDelegate.CustomDialogCallback callback) {
        radioButtons.clear();

        float width = panel.getPosition().getWidth();
        float height = panel.getPosition().getHeight();
        if (width <= 0) width = 840f;
        if (height <= 0) height = 600f;

        float contentWidth = width - 40f;

        TooltipMakerAPI main = panel.createUIElement(width, height, true);
        main.getPosition().inTL(0f, 0f);

        main.addSectionHeading("THE ORBITING SPOON: PORTSIDE GALLEY & PRE-SORTIE PREP", Alignment.MID, 0f);
        main.addSpacer(8f);

        CampaignFleetAPI playerFleet = Global.getSector() != null ? Global.getSector().getPlayerFleet() : null;
        long playerCredits = (playerFleet != null && playerFleet.getCargo() != null) ? (long) playerFleet.getCargo().getCredits().get() : 0;
        int lobsterInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.LOBSTER) : 0;
        int luxuryInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.LUXURY_GOODS) : 0;
        int foodInCargo = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCommodityQuantity(Commodities.FOOD) : 0;

        String diningPartyText;
        String highlightToken;
        if (officer != null) {
            int fs = OS_OfficerFriendship.getFriendship(officer);
            String tier = OS_OfficerFriendship.getTierName(fs);
            diningPartyText = "Seated Companion: " + officer.getNameString() + " (" + OS_OfficerMentoring.formatOfficerLevel(officer) + ", Camaraderie: " + fs + "% [" + tier + "])";
            highlightToken = officer.getNameString();
        } else {
            int crew = (playerFleet != null && playerFleet.getCargo() != null) ? (int) playerFleet.getCargo().getCrew() : 0;
            if (crew > 0) {
                diningPartyText = "Dining Party: General Mess Hall with Fleet Crew (" + crew + " Spacers)";
                highlightToken = "Fleet Crew";
            } else {
                diningPartyText = "Dining Party: Automated Galley Service (Flagship Command Staff)";
                highlightToken = "Automated Galley Service";
            }
        }
        main.addPara(diningPartyText, 2f, Misc.getHighlightColor(), highlightToken);

        String purserText = "Fleet Purser: " + String.format("%,d", playerCredits) + " credits | Holds: " +
                lobsterInCargo + "x Lobster, " + luxuryInCargo + "x Luxury Goods, " + foodInCargo + "x Food";
        main.addPara(purserText, 2f, Misc.getGrayColor());
        main.addSpacer(6f);

        boolean isDigesting = OS_ShoreLeaveBuff.isDigesting();
        if (isDigesting) {
            float digRemain = OS_ShoreLeaveBuff.getDigestionDaysRemaining();
            String activeMeal = OS_ShoreLeaveBuff.getMealName(OS_ShoreLeaveBuff.getActiveFaction());
            main.addPara(
                "Crew Satiation: Still working through " + activeMeal + " (" + String.format("%.1f", digRemain) + " days until next order).",
                Misc.getNegativeHighlightColor(),
                4f
            );
        } else if (OS_ShoreLeaveBuff.isBuffActive()) {
            String buffDays = String.format("%.1f", OS_ShoreLeaveBuff.getDaysRemaining());
            String activeMeal = OS_ShoreLeaveBuff.getMealName(OS_ShoreLeaveBuff.getActiveFaction());
            main.addPara(
                "Active Shore Leave: " + activeMeal + " (" + buffDays + "d left). Placing a new order replaces the active regional prep buff.",
                Misc.getPositiveHighlightColor(),
                4f
            );
        } else {
            main.addPara(
                "Galley Ready: Choose a regional pre-sortie meal or cargo provision below.",
                Misc.getPositiveHighlightColor(),
                4f
            );
        }
        main.addSpacer(10f);

        for (MealOption opt : mealOptions.values()) {
            main.addSectionHeading(opt.category.toUpperCase() + ": " + opt.title, Alignment.LMID, 6f);
            main.addSpacer(4f);

            TooltipMakerAPI card = main.beginImageWithText(opt.iconSprite, 48f, contentWidth, false);

            card.addPara("Cost / Provisions: %s | Duration: %s", 0f, Misc.getTextColor(), Misc.getHighlightColor(), opt.costString, opt.durationNote);
            card.addPara(opt.description, 3f);
            card.addPara("Fleet Prep Effect: %s", 3f, Misc.getTextColor(), Misc.getPositiveHighlightColor(), opt.perkSummary);

            if (opt.officerOpinion != null && !opt.officerOpinion.isEmpty()) {
                card.addPara("%s", 3f, Misc.getTextColor(), Misc.getHighlightColor(), opt.officerOpinion);
            }

            if (!opt.canAfford) {
                card.addPara("Status: %s", 3f, Misc.getNegativeHighlightColor(), Misc.getNegativeHighlightColor(), opt.unaffordableReason);
            }

            main.addImageWithText(4f);
            main.addSpacer(4f);

            String radioLabel = "Select: " + opt.title + " (" + opt.costString + ")";
            ButtonAPI radioBtn = main.addAreaCheckbox(
                radioLabel,
                opt.id,
                Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(),
                Misc.getBrightPlayerColor(),
                contentWidth,
                28f,
                2f,
                true
            );

            radioBtn.setChecked(!isDigesting && opt.canAfford && opt.id.equals(selectedMealId));

            if (isDigesting) {
                radioBtn.setEnabled(false);
                radioBtn.setShowTooltipWhileInactive(true);
                main.addTooltipTo(new com.fs.starfarer.api.ui.BaseTooltipCreator() {
                    @Override
                    public float getTooltipWidth(Object tooltipParam) { return 300f; }
                    @Override
                    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                        tooltip.addPara("The fleet is still digesting their previous meal.", 0f, Misc.getNegativeHighlightColor(), Misc.getNegativeHighlightColor());
                    }
                }, radioBtn, TooltipMakerAPI.TooltipLocation.RIGHT);
            } else if (!opt.canAfford) {
                radioBtn.setEnabled(false);
                radioBtn.setShowTooltipWhileInactive(true);
                main.addTooltipTo(new com.fs.starfarer.api.ui.BaseTooltipCreator() {
                    @Override
                    public float getTooltipWidth(Object tooltipParam) { return 350f; }
                    @Override
                    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                        tooltip.addPara(opt.unaffordableReason, 0f, Misc.getNegativeHighlightColor(), Misc.getNegativeHighlightColor());
                    }
                }, radioBtn, TooltipMakerAPI.TooltipLocation.RIGHT);
            } else {
                radioBtn.setEnabled(true);
            }

            radioButtons.put(opt.id, radioBtn);
            main.addSpacer(10f);
        }

        panel.addUIElement(main).inTL(0f, 0f);
    }

    @Override
    public boolean hasCancelButton() { return true; }

    @Override
    public String getConfirmText() { return "Place Order"; }

    @Override
    public String getCancelText() { return "Close Menu"; }

    @Override
    public void customDialogConfirm() {
        if (orderExecuted) return;

        try {
            if (OS_ShoreLeaveBuff.isDigesting()) {
                float digRemain = OS_ShoreLeaveBuff.getDigestionDaysRemaining();
                String activeMeal = OS_ShoreLeaveBuff.getMealName(OS_ShoreLeaveBuff.getActiveFaction());
                dialog.getTextPanel().addParagraph(
                    "Your crew is still digesting leftover " + activeMeal + " (" + String.format("%.1f", digRemain) + " days remaining).",
                    Misc.getNegativeHighlightColor()
                );
                refreshDialogOptions();
                return;
            }

            MealOption chosen = mealOptions.get(selectedMealId);
            if (chosen == null || !chosen.canAfford) {
                dialog.getTextPanel().addParagraph(
                    chosen != null && chosen.unaffordableReason != null ? chosen.unaffordableReason : "Unable to place this order.",
                    Misc.getNegativeHighlightColor()
                );
                refreshDialogOptions();
                return;
            }

            executeMealOrder(chosen);
            orderExecuted = true;
        } finally {
            cleanup();
        }
    }

    @Override
    public void customDialogCancel() {
        try {
            refreshDialogOptions();
        } finally {
            cleanup();
        }
    }

    @Override
    public CustomUIPanelPlugin getCustomPanelPlugin() {
        return new BaseCustomUIPanelPlugin() {
            @Override
            public void buttonPressed(Object buttonId) {
                if (buttonId instanceof String) {
                    String id = (String) buttonId;
                    MealOption opt = mealOptions.get(id);
                    if (opt != null && opt.canAfford && !OS_ShoreLeaveBuff.isDigesting()) {
                        selectedMealId = id;
                        for (Map.Entry<String, ButtonAPI> entry : radioButtons.entrySet()) {
                            entry.getValue().setChecked(entry.getKey().equals(id));
                        }
                    }
                }
            }
        };
    }

    private void executeMealOrder(MealOption opt) {
        CampaignFleetAPI playerFleet = Global.getSector() != null ? Global.getSector().getPlayerFleet() : null;
        if (playerFleet == null || playerFleet.getCargo() == null) return;

        if (opt.commodityId != null && opt.commodityCost > 0) {
            float available = playerFleet.getCargo().getCommodityQuantity(opt.commodityId);
            if (available < opt.commodityCost) {
                dialog.getTextPanel().addParagraph("You do not have enough " + opt.commodityId + " in your cargo hold.", Misc.getNegativeHighlightColor());
                return;
            }
            playerFleet.getCargo().removeCommodity(opt.commodityId, opt.commodityCost);
            AddRemoveCommodity.addCommodityLossText(opt.commodityId, opt.commodityCost, dialog.getTextPanel());
        } else if (opt.creditCost > 0) {
            float currentCreds = playerFleet.getCargo().getCredits().get();
            if (currentCreds < opt.creditCost) {
                dialog.getTextPanel().addParagraph("Insufficient credits (Requires " + String.format("%,d", opt.creditCost) + " credits).", Misc.getNegativeHighlightColor());
                return;
            }
            playerFleet.getCargo().getCredits().subtract(opt.creditCost);
            AddRemoveCommodity.addCreditsLossText(opt.creditCost, dialog.getTextPanel());
        }

        if (opt.isEmergencyRelief) {
            MarketAPI market = dialog.getInteractionTarget() != null ? dialog.getInteractionTarget().getMarket() : null;
            if (market != null) {
                if (market.getMemoryWithoutUpdate() != null) {
                    market.getMemoryWithoutUpdate().set(KEY_FAMINE_RELIEF_CD, true, FAMINE_RELIEF_COOLDOWN_DAYS);
                }
                if (market.getFaction() != null && !market.getFaction().isPlayerFaction()) {
                    CoreReputationPlugin.CustomRepImpact impact = new CoreReputationPlugin.CustomRepImpact();
                    impact.delta = 0.05f;
                    Global.getSector().adjustPlayerReputation(
                        new CoreReputationPlugin.RepActionEnvelope(CoreReputationPlugin.RepActions.CUSTOM, impact, null, dialog.getTextPanel(), true),
                        market.getFactionId()
                    );
                }
            }
        }

        String arrivalText;
        if ("lobster_feast".equals(opt.buffKey)) {
            arrivalText = "You load pressurized cryo-crates of live blue-shell lobster into the hopper of 'The Orbiting Spoon'. The ancient machine chimes with forgotten Domain culinary protocols, steaming butter-poached tails for your table.";
        } else if ("luxury_feast".equals(opt.buffKey)) {
            arrivalText = "You unseal pre-Collapse luxury canisters into the fabricator's gourmet bay. Century-aged vintages breathe in decanters beside smoked delicacies.";
        } else if ("famine_stew".equals(opt.buffKey)) {
            arrivalText = "Pallets of staple grain are emptied into the primary hopper. 'The Orbiting Spoon' hums at full output, brewing cauldrons of hot stew for the station's hungry dockworkers.";
        } else {
            arrivalText = getMealArrivalNarration(factionId);
        }
        dialog.getTextPanel().addParagraph(arrivalText, Misc.getTextColor());

        OS_ShoreLeaveBuff.applyBuff(dialog, opt.buffKey, opt.durationDays);

        // Seated officer camaraderie & friendship-scaled mentoring XP (re-verify fleet membership)
        if (officer != null && OS_OfficerMentoring.getOfficerData(officer) != null) {
            String factionKeyForOfficer = ("lobster_feast".equals(opt.buffKey) || "luxury_feast".equals(opt.buffKey) || "famine_stew".equals(opt.buffKey))
                    ? opt.buffKey
                    : rawFactionId;
            String reaction = OS_OfficerFriendship.getMealReactionText(officer, factionKeyForOfficer);
            if (reaction != null && !reaction.isEmpty()) {
                dialog.getTextPanel().addParagraph(reaction, Misc.getTextColor());
            }
            int delta = OS_OfficerFriendship.getMealCamaraderieDelta(officer, factionKeyForOfficer);
            OS_OfficerFriendship.addFriendship(officer, delta, dialog);
            OS_OfficerMentoring.awardDiningExperience(dialog, officer);
        }

        if (Global.getSoundPlayer() != null) {
            Global.getSoundPlayer().playUISound("ui_cargo_food_drop", 1f, 1f);
        }

        refreshDialogOptions();
    }

    private void refreshDialogOptions() {
        int officerCount = OS_PickRandomOfficer.getHumanOfficers().size();
        OS_PickRandomOfficer.populateMainMenu(dialog, officer, officerCount, factionId);
    }

    private void cleanup() {
        radioButtons.clear();
        mealOptions.clear();
        officer = null;
    }
}
