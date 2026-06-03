package cope.cosmos.client.ui.clickgui;

import cope.cosmos.client.Cosmos;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.client.ClickGUIModule;
import cope.cosmos.client.features.modules.world.WallhackModule;
import cope.cosmos.client.features.modules.visual.BlockESPModule; // เพิ่ม Import ของ BlockESP
import cope.cosmos.client.ui.clickgui.screens.configuration.component.ClickType;
import cope.cosmos.client.ui.clickgui.screens.configuration.component.components.category.CategoryFrameComponent;
import cope.cosmos.client.ui.clickgui.screens.configuration.taskbar.Taskbar;
import cope.cosmos.client.ui.util.InterfaceWrapper;
import cope.cosmos.client.ui.util.MousePosition;
import cope.cosmos.client.ui.util.ScissorStack;
import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec2f;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author linustouchtips
 * @since 01/29/2022
 */
public class ClickGUIScreen extends GuiScreen implements InterfaceWrapper {

    private final MousePosition mouse = new MousePosition(Vec2f.ZERO, false, false, false, false);
    private final LinkedList<CategoryFrameComponent> categoryFrameComponents = new LinkedList<>();
    private final ScissorStack scissorStack = new ScissorStack();
    private final Taskbar taskbar = new Taskbar();

    private GuiTextField searchBox;
    private int blockScrollY = 0;
    private final List<Block> allBlocks = new ArrayList<>();
    private List<Block> filteredBlocks = new ArrayList<>();
    private boolean blocksLoaded = false;

    public ClickGUIScreen() {
        int frameSpace = 0;
        for (Category category : Category.values()) {
            if (!category.equals(Category.HIDDEN)) {
                categoryFrameComponents.add(new CategoryFrameComponent(category, new Vec2f(10 + frameSpace, 20)));
                frameSpace += 110;
            }
        }
    }

    private void initBlocks() {
        if (blocksLoaded) return;
        searchBox = new GuiTextField(999, mc.fontRenderer, 0, 0, 220, 20);
        searchBox.setFocused(true);
        searchBox.setCanLoseFocus(false);
        
        allBlocks.clear();
        for (ResourceLocation location : Block.REGISTRY.getKeys()) {
            Block block = Block.REGISTRY.getObject(location);
            if (block != null && !block.getLocalizedName().equals("tile.air.name")) {
                allBlocks.add(block);
            }
        }
        filteredBlocks = new ArrayList<>(allBlocks);
        blocksLoaded = true;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);

        try {
            drawDefaultBackground();
        } catch (NullPointerException ignored) {}

        categoryFrameComponents.forEach(CategoryFrameComponent::drawComponent);

        CategoryFrameComponent focusedFrameComponent = categoryFrameComponents
                .stream()
                .filter(categoryFrameComponent -> isMouseOver(categoryFrameComponent.getPosition().x, categoryFrameComponent.getPosition().y + categoryFrameComponent.getTitle(), categoryFrameComponent.getWidth(), categoryFrameComponent.getHeight()))
                .findFirst()
                .orElse(null);

        boolean isWallhack = WallhackModule.editBlocks.getValue();
        boolean isBlockESP = BlockESPModule.editBlocks.getValue();

        if (Mouse.hasWheel()) {
            int scroll = Mouse.getDWheel();
            if (scroll != 0) {
                int startX = width / 2 - 120;
                int startY = height / 2 - 100;
                
                // ถ้าระบบค้นหาบล็อกเปิดอยู่ และเมาส์อยู่ในกรอบ
                if ((isWallhack || isBlockESP) && mouseX >= startX && mouseX <= startX + 240 && mouseY >= startY && mouseY <= startY + 200) {
                    if (scroll > 0) blockScrollY += 20;
                    else blockScrollY -= 20;
                    if (blockScrollY > 0) blockScrollY = 0;
                } else if (focusedFrameComponent != null) {
                    focusedFrameComponent.onScroll(scroll);
                }
            }
        }

        taskbar.drawComponent();

        // [CUSTOM] วาดหน้าต่างค้นหาบล็อกเมื่อเปิด EditBlocks (รองรับทั้ง Wallhack และ BlockESP)
        if (isWallhack || isBlockESP) {
            initBlocks();
            drawRect(0, 0, width, height, 0x60000000);
            int startX = width / 2 - 120;
            int startY = height / 2 - 100;
            
            drawRect(startX, startY, startX + 240, startY + 200, 0xFF17171D);
            drawRect(startX, startY, startX + 240, startY + 2, 0xFF7A51FF); 

            // โชว์หัวข้อว่าเป็นของ Module ไหน
            String title = isWallhack ? "Wallhack Blocks" : "BlockESP Search";
            mc.fontRenderer.drawStringWithShadow(title + " (Click setting again to close)", startX + 10, startY + 10, 0xFFAAAAAA);
            
            searchBox.x = startX + 10;
            searchBox.y = startY + 25;
            searchBox.drawTextBox();

            int listY = searchBox.y + 30 + blockScrollY;
            for (Block block : filteredBlocks) {
                if (listY > searchBox.y + 25 && listY < startY + 190) {
                    String blockName = block.getLocalizedName();
                    
                    // เลือกว่าจะดึงค่าจาก Wallhack หรือ BlockESP มาแสดง
                    boolean isSelected = isWallhack 
                            ? WallhackModule.xrayBlocks.getValue().contains(block) 
                            : BlockESPModule.searchBlocks.getValue().contains(block);

                    int color = isSelected ? 0xFF00FF00 : 0xFFFFFFFF;
                    String prefix = isSelected ? "[+] " : "[ ] ";
                    
                    mc.fontRenderer.drawStringWithShadow(prefix + blockName, searchBox.x + 5, listY, color);
                }
                listY += 15;
            }
        }

