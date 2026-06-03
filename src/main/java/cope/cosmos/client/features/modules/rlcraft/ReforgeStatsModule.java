package cope.cosmos.client.features.modules.rlcraft;

import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;

import java.util.List;

public class ReforgeStatsModule extends Module {
    public static ReforgeStatsModule INSTANCE;

    private long lastReforgeTime = 0;

    public static Setting<Boolean> showStats = new Setting<>("ShowStats", true)
            .setDescription("Toggle reforge stats rendering on screen");
            
    public static Setting<Boolean> autoReforge = new Setting<>("AutoReforge", false)
            .setDescription("Automatically reforge until target is met");

    public static Setting<TargetQuality> targetQuality = new Setting<>("TargetQuality", TargetQuality.LEGENDARY)
            .setDescription("Target quality to stop reforging");
            
    public static Setting<TargetBauble> targetBauble = new Setting<>("TargetBauble", TargetBauble.ATK_DMG)
            .setDescription("Target bauble stat to stop reforging");
            
    public static Setting<Integer> baubleValueIndex = new Setting<>("BaubleValueIndex", 3) 
            .setDescription("Selected value index for the target bauble");
            
    public static Setting<Double> delay = new Setting<>("DelayMS", 300.0, 50.0, 1000.0, 0)
            .setDescription("Delay between reforge clicks in milliseconds");

