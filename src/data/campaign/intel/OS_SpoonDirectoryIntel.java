package data.campaign.intel;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import org.lwjgl.input.Keyboard;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import data.campaign.OS_OfficerFriendship;
import data.campaign.buffs.OS_ShoreLeaveBuff;
import data.campaign.rulecmd.OS_IsVanillaFaction;
import data.campaign.rulecmd.OS_OfficerMentoring;
import data.campaign.rulecmd.OS_PickRandomOfficer;

/**
 * Tactical and culinary directory for 'The Orbiting Spoon' diners across Core Vanilla space.
 *
 * Tab 1: Sector Registry Table - Proximity-sorted directory with regional specialty & map tracking.
 * Tab 2: Field Notes (Reviews) - Regional dish field notes by Anton 'Bones' Burndain.
 * Tab 3: Morale & Mentoring - Active prep buff, officer Camaraderie/respec status, and regional menu guide.
 */
public class OS_SpoonDirectoryIntel extends BaseIntelPlugin {

    public static final String INTEL_ID = "os_spoon_directory_intel";

    public static final String TAB_REGISTRY = "tab_registry";
    public static final String TAB_REVIEWS = "tab_reviews";
    public static final String TAB_REGULATIONS = "tab_regulations";
    public static final String TAB_MORALE = "tab_morale";

    public static enum DirectoryTab {
        REGISTRY,
        REVIEWS,
        REGULATIONS
    }

    private DirectoryTab activeTab = DirectoryTab.REGISTRY;
    private transient Boolean lastBuffActive = null;
    private transient String lastBuffFaction = null;
    private transient boolean checkedLegacyIntel = false;

    public static void addIntelIfNeeded() {
        if (Global.getSector() == null || Global.getSector().getIntelManager() == null) return;
        if (!Global.getSector().getIntelManager().hasIntelOfClass(OS_SpoonDirectoryIntel.class)) {
            Global.getSector().getIntelManager().addIntel(new OS_SpoonDirectoryIntel());
        }
    }

    public OS_SpoonDirectoryIntel() {
    }

    protected Object readResolve() {
        if (activeTab == null) activeTab = DirectoryTab.REGISTRY;
        checkedLegacyIntel = false;
        return this;
    }

    @Override
    protected void advanceImpl(float amount) {
        super.advanceImpl(amount);

        if (!checkedLegacyIntel) {
            checkedLegacyIntel = true;
            OS_ShoreLeaveIntel.cleanupLegacyIntel();
        }

        boolean active = OS_ShoreLeaveBuff.isBuffActive();
        String faction = OS_ShoreLeaveBuff.getActiveFaction();
        if (lastBuffActive != null && (lastBuffActive != active || !Objects.equals(lastBuffFaction, faction))) {
            sendUpdateIfPlayerHasIntel(new Object(), false);
        }
        lastBuffActive = active;
        lastBuffFaction = faction;
    }

    @Override
    public String getName() {
        return "The Orbiting Spoon";
    }

    @Override
    public String getSmallDescriptionTitle() {
        return "The Orbiting Spoon";
    }

