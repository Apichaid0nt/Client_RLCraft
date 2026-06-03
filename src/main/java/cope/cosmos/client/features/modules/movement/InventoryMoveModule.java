package cope.cosmos.client.features.modules.movement;

import cope.cosmos.asm.mixins.accessor.IEntityPlayerSP;
import cope.cosmos.client.events.input.KeyDownEvent;
import cope.cosmos.client.events.network.PacketEvent;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.play.client.CPacketClickWindow;
import net.minecraft.network.play.client.CPacketEntityAction;
import net.minecraft.network.play.client.CPacketEntityAction.Action;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;

public class InventoryMoveModule extends Module {
    public static InventoryMoveModule INSTANCE;

    public InventoryMoveModule() {
        super("InventoryMove", new String[] {"InvMove", "GuiMove"}, Category.MOVEMENT, "Allows you to move around while in GUIs");
        INSTANCE = this;
    }

    public static Setting<Boolean> strict = new Setting<>("Strict", false)
            .setDescription("Allows you to bypass strict NCP server");

    public static Setting<Float> arrowLook = new Setting<>("ArrowLook", 0.0F, 5.0F, 10.0F, 1)
            .setAlias("Arrow")
            .setDescription("The speed that the arrow keys should rotate you with");

    // ดึงคีย์บอร์ดที่จำเป็นมาเช็ค
    private final KeyBinding[] KEYS = new KeyBinding[] {
            mc.gameSettings.keyBindForward,
            mc.gameSettings.keyBindBack,
            mc.gameSettings.keyBindRight,
            mc.gameSettings.keyBindLeft,
            mc.gameSettings.keyBindSprint,
            mc.gameSettings.keyBindSneak,
            mc.gameSettings.keyBindJump
    };

    @Override
    public void onDisable() {
        super.onDisable();
        // คืนค่าปุ่มให้กลับเป็นเหมือนเดิมตอนปิดโมดูล
        for (KeyBinding binding : KEYS) {
            binding.setKeyConflictContext(KeyConflictContext.IN_GAME);
        }
    }

    @Override
    public void onUpdate() {
        if (isInScreen()) {
            // หลอกตัวเกมว่าปุ่มถูกกดอยู่
            for (KeyBinding binding : KEYS) {
                KeyBinding.setKeyBindState(binding.getKeyCode(), Keyboard.isKeyDown(binding.getKeyCode()));
                binding.setKeyConflictContext(ConflictContext.FAKE_CONTEXT);
            }

            // ระบบหมุนหน้าจอด้วยปุ่มลูกศร
            if (arrowLook.getValue() != 0) {
                if (Keyboard.isKeyDown(Keyboard.KEY_UP)) {
                    mc.player.rotationPitch -= arrowLook.getValue();
                } else if (Keyboard.isKeyDown(Keyboard.KEY_DOWN)) {
                    mc.player.rotationPitch += arrowLook.getValue();
                } else if (Keyboard.isKeyDown(Keyboard.KEY_RIGHT)) {
                    mc.player.rotationYaw += arrowLook.getValue();
                } else if (Keyboard.isKeyDown(Keyboard.KEY_LEFT)) {
                    mc.player.rotationYaw -= arrowLook.getValue();
                }
                mc.player.rotationPitch = MathHelper.clamp(mc.player.rotationPitch, -90, 90);
            }
        } else {
            for (KeyBinding binding : KEYS) {
                binding.setKeyConflictContext(KeyConflictContext.IN_GAME);
            }
        }
    }

    @SubscribeEvent
    public void onPacketSend(PacketEvent.PacketSendEvent event) {
        // แอบเช็คเพื่อหลบ Anti-Cheat (NCP) ตอนเปิดของในกล่อง
        if (event.getPacket() instanceof CPacketClickWindow) {
            if (strict.getValue()) {
                if (mc.player.isSneaking() || ((IEntityPlayerSP) (mc.player)).getServerSneakState()) {
                    mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, Action.STOP_SNEAKING));
                }
                if (mc.player.isSprinting() || ((IEntityPlayerSP) (mc.player)).getServerSprintState()) {
                    mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, Action.STOP_SPRINTING));
                }
            }
        }
    }

    @SubscribeEvent
    public void onKeyDown(KeyDownEvent event) {
        if (isInScreen()) {
            event.setCanceled(true);
        }
    }

    public boolean isInScreen() {
        return mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat || mc.currentScreen instanceof GuiEditSign || mc.currentScreen instanceof GuiRepair);
    }

    public enum ConflictContext implements IKeyConflictContext {
        FAKE_CONTEXT {
            @Override
            public boolean isActive() {
                return false;
            }
            @Override
            public boolean conflicts(IKeyConflictContext other) {
                return false;
            }
        }
    }
}