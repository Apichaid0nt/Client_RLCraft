package cope.cosmos.client.features.modules.visual;

import cope.cosmos.client.events.render.gui.tooltip.RenderTooltipEvent;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import cope.cosmos.util.render.FontUtil;
import cope.cosmos.util.string.ColorUtil;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.MapData;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.awt.*;

/**
 * @author linustouchtips
 * @since 08/17/2022
 */
public class TooltipsModule extends Module {
    public static TooltipsModule INSTANCE;

    // Resource location for the vanilla shulker box GUI texture
    private static final ResourceLocation SHULKER_GUI_TEXTURE = new ResourceLocation("textures/gui/container/shulker_box.png");

    public TooltipsModule() {
        super("Tooltips", new String[] {"ItemPreview", "ShulkerPreview"}, Category.VISUAL, "Displays detailed tooltips");
        INSTANCE = this;
    }

    // **************************** general ****************************

    public static Setting<Boolean> shulkers = new Setting<>("Shulkers", true)
            .setDescription("Renders detailed tooltip for shulkers");

    public static Setting<Boolean> maps = new Setting<>("Maps", true)
            .setDescription("Renders detailed tooltip for maps");

    @SubscribeEvent
    public void onRenderTooltip(RenderTooltipEvent event) {

        // Ignore empty items
        if (!event.getItemStack().isEmpty()) {

            // Check if the item is a shulker box
            if (event.getItemStack().getTagCompound() != null && event.getItemStack().getTagCompound().hasKey("BlockEntityTag", 10)) {
                if (event.getItemStack().getTagCompound().getCompoundTag("BlockEntityTag").hasKey("Items", 9)) {

                    // Custom shulker tooltip
                    if (shulkers.getValue()) {

                        // Cancel the vanilla tooltip rendering
                        event.setCanceled(true);

                        // Load all items inside the shulker box
                        NonNullList<ItemStack> itemList = NonNullList.withSize(27, ItemStack.EMPTY);
                        ItemStackHelper.loadAllItems(event.getItemStack().getTagCompound().getCompoundTag("BlockEntityTag"), itemList);

                        // Setup rendering environment
                        GlStateManager.enableBlend();
                        GlStateManager.disableRescaleNormal();
                        RenderHelper.disableStandardItemLighting();
                        GlStateManager.disableLighting();
                        GlStateManager.disableDepth();

                        int bgX = event.getX() + 8;
                        int bgY = event.getY() - 24;

                        // Draw the vanilla shulker box GUI texture
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(0, 0, 300); // Push to front
                        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                        mc.getTextureManager().bindTexture(SHULKER_GUI_TEXTURE);
                        
                        // Render the top 76 pixels of the shulker GUI (Title + 3 Rows)
                        Gui.drawModalRectWithCustomSizedTexture(bgX, bgY, 0, 0, 176, 76, 256, 256);

                        // Draw the shulker box title using the vanilla dark gray color (0x404040) without shadow
                        mc.fontRenderer.drawString(event.getItemStack().getDisplayName(), bgX + 8, bgY + 6, 0x404040);
                        GlStateManager.popMatrix();

                        // Prepare item rendering
                        mc.getRenderItem().zLevel = 300;
                        GlStateManager.enableBlend();
                        GlStateManager.enableAlpha();
                        GlStateManager.enableTexture2D();
                        GlStateManager.enableLighting();
                        GlStateManager.enableDepth();
                        RenderHelper.enableGUIStandardItemLighting();

                        // Render each item inside the shulker box inventory grid
                        for (int i = 0; i < itemList.size(); i++) {
                            // Vanilla item slots are separated by 18 pixels (16px item + 2px border)
                            int itemX = bgX + 8 + (i % 9) * 18;
                            int itemY = bgY + 18 + (i / 9) * 18;

                            mc.getRenderItem().renderItemAndEffectIntoGUI(itemList.get(i), itemX, itemY);
                            mc.getRenderItem().renderItemOverlayIntoGUI(mc.fontRenderer, itemList.get(i), itemX, itemY, null);
                        }

                        // Restore rendering states
                        RenderHelper.disableStandardItemLighting();
                        mc.getRenderItem().zLevel = 0;
                        GlStateManager.enableLighting();
                        GlStateManager.enableDepth();
                        RenderHelper.enableStandardItemLighting();
                        GlStateManager.enableRescaleNormal();
                    }
                }
            }

            // Check if the item is a map
            if (event.getItemStack().getItem() instanceof ItemMap) {

                // Get item's map data
                MapData mapData = ((ItemMap) event.getItemStack().getItem()).getMapData(event.getItemStack(), mc.world);

                // Check if the map data is valid
                if (mapData != null) {

                    // Custom map tooltip
                    if (maps.getValue()) {

                        // Cancel the vanilla tooltip rendering
                        event.setCanceled(true);

                        // Setup rendering environment
                        GlStateManager.enableBlend();
                        GlStateManager.disableRescaleNormal();
                        RenderHelper.disableStandardItemLighting();
                        GlStateManager.disableLighting();
                        GlStateManager.disableDepth();

                        // Draw container background
                        GuiScreen.drawRect(event.getX() + 6, event.getY() - 3, event.getX() + 96, event.getY() + 11, new Color(23, 23, 29).getRGB());
                        GuiScreen.drawRect(event.getX() + 6, event.getY() + 11, event.getX() + 96, event.getY() + 13, ColorUtil.getPrimaryColor().getRGB());

                        // Draw map title
                        FontUtil.drawStringWithShadow(event.getItemStack().getDisplayName(), event.getX() + 8, event.getY(), -1);

                        // Prepare map rendering
                        mc.getRenderItem().zLevel = 300;
                        GlStateManager.enableBlend();
                        GlStateManager.enableAlpha();
                        GlStateManager.enableTexture2D();
                        GlStateManager.enableLighting();
                        GlStateManager.enableDepth();
                        RenderHelper.enableGUIStandardItemLighting();

                        // Render the map content
                        GlStateManager.translate(event.getX() + 6, event.getY() + 13, 0);
                        GlStateManager.scale(0.7F, 0.7F, 0);
                        GL11.glDepthRange(0, 0.01);
                        mc.entityRenderer.getMapItemRenderer().renderMap(mapData, false);
                        GL11.glDepthRange(0, 1.0);
                        GlStateManager.scale(1 / 0.7F, 1 / 0.7F, 0);

                        // Restore rendering states
                        RenderHelper.disableStandardItemLighting();
                        mc.getRenderItem().zLevel = 0;
                        GlStateManager.enableLighting();
                        GlStateManager.enableDepth();
                        RenderHelper.enableStandardItemLighting();
                        GlStateManager.enableRescaleNormal();
                    }
                }
            }
        }
    }
}