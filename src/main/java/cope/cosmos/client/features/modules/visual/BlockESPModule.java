package cope.cosmos.client.features.modules.visual;

import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class BlockESPModule extends Module {
    public static BlockESPModule INSTANCE;

    // สำหรับเก็บรายการบล็อกที่เลือกใน GUI
    public static Setting<List<Block>> searchBlocks = new Setting<List<Block>>("SearchBlocks", new ArrayList<Block>())
            .setDescription("Selected blocks for BlockESP");

    public static Setting<Boolean> editBlocks = new Setting<>("EditBlocks", false)
            .setAlias("SelectBlocks")
            .setDescription("Toggle to open the block selector");

    public static Setting<Double> radius = new Setting<>("Radius", 10.0, 30.0, 50.0, 0)
            .setDescription("Scan radius");

    // Thread-safe list เพื่อป้องกันเกมแครชเวลาแสกน
    private final CopyOnWriteArrayList<BlockPos> renderBlocks = new CopyOnWriteArrayList<>();
    private Thread searchThread;

    public BlockESPModule() {
        super("BlockESP", new String[] {"Search", "BlockSearch"}, Category.VISUAL, "Highlights selected blocks in the world");
        INSTANCE = this;
    }

    @Override
    public void onUpdate() {
        if (mc.player == null || mc.world == null || searchBlocks.getValue().isEmpty()) return;

        // สแกนเฉพาะตอนที่ Thread ก่อนหน้าทำงานเสร็จแล้ว เพื่อลดอาการแลค
        if (searchThread == null || !searchThread.isAlive()) {
            searchThread = new Thread(() -> {
                List<BlockPos> foundBlocks = new ArrayList<>();
                int r = radius.getValue().intValue();
                BlockPos playerPos = mc.player.getPosition();

                // วนลูปสแกนบล็อกรอบตัวผู้เล่น
                for (int x = -r; x <= r; x++) {
                    for (int y = -r; y <= r; y++) {
                        for (int z = -r; z <= r; z++) {
                            BlockPos pos = playerPos.add(x, y, z);
                            Block block = mc.world.getBlockState(pos).getBlock();
                            if (searchBlocks.getValue().contains(block)) {
                                foundBlocks.add(pos);
                            }
                        }
                    }
                }
                
                renderBlocks.clear();
                renderBlocks.addAll(foundBlocks);
            });
            searchThread.start();
        }
    }

    @Override
    public void onRender3D() {
        if (mc.player == null || mc.world == null || renderBlocks.isEmpty()) return;

        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(1.5f);

        double renderPosX = mc.getRenderManager().viewerPosX;
        double renderPosY = mc.getRenderManager().viewerPosY;
        double renderPosZ = mc.getRenderManager().viewerPosZ;

        for (BlockPos pos : renderBlocks) {
            AxisAlignedBB bb = mc.world.getBlockState(pos).getSelectedBoundingBox(mc.world, pos)
                    .offset(-renderPosX, -renderPosY, -renderPosZ);
            
            // วาดกรอบสีฟ้าสว่างสำหรับ BlockESP
            RenderGlobal.drawSelectionBoundingBox(bb, 0.0f, 0.8f, 1.0f, 0.6f);
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }
}