        // ==========================================
        // [CUSTOM] ระบบวาด Description ของ Module และ Settings ด้านใน
        // ==========================================
        if (focusedFrameComponent != null && !(isWallhack || isBlockESP)) {
            focusedFrameComponent.getModuleComponents().forEach(component -> {
                if (component.getModule() != null) {
                    float compX = component.getCategoryFrameComponent().getPosition().x;
                    float compY = component.getFeatureHeight();
                    float compWidth = component.getCategoryFrameComponent().getWidth();

                    // เช็คว่าเมาส์ชี้ที่แถบชื่อโมดูลอยู่หรือไม่
                    if (isMouseOver(compX, compY, compWidth, 14)) {
                        String desc = component.getModule().getDescription();
                        if (desc != null && !desc.isEmpty()) {
                            drawDescriptionBox(desc, mouseX, mouseY);
                        }
                    }

                    // ถ้าโมดูลกำลังกางอยู่ ให้ไล่เช็ค Setting ทีละบรรทัดว่าโดนชี้หรือไม่
                    if (component.isOpen()) {
                        float setY = compY + 14; 
                        for (cope.cosmos.client.ui.clickgui.screens.configuration.component.components.setting.SettingComponent<?> settingComponent : component.getSettingComponents()) {
                            if (settingComponent.getSetting().isVisible()) {
                                float setHeight = settingComponent.getHeight();
                                if (isMouseOver(compX, setY, compWidth, setHeight)) {
                                    String desc = settingComponent.getSetting().getDescription();
                                    if (desc != null && !desc.isEmpty()) {
                                        drawDescriptionBox(desc, mouseX, mouseY);
                                    }
                                }
                                setY += setHeight;
                            }
                        }
                    }
                }
            });
        }
        // ==========================================

