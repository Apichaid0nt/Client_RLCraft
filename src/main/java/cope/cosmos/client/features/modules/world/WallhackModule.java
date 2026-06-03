package cope.cosmos.client.features.modules.world;

import cope.cosmos.client.events.client.SettingUpdateEvent;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import net.minecraft.block.Block;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * @author aesthetical , Apichaid0nt
 * @since 4/06/2026
 */

public class WallhackModule extends Module {
    public static WallhackModule INSTANCE;

    public static Setting<List<Block>> xrayBlocks = new Setting<List<Block>>("XrayBlocks", new ArrayList<Block>())
            .setDescription("Selected blocks for Wallhack");

    public WallhackModule() {
        super("Wallhack", new String[] {"XRay"}, Category.WORLD, "Allows you to see desired blocks through walls");
        INSTANCE = this;
    }

    public static Setting<Boolean> editBlocks = new Setting<>("EditBlocks", false)
            .setAlias("SelectBlocks")
            .setDescription("Toggle to open the block selector");

    private boolean forgeLightPipelineEnabled;

    @Override
    public void onEnable() {
        super.onEnable();
        forgeLightPipelineEnabled = ForgeModContainer.forgeLightPipelineEnabled;
        ForgeModContainer.forgeLightPipelineEnabled = false;

        mc.renderChunksMany = false;
        reloadRenderers();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        ForgeModContainer.forgeLightPipelineEnabled = forgeLightPipelineEnabled;

        mc.renderChunksMany = true;
        reloadRenderers();
    }

    @SubscribeEvent
    public void onSettingUpdate(SettingUpdateEvent event) {
    }

    private void reloadRenderers() {
        if (mc.world != null && mc.player != null && mc.renderGlobal != null) {
            Vec3d pos = mc.player.getPositionVector();
            int dist = mc.gameSettings.renderDistanceChunks * 16;

            mc.renderGlobal.markBlockRangeForRenderUpdate(
                    (int) (pos.x) - dist, (int) (pos.y) - dist, (int) (pos.z) - dist,
                    (int) (pos.x) + dist, (int) (pos.y) + dist, (int) (pos.z) + dist);
        }
    }

    public boolean isValid(Block in) {
        return xrayBlocks.getValue().contains(in);
    }
}