    public ReforgeStatsModule() {
        super("ReforgeStats", new String[] {"ReforgeESP"}, Category.RLCRAFT, "Shows item stats and automates reforging");
        INSTANCE = this;
    }

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!isEnabled() || mc.player == null) return;

        if (mc.currentScreen instanceof GuiContainer) {
            GuiContainer gui = (GuiContainer) mc.currentScreen;
            String guiName = gui.getClass().getSimpleName();
            
            // แยกประเภทหน้าต่างอัตโนมัติ
            boolean isQualityGUI = guiName.contains("Reforging"); // ของ Quality Tools
            boolean isBaubleGUI = !isQualityGUI && guiName.toLowerCase().contains("reforge"); // ของ Bountiful Baubles
            
            if (isQualityGUI || isBaubleGUI) {
                
                int guiLeft = gui.getGuiLeft();
                int guiTop = gui.getGuiTop();

                // ==========================================
                // 1. Draw Custom UI (ปรับขนาดตามหน้าต่างอัตโนมัติ)
                // ==========================================
                int boxX = guiLeft - 105;
                int boxY = guiTop + 15;
                int boxWidth = 100;
                
                // ถ้าเป็นหน้า Bauble จะใช้พื้นที่ 3 แถว (Auto, Target, Value) ถ้าหน้าปกติใช้ 2 แถว
                int boxHeight = isBaubleGUI ? 50 : 35; 

                Gui.drawRect(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xFFC6C6C6);

                mc.fontRenderer.drawStringWithShadow("Auto: " + (autoReforge.getValue() ? "\u00A7aON" : "\u00A7cOFF"), boxX + 5, boxY + 5, -1);
                
                if (isBaubleGUI) {
                    mc.fontRenderer.drawStringWithShadow("Target: \u00A7b" + targetBauble.getValue().name(), boxX + 5, boxY + 20, -1);
                    
                    String[] currentValues = targetBauble.getValue().getValues();
                    if (baubleValueIndex.getValue() >= currentValues.length) {
                        baubleValueIndex.setValue(0);
                    }
                    String val = currentValues[baubleValueIndex.getValue()];
                    mc.fontRenderer.drawStringWithShadow("Value: \u00A7a+" + val, boxX + 5, boxY + 35, -1);
                } else {
                    mc.fontRenderer.drawStringWithShadow("Target: \u00A7b" + targetQuality.getValue().name(), boxX + 5, boxY + 20, -1);
                }

                // ==========================================
                // 2. Logic for rendering stats and parsing Tooltip
                // ==========================================
                if (gui.inventorySlots != null && !gui.inventorySlots.inventorySlots.isEmpty()) {
                    Slot reforgeSlot = gui.inventorySlots.inventorySlots.get(0);
                    
                    if (reforgeSlot != null && reforgeSlot.getHasStack()) {
                        ItemStack stack = reforgeSlot.getStack();
                        
                        int textX = guiLeft + reforgeSlot.xPos + 24;
                        int textY = guiTop + reforgeSlot.yPos;
                        
                        List<String> tooltip = stack.getTooltip(mc.player, ITooltipFlag.TooltipFlags.NORMAL);
                        
                        if (showStats.getValue()) {
                            mc.fontRenderer.drawStringWithShadow("Reforge Stats:", textX, textY - 12, 0xFFAAAAAA);
                        }
                        
                        boolean foundQuality = false;
                        String currentQuality = "";
                        boolean foundBaubleStat = false;
                        
                        for (String line : tooltip) {
                            String cleanLine = TextFormatting.getTextWithoutFormattingCodes(line);
                            if (cleanLine == null) continue;
                            cleanLine = cleanLine.trim();

                            // ----------------------------------------
                            // แบบที่ 1: ดึงข้อมูลสำหรับหน้า Quality Tools
                            // ----------------------------------------
                            if (isQualityGUI) {
                                if (cleanLine.startsWith("Quality:")) {
                                    foundQuality = true;
                                    currentQuality = cleanLine.substring(8).trim(); 
                                }

                                if (foundQuality) {
                                    if (cleanLine.startsWith("Quality:") || cleanLine.startsWith("When in ") || 
                                        cleanLine.startsWith("When on ") || cleanLine.startsWith("When off ") || 
                                        cleanLine.startsWith("+") || cleanLine.startsWith("-")) {
                                        
                                        if (showStats.getValue()) {
                                            mc.fontRenderer.drawStringWithShadow(line, textX, textY, -1);
                                            textY += mc.fontRenderer.FONT_HEIGHT + 2;
                                        }
                                    } else if (!cleanLine.isEmpty()) {
                                        break;
                                    }
                                }
                            } 
                            // ----------------------------------------
                            // แบบที่ 2: ดึงข้อมูลสำหรับหน้า Bountiful Baubles
                            // ----------------------------------------
                            else if (isBaubleGUI) {
                                
                                // เช็คเป้าหมายของ Auto Reforge
                                String[] bVals = targetBauble.getValue().getValues();
                                int vIdx = baubleValueIndex.getValue();
                                if (vIdx >= bVals.length) vIdx = 0;
                                
                                String expectedVal = "+" + bVals[vIdx];
                                String statName = targetBauble.getValue().getFullName().toLowerCase();
                                
                                boolean nameMatch = false;
                                if (statName.equals("heart")) {
                                    nameMatch = cleanLine.toLowerCase().contains("heart") || cleanLine.toLowerCase().contains("max health");
                                } else {
                                    nameMatch = cleanLine.toLowerCase().contains(statName);
                                }

                                // ถ้าเจอบรรทัดที่ตรงกับเป้าหมาย ให้สั่งหยุดตีบวก
                                if (cleanLine.contains(expectedVal) && nameMatch) {
                                    foundBaubleStat = true;
                                }

                                // วาดบรรทัด Stats ของ Bauble ลงบนหน้าจอ (บรรทัดที่มี + หรือ -)
                                if (cleanLine.contains("+") || cleanLine.contains("-")) {
                                    if (showStats.getValue()) {
                                        mc.fontRenderer.drawStringWithShadow(line, textX, textY, -1);
                                        textY += mc.fontRenderer.FONT_HEIGHT + 2;
                                    }
                                }
                            }
                        }

                        // ==========================================
                        // 3. Auto Reforge Logic
                        // ==========================================
                        if (autoReforge.getValue()) {
                            boolean shouldStop = false;

                            if (isQualityGUI) {
                                shouldStop = currentQuality.equalsIgnoreCase(targetQuality.getValue().name());
                            } else if (isBaubleGUI) {
                                shouldStop = foundBaubleStat;
                            }

                            if (!shouldStop && (System.currentTimeMillis() - lastReforgeTime) > delay.getValue()) {
                                
                                try {
                                    java.lang.reflect.Field buttonListField = null;
                                    try {
                                        buttonListField = net.minecraft.client.gui.GuiScreen.class.getDeclaredField("buttonList");
                                    } catch (NoSuchFieldException e) {
                                        buttonListField = net.minecraft.client.gui.GuiScreen.class.getDeclaredField("field_146292_n");
                                    }
                                    buttonListField.setAccessible(true);
                                    
                                    @SuppressWarnings("unchecked")
                                    List<net.minecraft.client.gui.GuiButton> buttons = (List<net.minecraft.client.gui.GuiButton>) buttonListField.get(gui);
                                    
                                    if (buttons != null) {
                                        for (net.minecraft.client.gui.GuiButton button : buttons) {
                                            if (button.id == 0) {
                                                java.lang.reflect.Method method = null;
                                                try {
                                                    method = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("actionPerformed", net.minecraft.client.gui.GuiButton.class);
                                                } catch (NoSuchMethodException e) {
                                                    method = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("func_146284_a", net.minecraft.client.gui.GuiButton.class);
                                                }
                                                method.setAccessible(true);
                                                method.invoke(gui, button);
                                                break;
                                            }
                                        }
                                    }
                                } catch (Exception e) {}
                                
                                lastReforgeTime = System.currentTimeMillis();
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onMouseClick(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!isEnabled() || mc.currentScreen == null) return;
        
        String guiName = mc.currentScreen.getClass().getSimpleName();
        boolean isQualityGUI = guiName.contains("Reforging");
        boolean isBaubleGUI = !isQualityGUI && guiName.toLowerCase().contains("reforge");
        
        if (mc.currentScreen instanceof GuiContainer && (isQualityGUI || isBaubleGUI)) {
            GuiContainer gui = (GuiContainer) mc.currentScreen;
            
            if (Mouse.getEventButtonState() && Mouse.getEventButton() == 0) {
                
                int mouseX = Mouse.getEventX() * gui.width / mc.displayWidth;
                int mouseY = gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1;
                
                int guiLeft = gui.getGuiLeft();
                int guiTop = gui.getGuiTop();

                int boxX = guiLeft - 105;
                int boxY = guiTop + 15;
                int boxWidth = 100;

                if (mouseX >= boxX && mouseX <= boxX + boxWidth) {
                    
                    // แถวที่ 1: เปิด/ปิด Auto Reforge
                    if (mouseY >= boxY && mouseY <= boxY + 17) {
                        autoReforge.setValue(!autoReforge.getValue());
                        mc.player.playSound(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.0f);
                    }
                    
                    // แถวที่ 2: เปลี่ยน Target (ตามหน้าต่างที่เปิดอยู่)
                    if (mouseY >= boxY + 18 && mouseY <= boxY + 32) {
                        if (isQualityGUI) {
                            TargetQuality current = targetQuality.getValue();
                            TargetQuality[] values = TargetQuality.values();
                            TargetQuality next = values[(current.ordinal() + 1) % values.length];
                            targetQuality.setValue(next);
                        } else if (isBaubleGUI) {
                            TargetBauble current = targetBauble.getValue();
                            TargetBauble[] values = TargetBauble.values();
                            TargetBauble next = values[(current.ordinal() + 1) % values.length];
                            targetBauble.setValue(next);
                            baubleValueIndex.setValue(0); // รีเซ็ต Value เมื่อเปลี่ยน Target
                        }
                        mc.player.playSound(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.0f);
                    }

                    // แถวที่ 3: เปลี่ยน Value (เฉพาะหน้า Bauble)
                    if (isBaubleGUI && mouseY >= boxY + 33 && mouseY <= boxY + 50) {
                        String[] currentValues = targetBauble.getValue().getValues();
                        int nextIndex = (baubleValueIndex.getValue() + 1) % currentValues.length;
                        baubleValueIndex.setValue(nextIndex);
                        mc.player.playSound(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.0f);
                    }
                }
            }
        }
    }

    public enum TargetQuality {
        LEGENDARY, MASTERFUL, UNDYING, ARCANE, PUNISHING
    }

    public enum TargetBauble {
        ATK_DMG("Attack Damage", new String[]{"2", "4", "6", "8"}),
        ATK_SPEED("Attack Speed", new String[]{"2", "4", "6", "8"}),
        ARMOR("Armor", new String[]{"1", "1.5", "2"}),
        TOUGHNESS("Armor Toughness", new String[]{"1"}),
        SPEED("Speed", new String[]{"1", "2", "3", "4"}),
        HEART("Heart", new String[]{"1/2", "1"});

        private final String fullName;
        private final String[] values;

        TargetBauble(String fullName, String[] values) {
            this.fullName = fullName;
            this.values = values;
        }

        public String getFullName() {
            return fullName;
        }

        public String[] getValues() {
            return values;
        }
    }
}