    @Override
    public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
        Color titleColor = getTitleColor(mode);
        info.addPara(getName(), titleColor, 0f);
        addBulletPoints(info, mode);
    }

    @Override
    protected void addBulletPoints(TooltipMakerAPI info, ListInfoMode mode, boolean isUpdate, Color tc, float pad) {
        // Bullet 1: Nearest diner
        SectorEntityToken nearest = getMapLocation(null);
        if (nearest != null && nearest.getMarket() != null) {
            MarketAPI m = nearest.getMarket();
            SectorEntityToken player = Global.getSector().getPlayerFleet();
            float distLY = 0f;
            boolean inSys = false;
            if (player != null && player.getLocationInHyperspace() != null && m.getPrimaryEntity() != null && m.getPrimaryEntity().getLocationInHyperspace() != null) {
                inSys = player.getStarSystem() != null && player.getStarSystem() == m.getStarSystem();
                distLY = inSys ? 0f : Misc.getDistanceLY(player.getLocationInHyperspace(), m.getPrimaryEntity().getLocationInHyperspace());
            }
            String distStr = inSys ? "in-system" : String.format("%.1f LY away", distLY);
            String factionShort = m.getFaction() != null ? getShortFactionName(m.getFactionId(), m.getFaction().getDisplayName()) : "Independent";
            Color factionColor = getFactionColorSafe(m);

            LabelAPI b1 = info.addPara("Nearest diner: " + m.getName() + " (" + factionShort + ", " + distStr + ")", pad);
            b1.setHighlight(m.getName(), factionShort, distStr);
            b1.setHighlightColors(Misc.getHighlightColor(), factionColor, inSys ? Misc.getPositiveHighlightColor() : Misc.getHighlightColor());
        } else {
            LabelAPI b1 = info.addPara("Nearest diner: None detected in Core space", pad);
            b1.setHighlight("None detected");
            b1.setHighlightColors(Misc.getGrayColor());
        }

        // Bullet 2: Active pre-sortie prep buff
        if (OS_ShoreLeaveBuff.isBuffActive()) {
            float rem = OS_ShoreLeaveBuff.getDaysRemaining();
            String daysStr = String.format("%.1f", rem);
            String faction = OS_ShoreLeaveBuff.getActiveFaction();
            String perk = OS_ShoreLeaveBuff.getCompactHudPerk(faction);
            String text = "Shore Leave: Active (" + daysStr + "d - " + perk + ")";
            LabelAPI b2 = info.addPara(text, pad);
            b2.setHighlight("Active", daysStr + "d", perk);
            b2.setHighlightColors(Misc.getPositiveHighlightColor(), Misc.getHighlightColor(), Misc.getPositiveHighlightColor());
        } else {
            LabelAPI b2 = info.addPara("Shore Leave: Ready to dine (Standard shipboard rations)", pad);
            b2.setHighlight("Ready to dine");
            b2.setHighlightColors(Misc.getHighlightColor());
        }

        // Bullet 3: Officer mentoring / respec status
        List<PersonAPI> officers = OS_PickRandomOfficer.getHumanOfficers();
        if (officers.isEmpty()) {
            LabelAPI b3 = info.addPara("Wardroom: Recruit bridge officers to unlock mentoring & skill retraining", pad);
            b3.setHighlight("Recruit bridge officers");
            b3.setHighlightColors(Misc.getHighlightColor());
        } else {
            PersonAPI loyalReady = null;
            PersonAPI retrainReady = null;
            PersonAPI closestOfficer = null;
            int closestDiff = 1000;

            for (PersonAPI officer : officers) {
                int fs = OS_OfficerFriendship.getFriendship(officer);
                if (fs >= OS_OfficerFriendship.THRESHOLD_LOYAL) {
                    if (loyalReady == null) loyalReady = officer;
                } else if (fs >= OS_OfficerFriendship.THRESHOLD_RETRAIN) {
                    if (retrainReady == null) retrainReady = officer;
                } else {
                    int diff = OS_OfficerFriendship.THRESHOLD_RETRAIN - fs;
                    if (diff < closestDiff) {
                        closestDiff = diff;
                        closestOfficer = officer;
                    }
                }
            }

            PersonAPI highlighted = loyalReady != null ? loyalReady : retrainReady;
            if (highlighted != null) {
                int fs = OS_OfficerFriendship.getFriendship(highlighted);
                String tier = OS_OfficerFriendship.getTierName(fs);
                String text = "Wardroom: " + highlighted.getNameString() + " (" + tier + ") ready for skill retraining";
                LabelAPI b3 = info.addPara(text, pad);
                b3.setHighlight(highlighted.getNameString(), tier, "ready for skill retraining");
                b3.setHighlightColors(Misc.getHighlightColor(), Misc.getHighlightColor(), Misc.getPositiveHighlightColor());
            } else if (closestOfficer != null) {
                int fs = OS_OfficerFriendship.getFriendship(closestOfficer);
                String text = "Wardroom: Dine with " + closestOfficer.getNameString() + " (" + fs + "% Camaraderie) to unlock skill retraining (50%)";
                LabelAPI b3 = info.addPara(text, pad);
                b3.setHighlight(closestOfficer.getNameString(), fs + "% Camaraderie", "50%");
                b3.setHighlightColors(Misc.getHighlightColor(), Misc.getHighlightColor(), Misc.getPositiveHighlightColor());
            }
        }
    }

    @Override
    protected void bullet(TooltipMakerAPI info) {
        info.setBulletedListMode(INDENT);
        info.setTextWidthOverride(0f);
    }

    @Override
    protected void indent(TooltipMakerAPI info) {
        info.setBulletedListMode(INDENT);
        info.setTextWidthOverride(0f);
    }

    @Override
    protected void unindent(TooltipMakerAPI info) {
        info.setBulletedListMode(null);
        info.setTextWidthOverride(0f);
    }

    private static boolean isFullReviewButton(Object buttonId) {
        if (!(buttonId instanceof String[])) return false;
        String[] arr = (String[]) buttonId;
        return arr.length >= 3 && "full_review".equals(arr[0]);
    }

    @Override
    public boolean doesButtonHaveConfirmDialog(Object buttonId) {
        if (isFullReviewButton(buttonId)) return true;
        if (TAB_REGISTRY.equals(buttonId) || TAB_REVIEWS.equals(buttonId) || TAB_REGULATIONS.equals(buttonId) || TAB_MORALE.equals(buttonId)) {
            return false;
        }
        return super.doesButtonHaveConfirmDialog(buttonId);
    }

    @Override
    public float getConfirmationPromptWidth(Object buttonId) {
        if (isFullReviewButton(buttonId)) {
            return 650f;
        }
        return super.getConfirmationPromptWidth(buttonId);
    }

    @Override
    public void createConfirmationPrompt(Object buttonId, TooltipMakerAPI prompt) {
        if (isFullReviewButton(buttonId)) {
            String[] arr = (String[]) buttonId;
            String heading = arr[1];
            String fullReview = arr[2];
            String rating = arr.length > 3 ? arr[3] : null;
            String proTip = arr.length > 4 ? arr[4] : null;

            float opad = 10f;
            float spad = 5f;

            if (heading != null) {
                prompt.addSectionHeading(heading, Alignment.LMID, 0f);
            }

            LabelAPI authLabel = prompt.addPara("Field Dispatch from Anton 'Bones' Burndain (Chief Mess Attendant, Ret.):", Misc.getGrayColor(), opad);
            authLabel.setHighlight("Anton 'Bones' Burndain");
            authLabel.setHighlightColors(Misc.getHighlightColor());

            if (fullReview != null) {
                for (String p : fullReview.split("\n\n")) {
                    if (!p.trim().isEmpty()) {
                        prompt.addPara(p.trim(), spad);
                    }
                }
            }

            if (rating != null && !rating.isEmpty()) {
                LabelAPI rLabel = prompt.addPara(rating, Misc.getHighlightColor(), opad);
                rLabel.setHighlightColor(Misc.getBrightPlayerColor());
            }

            if (proTip != null && !proTip.isEmpty()) {
                LabelAPI tipLabel = prompt.addPara(proTip, Misc.getGrayColor(), spad);
                tipLabel.setHighlight("Bones's Field Rule:");
                tipLabel.setHighlightColors(Misc.getHighlightColor());
            }
            return;
        }
        super.createConfirmationPrompt(buttonId, prompt);
    }

    @Override
    public String getConfirmText(Object buttonId) {
        if (isFullReviewButton(buttonId)) {
            return "Close";
        }
        return super.getConfirmText(buttonId);
    }

    @Override
    public String getCancelText(Object buttonId) {
        if (isFullReviewButton(buttonId)) {
            return null;
        }
        return super.getCancelText(buttonId);
    }

    @Override
    public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
        if (isFullReviewButton(buttonId)) {
            return;
        }
        if (TAB_REGISTRY.equals(buttonId)) {
            activeTab = DirectoryTab.REGISTRY;
            ui.updateUIForItem(this);
        } else if (TAB_REVIEWS.equals(buttonId)) {
            activeTab = DirectoryTab.REVIEWS;
            ui.updateUIForItem(this);
        } else if (TAB_REGULATIONS.equals(buttonId) || TAB_MORALE.equals(buttonId)) {
            activeTab = DirectoryTab.REGULATIONS;
            ui.updateUIForItem(this);
        } else {
            super.buttonPressConfirmed(buttonId, ui);
        }
    }

    @Override
    public boolean hasSmallDescription() { return true; }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        info.addSpacer(24f);
        createDescriptionContent(info, width - 12f, height, false);
    }

    @Override
    public boolean hasLargeDescription() { return true; }

    @Override
    public void createLargeDescription(CustomPanelAPI panel, float width, float height) {
        float scrollbarPad = 14f;
        TooltipMakerAPI desc = panel.createUIElement(width, height, true);
        createDescriptionContent(desc, width - scrollbarPad, height, true);
        panel.addUIElement(desc).inTL(0, 0);
    }

    protected void createDescriptionContent(TooltipMakerAPI info, float width, float height, boolean isExpanded) {
        float opad = 10f;
        float spad = 3f;
        float contentWidth = Math.max(260f, width - 12f);

        info.addPara(
            "A spacer directory tracking intact Domain-era 'Orbiting Spoon' culinary fabricators installed across Core faction spaceports (Market Size 4+). Each faction's diner prepares a distinct regional meal offering a tailored 14-day pre-sortie fleet buff.",
            opad
        );

        Color base = Misc.getBasePlayerColor();
        Color bg = Misc.getDarkPlayerColor();
        Color dark = Misc.getDarkPlayerColor();
        Color bright = Misc.getBrightPlayerColor();

        float btnHeight = 26f;
        float gap = 4f;
        float btnWidth = (contentWidth - gap * 2f) / 3f;

        info.addSectionHeading("Directory Navigation", Alignment.MID, opad);

        TooltipMakerAPI t1 = info.beginSubTooltip(btnWidth);
        t1.setButtonFontVictor14();
        ButtonAPI b1 = t1.addButton((activeTab == DirectoryTab.REGISTRY ? "> " : "") + "1. Registry", TAB_REGISTRY,
            activeTab == DirectoryTab.REGISTRY ? bright : base, activeTab == DirectoryTab.REGISTRY ? dark : bg, btnWidth, btnHeight, 0f);
        b1.setShortcutNoHighlight(Keyboard.KEY_1);
        info.endSubTooltip();

        TooltipMakerAPI t2 = info.beginSubTooltip(btnWidth);
        t2.setButtonFontVictor14();
        ButtonAPI b2 = t2.addButton((activeTab == DirectoryTab.REVIEWS ? "> " : "") + "2. Reviews", TAB_REVIEWS,
            activeTab == DirectoryTab.REVIEWS ? bright : base, activeTab == DirectoryTab.REVIEWS ? dark : bg, btnWidth, btnHeight, 0f);
        b2.setShortcutNoHighlight(Keyboard.KEY_2);
        info.endSubTooltip();

        TooltipMakerAPI t3 = info.beginSubTooltip(btnWidth);
        t3.setButtonFontVictor14();
        ButtonAPI b3 = t3.addButton((activeTab == DirectoryTab.REGULATIONS ? "> " : "") + "3. Morale", TAB_REGULATIONS,
            activeTab == DirectoryTab.REGULATIONS ? bright : base, activeTab == DirectoryTab.REGULATIONS ? dark : bg, btnWidth, btnHeight, 0f);
        b3.setShortcutNoHighlight(Keyboard.KEY_3);
        info.endSubTooltip();

        t1.setHeightSoFar(btnHeight);
        t2.setHeightSoFar(btnHeight);
        t3.setHeightSoFar(btnHeight);

        info.addCustom(t1, spad);
        info.addCustomDoNotSetPosition(t2).getPosition().rightOfTop(t1, gap);
        info.addCustomDoNotSetPosition(t3).getPosition().rightOfTop(t2, gap);

        UIComponentAPI spacer = info.addSpacer(opad);
        spacer.getPosition().belowLeft(t1, opad);

        switch (activeTab) {
            case REGISTRY:
                renderRegistryTab(info, contentWidth, opad, spad);
                break;
            case REVIEWS:
                renderReviewsTab(info, contentWidth, opad, spad);
                break;
            case REGULATIONS:
                renderMoraleAndFieldGuideTab(info, contentWidth, opad, spad);
                break;
        }
    }

    protected void renderRegistryTab(TooltipMakerAPI info, float width, float opad, float spad) {
        info.addSectionHeading("Operational Fabricators", Alignment.MID, opad);
        info.addPara("Sorted by proximity. Centering this entry on the Star Map highlights the nearest Core faction diner.", Misc.getGrayColor(), spad);

        SectorEntityToken player = Global.getSector().getPlayerFleet();
        List<SpoonDinerEntry> diners = new ArrayList<>();
        int survivalCateringCost = OS_ShoreLeaveBuff.getSurvivalCateringCost();

        for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
            if (market.getSize() >= 4 && !market.isHidden() && market.getPrimaryEntity() != null) {
                String factionId = getMarketFactionId(market);
                if (!OS_IsVanillaFaction.isVanilla(factionId)) continue;

                SpoonDinerEntry entry = new SpoonDinerEntry();
                entry.market = market;
                entry.dishName = OS_ShoreLeaveBuff.getShortPerkSummary(factionId);
                entry.price = OS_ShoreLeaveBuff.getRegionalMealPrice(factionId, market, survivalCateringCost);

                if (player != null && player.getLocationInHyperspace() != null && market.getPrimaryEntity().getLocationInHyperspace() != null) {
                    boolean sameSystem = player.getStarSystem() != null && player.getStarSystem() == market.getStarSystem();
                    entry.inSystem = sameSystem;
                    entry.distLY = sameSystem ? 0f : Misc.getDistanceLY(player.getLocationInHyperspace(), market.getPrimaryEntity().getLocationInHyperspace());
                } else {
                    entry.distLY = 999f;
                    entry.inSystem = false;
                }
                diners.add(entry);
            }
        }

        Collections.sort(diners);

        float usableWidth = Math.max(260f, width);
        float colColony = usableWidth * 0.18f;
        float colSystem = usableWidth * 0.14f;
        float colFaction = usableWidth * 0.12f;
        float colPerk = usableWidth * 0.34f;
        float colPrice = usableWidth * 0.11f;
        float colDist = usableWidth * 0.11f;

        info.beginTable(Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(), 20f,
            "Colony", colColony,
            "System", colSystem,
            "Faction", colFaction,
            "Regional Prep", colPerk,
            "Price", colPrice,
            "Dist", colDist
        );

        boolean isFirst = true;
        for (SpoonDinerEntry entry : diners) {
            MarketAPI m = entry.market;
            String sysName = m.getStarSystem() != null ? m.getStarSystem().getBaseName() : "Deep Space";
            Color factionColor = getFactionColorSafe(m);
            String factionDisplay = m.getFaction() != null ? getShortFactionName(getMarketFactionId(m), m.getFaction().getDisplayName()) : "Independent";
            String priceStr = String.format("%,d cr", entry.price);
            String distStr = entry.inSystem ? "Here" : String.format("%.1f LY", entry.distLY);
            Color distColor = (entry.inSystem || isFirst) ? Misc.getPositiveHighlightColor() : Misc.getTextColor();

            if (isFirst) {
                info.addRowWithGlow(
                    Alignment.LMID, factionColor, m.getName(),
                    Alignment.LMID, Misc.getTextColor(), sysName,
                    Alignment.LMID, factionColor, factionDisplay,
                    Alignment.LMID, Misc.getHighlightColor(), entry.dishName,
                    Alignment.RMID, Misc.getHighlightColor(), priceStr,
                    Alignment.RMID, distColor, distStr
                );
                isFirst = false;
            } else {
                info.addRow(
                    Alignment.LMID, factionColor, m.getName(),
                    Alignment.LMID, Misc.getTextColor(), sysName,
                    Alignment.LMID, factionColor, factionDisplay,
                    Alignment.LMID, Misc.getTextColor(), entry.dishName,
                    Alignment.RMID, Misc.getHighlightColor(), priceStr,
                    Alignment.RMID, distColor, distStr
                );
            }
        }

        info.addTable("No operational Orbiting Spoon units found in Core space.", 0, 5f);
        info.addSpacer(8f);
    }

    protected void renderReviewsTab(TooltipMakerAPI info, float width, float opad, float spad) {
        info.addSectionHeading("Field Notes: Galley Confidential", Alignment.MID, opad);

        info.addPara(
            "\"The Persean Sector is a filthy, irradiated mess full of warlords and Core World columnists who haven't eaten outside an orbital lounge in twenty cycles. This guide isn't for them—it's for the captains, engineers, and grease-monkeys living in pressurized iron buckets. Eat warm, tip your mess attendants, and never order refrigerated seafood when the station's reactor tap is flashing amber.\"",
            Misc.getTextColor(),
            opad
        );
        LabelAPI authLabel = info.addPara("- Anton 'Bones' Burndain (Chief Mess Attendant, Hegemony Auxiliaries, Ret.)", Misc.getGrayColor(), spad);
        authLabel.setHighlight("Anton 'Bones' Burndain");
        authLabel.setHighlightColors(Misc.getHighlightColor());
        info.addSpacer(4f);

        addReviewCard(info, opad, spad,
            "Sindrian Diktat: Supreme Executor's Volturnian Feast (base 600 cr)",
            "Cruor Concourse",
            getFactionColorSafe("sindrian_diktat"),
            "Sweet blue-shell lobster poached in fiery clarified pepper butter, served with spiced flatfish skewers. Expensive, loud, and pure Askonia excess.",
            "Sweet, tender blue-shell lobster poached in volcanic clarified pepper butter, served beside spiced flatfish skewers and chilled purple reef wine. Every bite is seasoned with the hum of atmospheric fuel refineries and the paranoia of an authoritarian petrol-state.\n\nIt's absurdly expensive by spacer standards and everyone on the concourse knows who ordered it, which does your sensor discipline no favors. Still, before a major fleet engagement, nothing puts more steel in a gun crew's spine.",
            "Rating: 4.5 / 5 Spoons - \"Eat like a tyrant before the fuel tanks blow.\"",
            "Bones's Field Rule: \"Never eat shellfish when the Lion's Guard looks twitchy.\""
        );

        addReviewCard(info, opad, spad,
            "Luddic Church: Pilgrim's Hearth Harvest Feast (base 200 cr)",
            "Gilead Refectory",
            getFactionColorSafe("luddic_church"),
            "Roasted fowl and barley pie, stone-ground sourdough with churned butter, and spiced cider from honest soil. Best recovery meal in the Sector.",
            "Roasted fowl and barley pie, stone-ground sourdough with salted hand-churned butter from Gilead's river valleys, and a mug of hot spiced orchard cider. No bio-engineered stabilizers, no corporate branding.\n\nWhen your crew has spent two months breathing recycled air and scorched capacitor ozone in a steel corridor, real soil-grown food patches morale faster than a drydock crew patches armor.",
            "Rating: 5.0 / 5 Spoons - \"Church for your stomach. Amen.\"",
            "Bones's Field Rule: \"Chew slow, shut your mouth, and leave a modest tithe.\""
        );

        addReviewCard(info, opad, spad,
            "Persean League: Archon's Grand Mezze Banquet (base 350 cr)",
            "Kazeron Terraces",
            getFactionColorSafe("persean"),
            "Rosemary lamb skewers, herbed flatbread, saffron waterfowl rice, and chilled citrus liqueur. Built for long-haul trade captains and merchant diplomacy.",
            "Rosemary-rubbed lamb skewers, wood-fired flatbread blistered crisp, saffron waterfowl rice, and chilled mountain citrus liqueur that cuts through engine grease better than solvent.\n\nIt's engineered to flatter merchant princes, sure, but the pacing and light fare keep astrogators sharp across long hyperspace hauls. Sip the wine, smile politely, and double-check your docking invoice.",
            "Rating: 4.0 / 5 Spoons - \"Good diplomacy on an empty stomach.\"",
            "Bones's Field Rule: \"Sip the wine, laugh at terrible jokes, and check docking tariffs.\""
        );

        addReviewCard(info, opad, spad,
            "Independents: Loaded Spacer's Full-Burn Diner Set (base 200 cr)",
            "The 24-Hour Airlock",
            getFactionColorSafe("independent"),
            "Thick beef stew, buttered waffles, and scalded black coffee. The unpretentious backbone of the hyper-lanes.",
            "A steaming bowl of root-vegetable beef stew that clings to your ribs, golden waffles drowned in syrup, and a chipped mug of coffee acidic enough to etch hull armor.\n\nHonest, dependable, and unpretentious. If the vinyl booth doesn't have at least two patched knife slashes and a wobbly stool, walk back out—you're in a tourist trap.",
            "Rating: 4.0 / 5 Spoons - \"Old reliable. The grease holds the void together.\"",
            "Bones's Field Rule: \"If the counter stool doesn't wobble, you're on the wrong station.\""
        );

        addReviewCard(info, opad, spad,
            "Tri-Tachyon: Executive Synth-Steak Suite (base 450 cr)",
            "Port Tse Corporate Lounge",
            getFactionColorSafe("tritachyon"),
            "Laser-seared synthetic fillet paired with cognitive nootropics. Expensive, sterile, and terrifyingly effective for recon watches.",
            "A clinical triumph of bio-molecular synthesizer science: laser-seared to a mathematically exact medium-rare and paired with chilled nootropic soda designed to keep corporate auditors awake for forty-eight hours.\n\nIt tastes like quarterly earnings calls and burns through fleet upkeep budgets, but your sensor operators will spot a phase frigate's wake three systems away.",
            "Rating: 3.5 / 5 Spoons - \"Don't ask which culture vat it came from.\"",
            "Bones's Field Rule: \"If food is 'biochemically optimized', do not sign the receipt.\""
        );

        addReviewCard(info, opad, spad,
            "Hegemony: Commissary Auxiliary Rations (base 150 cr)",
            "Chicomoztoc Gantry Mess",
            getFactionColorSafe("hegemony"),
            "Composite hardtack, aged synth-cheese, and iron-soy stew. Zero joy, cheap, and keeps warships combat-ready on long patrols.",
            "Dense hardtack with the tensile strength to patch a micrometeorite breach, alongside aged synth-cheese, a steaming bowl of grey iron-soy stew, and bitter chicory coffee.\n\nZero garlic, zero pepper, zero frills. It tastes like naval primer and standing orders, and it stretches your supply stores while getting combat readiness back online fast.",
            "Rating: 2.5 / 5 Spoons - \"Eat it standing up. Tastes like martial law.\"",
            "Bones's Field Rule: \"Never complain. The cook has friends in the military police.\""
        );

        addReviewCard(info, opad, spad,
            "Pirates: Fringe Scavenger Platter (base 100 cr)",
            "Donkers Salvage Yards",
            getFactionColorSafe("pirates"),
            "Charred mystery ribs, peppery fungal goulash, and harsh moonshine. Loud, reckless, and fuels a salvage raid.",
            "Unidentified ribs charred black over open heat, drenched in blistering fungal mash and washed down with moonshine distilled from fermented hydroponic runoff.\n\nYour crew will be too loud to sneak past a blind sensor buoy, but they'll strip a tenth more usable scrap out of a drifting wreck.",
            "Rating: 2.0 / 5 Spoons - \"Hazard pay required. I loved every filthy bite.\"",
            "Bones's Field Rule: \"Keep your sidearm unclasped, and never ask what animal it was.\""
        );

        addReviewCard(info, opad, spad,
            "Luddic Path: Ascetic Penance Rations (base 50 cr)",
            "Cell Bunker Galley",
            getFactionColorSafe("luddic_path"),
            "Boiled turnip mash, tough salted mutton, and bitter herbal broth. Miserable, dirt-cheap, and hardens crews for emergency burns.",
            "Boiled wild turnip mash, tough salted mutton, and bitter herbal broth simmered over bare coils. Cell fighters hammered off the seasoning injectors because culinary pleasure is heresy.\n\nIt drags down normal readiness recovery on combat ships, but a crew that survives this bunkhouse gruel barely flinches when you slam the emergency burn or direct-jump drives.",
            "Rating: 0.5 / 5 Spoons - \"Penance, indeed. May the Prophet forgive the cook.\"",
            "Bones's Field Rule: \"Do not ask for salt. It will start a theological tribunal.\""
        );

        info.addSpacer(10f);
    }

    protected void addReviewCard(TooltipMakerAPI info, float opad, float spad, String heading, String chapter, Color factionColor, String shortReview, String fullReview, String rating, String proTip) {
        info.addSectionHeading(heading, Alignment.LMID, opad);
        if (chapter != null && !chapter.isEmpty()) {
            LabelAPI cLabel = info.addPara("Field Dispatch: " + chapter, Misc.getGrayColor(), spad);
            cLabel.setHighlight(chapter);
            cLabel.setHighlightColors(factionColor != null ? factionColor : Misc.getHighlightColor());
        }
        info.addPara(shortReview, Misc.getTextColor(), spad);

        TooltipMakerAPI btnInfo = info.beginSubTooltip(140f);
        btnInfo.setButtonFontVictor14();
        btnInfo.addButton("Read Full Review", new String[]{"full_review", heading, fullReview, rating, proTip}, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), 140f, 20f, 0f);
        info.endSubTooltip();
        info.addCustom(btnInfo, spad);

        LabelAPI rLabel = info.addPara(rating, Misc.getHighlightColor(), spad);
        rLabel.setHighlightColor(Misc.getBrightPlayerColor());
        LabelAPI tipLabel = info.addPara(proTip, Misc.getGrayColor(), spad);
        tipLabel.setHighlight("Bones's Field Rule:");
        tipLabel.setHighlightColors(Misc.getHighlightColor());
    }

    protected void renderMoraleAndFieldGuideTab(TooltipMakerAPI info, float width, float opad, float spad) {
        info.setTextWidthOverride(0f);
        info.setBulletedListMode(null);
        info.addSectionHeading("Fleet Prep, Mentoring & Regional Guide", Alignment.MID, opad);

        // Section A: Active Shore Leave Status
        info.addSectionHeading("Section A: Active Shore Leave Status", Alignment.LMID, opad);

        if (OS_ShoreLeaveBuff.isBuffActive()) {
            float rem = OS_ShoreLeaveBuff.getDaysRemaining();
            String daysStr = String.format("%.1f days remaining", rem);
            String faction = OS_ShoreLeaveBuff.getActiveFaction();
            String meal = OS_ShoreLeaveBuff.getMealName(faction);
            String station = getStationOfOrigin(faction);
            String perks = OS_ShoreLeaveBuff.getMealPerkSummary(faction);

            info.addPara("STATUS: SHORE LEAVE ACTIVE (" + daysStr + ")", Misc.getPositiveHighlightColor(), spad);

            float usableWidth = Math.max(260f, width);
            float colParam = Math.round(usableWidth * 0.35f);
            float colVal = usableWidth - colParam - 4f;

            info.beginTable(Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(), 22f,
                "Metric", colParam,
                "Current Fleet Status", colVal
            );
            info.addRowWithGlow(Alignment.LMID, Misc.getTextColor(), "Time Remaining", Alignment.LMID, Misc.getPositiveHighlightColor(), daysStr);
            info.addRow(Alignment.LMID, Misc.getTextColor(), "Active Meal", Alignment.LMID, Misc.getHighlightColor(), meal);
            info.addRow(Alignment.LMID, Misc.getTextColor(), "Station of Origin", Alignment.LMID, Misc.getHighlightColor(), station);
            info.addRow(Alignment.LMID, Misc.getTextColor(), "Active Effect", Alignment.LMID, Misc.getHighlightColor(), perks);

            if (OS_ShoreLeaveBuff.isDigesting()) {
                String digStr = String.format("%.1f days remaining", OS_ShoreLeaveBuff.getDigestionDaysRemaining());
                info.addRow(Alignment.LMID, Misc.getTextColor(), "Digestion Cooldown", Alignment.LMID, Misc.getHighlightColor(), digStr);
            } else {
                info.addRow(Alignment.LMID, Misc.getTextColor(), "Digestion Cooldown", Alignment.LMID, Misc.getPositiveHighlightColor(), "Ready for next meal");
            }
            info.addTable("", 0, 5f);
        } else {
            info.addPara("STATUS: FLEET READY FOR SHORE LEAVE", Misc.getHighlightColor(), spad);
            info.addPara(
                "Dock at any Size 4+ Core faction spaceport and visit 'The Orbiting Spoon' in the Bar to order a 14-day regional pre-sortie meal or mentor your bridge officers.",
                Misc.getTextColor(),
                spad
            );
        }
        info.addSpacer(8f);

        // Section B: Officer Friendship, Mentoring & Skill Retraining
        info.addSectionHeading("Section B: Officer Friendship & Skill Retraining", Alignment.LMID, opad);
        info.addPara(
            "Dining and swapping war stories builds Camaraderie with your seated officer. Higher friendship directly boosts Officer Mentoring XP, Fleet Bonus XP, and unlocks discounted skill retraining:",
            Misc.getTextColor(),
            spad
        );
        bullet(info);
        int baseRespec = OS_OfficerFriendship.isSurvivalMode() ? OS_OfficerFriendship.SURVIVAL_BASE_RESPEC_CREDITS : OS_OfficerFriendship.BASE_RESPEC_CREDITS;
        int loyalRespec = OS_OfficerFriendship.isSurvivalMode() ? OS_OfficerFriendship.SURVIVAL_LOYAL_RESPEC_CREDITS : OS_OfficerFriendship.LOYAL_RESPEC_CREDITS;
        String baseCostStr = "1 SP & " + Misc.getDGSCredits(baseRespec);
        String loyalCostStr = "1 SP & " + Misc.getDGSCredits(loyalRespec);
        addBullet(info, "Favorable Colleague (25%+): +10% Officer Mentoring & Fleet Bonus XP.", spad, Misc.getHighlightColor(), "25%+", "+10%");
        addBullet(info, "Trusted Comrade (50%+): Unlocks Wardroom Tactical Debrief (unlearn any combat skill for " + baseCostStr + ") and +25% Mentoring & Bonus XP.", spad, Misc.getPositiveHighlightColor(), "50%+", baseCostStr, "+25%");
        addBullet(info, "Loyal Confidant (75%+): Cuts skill retraining credit cost in half (" + loyalCostStr + "), +50% Mentoring & Bonus XP, and +2 days Shore Leave duration when dining together (also granted by base-liked regional meals and banquets).", spad, Misc.getPositiveHighlightColor(), "75%+", loyalCostStr, "+50%", "+2 days");
        addBullet(info, "On Leave Synergy: Inactive reserve officers earn +5% bonus Camaraderie on non-disliked meals and suffer 5% less retraining strain.", spad, Misc.getHighlightColor(), "On Leave Synergy", "+5%");
        addBullet(info, "Retraining temporarily strains Camaraderie (-10% to -20%; -5% to -15% On Leave). Elite SP upgrades are not refunded.", spad, Misc.getHighlightColor(), "-10% to -20%", "-5% to -15%");
        unindent(info);
        info.addSpacer(6f);

        info.addPara("Current Fleet Officer Roster:", Misc.getHighlightColor(), spad);
        List<PersonAPI> roster = OS_PickRandomOfficer.getHumanOfficers();
        if (roster.isEmpty()) {
            info.addPara("No human bridge officers currently in fleet.", Misc.getGrayColor(), spad);
        } else {
            bullet(info);
            for (PersonAPI officer : roster) {
                int fs = OS_OfficerFriendship.getFriendship(officer);
                String personality = officer.getPersonalityAPI() != null ? officer.getPersonalityAPI().getDisplayName() : "Steady";
                String dutyTag = OS_OfficerFriendship.isOfficerOnLeave(officer) ? "On Leave" : "Active";
                String summary = OS_OfficerFriendship.getFriendshipPerkSummary(officer);
                Color statusColor = OS_OfficerFriendship.isLoyal(officer) ? Misc.getPositiveHighlightColor()
                        : (OS_OfficerFriendship.canRetrain(officer) ? Misc.getHighlightColor() : Misc.getTextColor());
                addBullet(info, officer.getNameString() + " [" + dutyTag + "] (" + OS_OfficerMentoring.formatOfficerLevel(officer) + ", " + personality + ", " + fs + "%): " + summary,
                    spad, statusColor, officer.getNameString(), "[" + dutyTag + "]", fs + "%");
            }
            unindent(info);
        }
        info.addSpacer(8f);

        // Section C: Regional Pre-Sortie Menu & Cargo Provisions
        int survivalCatering = OS_ShoreLeaveBuff.getSurvivalCateringCost();
        info.addSectionHeading("Section C: Regional Pre-Sortie Menu (Core Factions, Size 4+)", Alignment.LMID, opad);
        if (survivalCatering > 0) {
            info.addPara(String.format("Prices below are base rates (x2 during food shortages) plus %,d cr current Survival crew catering.", survivalCatering), Misc.getGrayColor(), spad);
        } else {
            info.addPara("Prices below are base rates (x2 during local food shortages).", Misc.getGrayColor(), spad);
        }
        bullet(info);
        addMenuBullet(info, "Luddic Path", "luddic_path", survivalCatering, spad);
        addMenuBullet(info, "Pirates", "pirates", survivalCatering, spad);
        addMenuBullet(info, "Hegemony", "hegemony", survivalCatering, spad);
        addMenuBullet(info, "Luddic Church", "luddic_church", survivalCatering, spad);
        addMenuBullet(info, "Independents / Player", "independent", survivalCatering, spad);
        addMenuBullet(info, "Persean League", "persean", survivalCatering, spad);
        addMenuBullet(info, "Tri-Tachyon", "tritachyon", survivalCatering, spad);
        addMenuBullet(info, "Sindrian Diktat", "sindrian_diktat", survivalCatering, spad);
        unindent(info);
        info.addSpacer(4f);

        info.addPara("Cargo Hold Provisions (Scaled 1-10 units by crew count):", Misc.getHighlightColor(), spad);
        bullet(info);
        addBullet(info, "Volturnian Lobster (21d): " + OS_ShoreLeaveBuff.getMealPerkSummary("lobster_feast") + " | +20% to +25% Camaraderie (+5% On Leave).", spad, Misc.getPositiveHighlightColor(), "21d", "+20% to +25%");
        addBullet(info, "Luxury Goods (21d): " + OS_ShoreLeaveBuff.getMealPerkSummary("luxury_feast") + " | +15% to +20% Camaraderie (+5% On Leave).", spad, Misc.getPositiveHighlightColor(), "21d", "+15% to +20%");
        addBullet(info, "Famine Relief Stew (10x Food, 14d): " + OS_ShoreLeaveBuff.getMealPerkSummary("famine_stew") + " | +10% to +15% Camaraderie (+5% On Leave), +5 Faction Rep on non-player markets (30d per-market cooldown).", spad, Misc.getPositiveHighlightColor(), "10x Food", "+10% to +15%", "+5 Faction Rep");
        unindent(info);
        info.addSpacer(10f);
    }

    private void addMenuBullet(TooltipMakerAPI info, String label, String factionKey, int survivalCatering, float pad) {
        int base = OS_ShoreLeaveBuff.getMealPrice(factionKey);
        String priceStr = survivalCatering > 0
                ? String.format("%,d cr", base + survivalCatering)
                : String.format("%,d cr", base);
        addBullet(info, label + " (" + priceStr + "): " + OS_ShoreLeaveBuff.getMealPerkSummary(factionKey), pad, Misc.getHighlightColor(), priceStr);
    }

    private static String getMarketFactionId(MarketAPI m) {
        if (m == null) return null;
        String factionId = m.getFactionId();
        if ((factionId == null || factionId.isEmpty()) && m.getFaction() != null) {
            factionId = m.getFaction().getId();
        }
        return factionId;
    }

    public static String getStationOfOrigin(String factionId) {
        if (Global.getSector() != null) {
            MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
            if (mem != null && mem.contains("$os_shore_leave_station")) {
                String s = mem.getString("$os_shore_leave_station");
                if (s != null && !s.isEmpty()) return s;
            }
        }
        switch (OS_ShoreLeaveBuff.normalizeFactionKey(factionId)) {
            case "hegemony": return "Hegemony Naval Spaceport Commissary";
            case "tritachyon": return "Tri-Tachyon Corporate Concourse";
            case "sindrian_diktat": return "Sindrian Diktat Spaceport Bar";
            case "luddic_church": return "Luddic Church Refectory";
            case "luddic_path": return "Luddic Path Bunker Galley";
            case "pirates": return "Pirate Asteroid Concourse";
            case "persean": return "Persean League High Port";
            case "lobster_feast": return "Volturn Deep-Sea Reserve";
            case "luxury_feast": return "Pre-Collapse Vault Reserve";
            case "famine_stew": return "Portside Relief Cauldron";
            default: return "Independent Spaceport Concourse";
        }
    }

    public static Color getFactionColorSafe(String factionId) {
        if (Global.getSector() != null && factionId != null) {
            FactionAPI f = Global.getSector().getFaction(factionId);
            if (f != null && f.getBaseUIColor() != null) return f.getBaseUIColor();
        }
        return Misc.getTextColor();
    }

    public static Color getFactionColorSafe(MarketAPI market) {
        if (market != null && market.getFaction() != null && market.getFaction().getBaseUIColor() != null) {
            return market.getFaction().getBaseUIColor();
        }
        return Misc.getTextColor();
    }

    @Override
    public String getSortString() { return "The Orbiting Spoon"; }

    @Override
    public String getIcon() { return Global.getSettings().getSpriteName("intel", "fleet_log"); }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = new HashSet<>();
        tags.add(Tags.INTEL_FLEET_LOG);
        return tags;
    }

    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map) {
        MarketAPI closest = null;
        boolean closestInSystem = false;
        float minDist = Float.MAX_VALUE;
        SectorEntityToken player = Global.getSector().getPlayerFleet();
        if (player == null || player.getLocationInHyperspace() == null) return null;

        for (MarketAPI m : Global.getSector().getEconomy().getMarketsCopy()) {
            if (m.getSize() >= 4 && !m.isHidden() && m.getPrimaryEntity() != null && m.getPrimaryEntity().getLocationInHyperspace() != null) {
                if (!OS_IsVanillaFaction.isVanilla(getMarketFactionId(m))) continue;
                boolean sameSystem = player.getStarSystem() != null && player.getStarSystem() == m.getStarSystem();
                float dist = sameSystem ? 0f : Misc.getDistance(player.getLocationInHyperspace(), m.getPrimaryEntity().getLocationInHyperspace());
                if ((sameSystem && !closestInSystem) || (sameSystem == closestInSystem && dist < minDist)) {
                    minDist = dist;
                    closest = m;
                    closestInSystem = sameSystem;
                }
            }
        }
        return closest != null ? closest.getPrimaryEntity() : null;
    }

    @Override
    public IntelSortTier getSortTier() { return IntelSortTier.TIER_0; }

    public static String getShortFactionName(String factionId, String defaultName) {
        switch (OS_ShoreLeaveBuff.normalizeFactionKey(factionId)) {
            case "sindrian_diktat": return "Diktat";
            case "luddic_church": return "Church";
            case "luddic_path": return "Path";
            case "persean": return "League";
            default: return defaultName;
        }
    }

    public static class SpoonDinerEntry implements Comparable<SpoonDinerEntry> {
        public MarketAPI market;
        public String dishName;
        public int price;
        public float distLY;
        public boolean inSystem;

        @Override
        public int compareTo(SpoonDinerEntry o) {
            return Float.compare(this.distLY, o.distLY);
        }
    }

    private void addBullet(TooltipMakerAPI info, String text, float pad, Color highlightColor, String... highlights) {
        info.setTextWidthOverride(0f);
        LabelAPI label = info.addPara(text, pad);
        if (highlights != null && highlights.length > 0) {
            label.setHighlight(highlights);
            if (highlightColor != null) {
                label.setHighlightColor(highlightColor);
            }
        }
    }
}
