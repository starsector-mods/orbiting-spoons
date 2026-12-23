package data.campaign;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.thoughtworks.xstream.XStream;
import data.campaign.buffs.OS_ShoreLeaveBuff;
import data.campaign.config.OS_ModConfig;
import data.campaign.intel.OS_ShoreLeaveIntel;
import data.campaign.intel.OS_SpoonDirectoryIntel;

public class OS_ModPlugin extends BaseModPlugin {

    /**
     * Called before save deserialization. Registers XStream aliases so that
     * saves created with prior versions of the mod can always resolve classes cleanly.
     */
    @Override
    public void configureXStream(XStream x) {
        x.alias("OS_SpoonDirectoryIntel", OS_SpoonDirectoryIntel.class);
        x.alias("OS_SpoonDirectoryIntel$DirectoryTab", OS_SpoonDirectoryIntel.DirectoryTab.class);
        x.alias("OS_ShoreLeaveBuff", OS_ShoreLeaveBuff.class);
        x.alias("OS_ShoreLeaveIntel", OS_ShoreLeaveIntel.class);
        x.alias("OS_OfficerFriendship", OS_OfficerFriendship.class);
        x.aliasPackage("data.campaign", "data.campaign");
    }

    @Override
    public void onGameLoad(boolean newGame) {
        super.onGameLoad(newGame);

        // Purge obsolete Shore Leave intel entries from older mod versions
        OS_ShoreLeaveIntel.cleanupLegacyIntel();

        // Purge any legacy persistent scripts or old permanent officer doctrine buffs from older savegames
        if (Global.getSector() != null) {
            Global.getSector().removeScriptsOfClass(OS_ShoreLeaveBuff.class);
            if (Global.getSector().getPlayerFleet() != null) {
                OS_OfficerFriendship.unapplyLoyalBonus(Global.getSector().getPlayerFleet());
            }
        }

        // Refresh mod settings (LunaLib or JSON config) before syncing HUD hints
        OS_ModConfig.refreshConfig();

        // Sync buff state from save memory keys
        OS_ShoreLeaveBuff.syncOnLoad();

        // Ensure the directory intel exists
        OS_SpoonDirectoryIntel.addIntelIfNeeded();
    }

    @Override
    public void onNewGameAfterTimePass() {
        OS_SpoonDirectoryIntel.addIntelIfNeeded();
    }
}
