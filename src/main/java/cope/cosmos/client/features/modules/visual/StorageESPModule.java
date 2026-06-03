package cope.cosmos.client.features.modules.visual;

import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.item.EntityMinecartChest;
import net.minecraft.tileentity.*;
import net.minecraft.util.math.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * Converted from Lambda's StorageESP
 */
public class StorageESPModule extends Module {
    public static StorageESPModule INSTANCE;

    public StorageESPModule() {
        super("StorageESP", new String[] {"ContainerESP"}, Category.VISUAL, "Draws an ESP on top of storage units");
        INSTANCE = this;
    }

    // Settings
    public static Setting<Boolean> chest = new Setting<>("Chest", true).setDescription("Highlight Chests");
    public static Setting<Boolean> shulker = new Setting<>("Shulker", true).setDescription("Highlight Shulker Boxes");
    public static Setting<Boolean> enderChest = new Setting<>("EnderChest", true).setDescription("Highlight Ender Chests");
    public static Setting<Boolean> furnace = new Setting<>("Furnace", false).setDescription("Highlight Furnaces");
    public static Setting<Boolean> hopper = new Setting<>("Hopper", false).setDescription("Highlight Hoppers");
    public static Setting<Boolean> cart = new Setting<>("Minecart", false).setDescription("Highlight Minecart Chests");
    public static Setting<Boolean> frame = new Setting<>("ItemFrame", false).setDescription("Highlight Item Frames");

    @Override
    public void onRender3D() {
        if (mc.world == null || mc.player == null) return;

        // ตั้งค่า OpenGL สำหรับวาดกล่องทะลุกำแพง
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(2.0f);

        double renderPosX = mc.getRenderManager().viewerPosX;
        double renderPosY = mc.getRenderManager().viewerPosY;
        double renderPosZ = mc.getRenderManager().viewerPosZ;

        // 1. วาด TileEntities (กล่องที่วางบนพื้น)
        for (TileEntity tile : mc.world.loadedTileEntityList) {
            boolean draw = false;
            float r = 1, g = 1, b = 1;

            if (chest.getValue() && tile instanceof TileEntityChest) { draw = true; r = 1.0f; g = 0.5f; b = 0.0f; } // สีส้ม
            else if (shulker.getValue() && tile instanceof TileEntityShulkerBox) { draw = true; r = 1.0f; g = 0.0f; b = 1.0f; } // สีม่วงชมพู
            else if (enderChest.getValue() && tile instanceof TileEntityEnderChest) { draw = true; r = 0.5f; g = 0.0f; b = 1.0f; } // สีม่วง
            else if (furnace.getValue() && tile instanceof TileEntityFurnace) { draw = true; r = 0.5f; g = 0.5f; b = 0.5f; } // สีเทา
            else if (hopper.getValue() && tile instanceof TileEntityHopper) { draw = true; r = 0.3f; g = 0.3f; b = 0.3f; } // สีเทาเข้ม

            if (draw) {
                AxisAlignedBB bb = mc.world.getBlockState(tile.getPos()).getSelectedBoundingBox(mc.world, tile.getPos())
                        .offset(-renderPosX, -renderPosY, -renderPosZ);
                RenderGlobal.drawSelectionBoundingBox(bb, r, g, b, 0.5f);
            }
        }

        // 2. วาด Entities (รถรางกล่อง, กรอบรูป)
        for (Entity entity : mc.world.loadedEntityList) {
            boolean draw = false;
            float r = 1, g = 1, b = 1;

            if (cart.getValue() && entity instanceof EntityMinecartChest) { draw = true; r = 0.0f; g = 1.0f; b = 0.0f; } // สีเขียว
            else if (frame.getValue() && entity instanceof EntityItemFrame) { draw = true; r = 1.0f; g = 0.5f; b = 0.0f; } // สีส้ม

            if (draw && entity.getEntityBoundingBox() != null) {
                AxisAlignedBB bb = entity.getEntityBoundingBox().offset(-renderPosX, -renderPosY, -renderPosZ);
                RenderGlobal.drawSelectionBoundingBox(bb, r, g, b, 0.5f);
            }
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }
}