        mouse.setLeftClick(false);
        mouse.setRightClick(false);
        mouse.setPosition(new Vec2f(mouseX, mouseY));
    }

    // [CUSTOM] ฟังก์ชันสำหรับวาดกรอบ Description
    private void drawDescriptionBox(String desc, int mouseX, int mouseY) {
        int textWidth = mc.fontRenderer.getStringWidth(desc);
        int boxX = mouseX + 10;
        int boxY = mouseY - 10;
        
        // วาดกรอบสีดำโปร่งแสง
        net.minecraft.client.gui.Gui.drawRect(boxX - 2, boxY - 2, boxX + textWidth + 2, boxY + 12, 0x90000000);
        // วาดตัวหนังสือสีขาว
        mc.fontRenderer.drawStringWithShadow(desc, boxX, boxY, -1);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        List<CategoryFrameComponent> reverseCategoryFrameComponents = new ArrayList<>(categoryFrameComponents);
        Collections.reverse(reverseCategoryFrameComponents);

        switch (mouseButton) {
            case 0:
                mouse.setLeftClick(true);
                mouse.setLeftHeld(true);

                // [CUSTOM] ตรวจจับการคลิกในกล่องเลือกบล็อก
                boolean isWallhack = WallhackModule.editBlocks.getValue();
                boolean isBlockESP = BlockESPModule.editBlocks.getValue();

                if (isWallhack || isBlockESP) {
                    int startX = width / 2 - 120;
                    int startY = height / 2 - 100;
                    
                    if (mouseX >= startX && mouseX <= startX + 240 && mouseY >= startY && mouseY <= startY + 200) {
                        searchBox.mouseClicked(mouseX, mouseY, mouseButton);

                        int listY = searchBox.y + 30 + blockScrollY;
                        for (Block block : filteredBlocks) {
                            if (listY > searchBox.y + 25 && listY < startY + 190) {
                                if (mouseX >= searchBox.x && mouseX <= startX + 230 && mouseY >= listY && mouseY <= listY + 12) {
                                    
                                    // เพิ่มหรือลบบล็อก ออกจาก Module ที่เราเพิ่งกดเปิดมา
                                    if (isWallhack) {
                                        if (WallhackModule.xrayBlocks.getValue().contains(block)) {
                                            WallhackModule.xrayBlocks.getValue().remove(block);
                                        } else {
                                            WallhackModule.xrayBlocks.getValue().add(block);
                                        }
                                    } else {
                                        if (BlockESPModule.searchBlocks.getValue().contains(block)) {
                                            BlockESPModule.searchBlocks.getValue().remove(block);
                                        } else {
                                            BlockESPModule.searchBlocks.getValue().add(block);
                                        }
                                    }
                                    
                                    mc.player.playSound(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.0f);
                                    break;
                                }
                            }
                            listY += 15;
                        }
                        return; // บล็อกคลิกไม่ให้ทะลุไปโดนเมนูด้านหลัง
                    }
                }

                for (CategoryFrameComponent categoryFrameComponent : reverseCategoryFrameComponents) {
                    if (isMouseOver(categoryFrameComponent.getPosition().x, categoryFrameComponent.getPosition().y, categoryFrameComponent.getWidth(), categoryFrameComponent.getTitle() + categoryFrameComponent.getHeight() + 2)) {
                        categoryFrameComponent.onClick(ClickType.LEFT);
                        int index = categoryFrameComponents.indexOf(categoryFrameComponent);
                        categoryFrameComponents.addLast(categoryFrameComponent);
                        categoryFrameComponents.remove(index);
                        break;
                    }
                }
                break;
                
            case 1:
                mouse.setRightClick(true);
                mouse.setRightHeld(true);

                for (CategoryFrameComponent categoryFrameComponent : reverseCategoryFrameComponents) {
                    if (isMouseOver(categoryFrameComponent.getPosition().x, categoryFrameComponent.getPosition().y, categoryFrameComponent.getWidth(), categoryFrameComponent.getTitle() + categoryFrameComponent.getHeight() + 2)) {
                        categoryFrameComponent.onClick(ClickType.RIGHT);
                        break;
                    }
                }
                break;

            default:
                if (ClickType.getByIdentifier(mouseButton) != null) {
                    for (CategoryFrameComponent categoryFrameComponent : reverseCategoryFrameComponents) {
                        categoryFrameComponent.onClick(ClickType.getByIdentifier(mouseButton));
                    }
                }
                break;
        }
        
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (state == 0) {
            mouse.setLeftHeld(false);
            mouse.setRightHeld(false);
            categoryFrameComponents.forEach(categoryFrameComponent -> {
                categoryFrameComponent.setDragging(false);
                categoryFrameComponent.setExpanding(false);
            });
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) throws IOException {
        boolean isWallhack = WallhackModule.editBlocks.getValue();
        boolean isBlockESP = BlockESPModule.editBlocks.getValue();

        // [CUSTOM] ดักจับการพิมพ์เมื่อหน้าต่างเลือกบล็อกเปิดอยู่
        if ((isWallhack || isBlockESP) && searchBox != null && searchBox.isFocused()) {
            if (keyCode == 1) { // หากกดปุ่ม ESC ให้ปิดหน้าต่างเลือกบล็อก
                if (isWallhack) WallhackModule.editBlocks.setValue(false);
                if (isBlockESP) BlockESPModule.editBlocks.setValue(false);
                return;
            }
            searchBox.textboxKeyTyped(typedChar, keyCode);
            String query = searchBox.getText().toLowerCase();
            filteredBlocks = allBlocks.stream()
                    .filter(b -> b.getLocalizedName().toLowerCase().contains(query) || b.getRegistryName().toString().toLowerCase().contains(query))
                    .collect(Collectors.toList());
            blockScrollY = 0;
            return;
        }

        super.keyTyped(typedChar, keyCode);
        categoryFrameComponents.forEach(categoryFrameComponent -> categoryFrameComponent.onType(keyCode));
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        
        // [CUSTOM] รีเซ็ตปุ่มสวิตช์กลับเป็นเท็จเมื่อปิดเมนู ClickGUI
        WallhackModule.editBlocks.setValue(false);
        BlockESPModule.editBlocks.setValue(false); // ปิด BlockESP ด้วย

        Cosmos.EVENT_BUS.unregister(this);
        ClickGUIModule.INSTANCE.disable(true);
        
        // บันทึกการตั้งค่าทั้งหมดลงไฟล์ JSON
        Cosmos.INSTANCE.getConfigManager().saveGUI();

        if (mc.entityRenderer.isShaderActive()) {
            mc.entityRenderer.getShaderGroup().deleteShaderGroup();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return ClickGUIModule.pauseGame.getValue();
    }

    @SubscribeEvent
    public void onRenderHUD(RenderGameOverlayEvent.Pre event) {
        if (!event.getType().equals(ElementType.TEXT) && !event.getType().equals(ElementType.CHAT)) {
            event.setCanceled(true);
        }
    }

    public LinkedList<CategoryFrameComponent> getCategoryFrameComponents() {
        return categoryFrameComponents;
    }

    public ScissorStack getScissorStack() {
        return scissorStack;
    }

    public MousePosition getMouse() {
        return mouse;
    }
}