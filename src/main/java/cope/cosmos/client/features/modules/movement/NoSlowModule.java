package cope.cosmos.client.features.modules.movement;

import cope.cosmos.asm.mixins.accessor.ICPacketPlayer;
import cope.cosmos.client.events.block.SlimeEvent;
import cope.cosmos.client.events.block.SoulSandEvent;
import cope.cosmos.client.events.entity.player.interact.EntityUseItemEvent;
import cope.cosmos.client.events.entity.player.interact.ItemInputUpdateEvent;
import cope.cosmos.client.events.network.PacketEvent;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.setting.Setting;
import cope.cosmos.util.math.Timer;
import cope.cosmos.util.math.Timer.Format;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.CPacketEntityAction;
import net.minecraft.network.play.client.CPacketEntityAction.Action;
import net.minecraft.network.play.client.CPacketHeldItemChange;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * @author linustouchtips, aesthetical
 * @since 07/21/2021
 */
public class NoSlowModule extends Module {
    public static NoSlowModule INSTANCE;

    public NoSlowModule() {
        super("NoSlow", new String[] {"NoSlowDown"}, Category.MOVEMENT, "Removes various slowdown effects");
        INSTANCE = this;
    }

    // **************************** anticheat ****************************

    public static Setting<Boolean> strict = new Setting<>("Strict", false)
            .setDescription("Allows you to bypass strict NCP server");

    public static Setting<Boolean> airStrict = new Setting<>("AirStrict", false)
            .setDescription("Allows you to bypass strict NCP servers while in the air");

    public static Setting<Boolean> groundStrict = new Setting<>("GroundStrict", false)
            .setDescription("Allows you to bypass strict NCP servers while on the ground");


    // **************************** slowdowns ****************************

    public static Setting<Boolean> items = new Setting<>("Items", true)
            .setDescription("Removes the slowdown effect while using items");

    public static Setting<Boolean> soulsand = new Setting<>("SoulSand", false)
            .setDescription("Removes the slowdown effect when walking on soulsand");

    public static Setting<Boolean> slime = new Setting<>("Slime", false)
            .setDescription("Removes the slowdown effect when walking on slime");

    public static Setting<Boolean> ice = new Setting<>("Ice", true)
            .setDescription("Removes the slipperiness effect when walking on ice");

    // serverside sneaking
    private boolean isSneaking = false;

    // timer for ticks to stay on the ground
    private final Timer groundTimer = new Timer();


    @Override
    public void onEnable() {
        super.onEnable();

        // set the slipperiness of ice to the normal block value
        if (ice.getValue()) {
            Blocks.ICE.setDefaultSlipperiness(0.6F);
            Blocks.PACKED_ICE.setDefaultSlipperiness(0.6F);
            Blocks.FROSTED_ICE.setDefaultSlipperiness(0.6F);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();

        // update our sneak state
        if (isSneaking && airStrict.getValue()) {
            mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SNEAKING));
        }

        isSneaking = false;

        // reset ice slipperiness to default value
        if (ice.getValue()) {
            Blocks.ICE.setDefaultSlipperiness(0.98F);
            Blocks.FROSTED_ICE.setDefaultSlipperiness(0.98F);
            Blocks.PACKED_ICE.setDefaultSlipperiness(0.98F);
        }
    }

    @Override
    public void onUpdate() {

        // update our sneak state
        if (isSneaking && airStrict.getValue() && !mc.player.isHandActive()) {
            isSneaking = false;

            if (mc.getConnection() != null) {
                mc.getConnection().getNetworkManager().sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SNEAKING));
            }
        }
    }

    @SubscribeEvent
    public void onPacketSend(PacketEvent.PacketSendEvent event) {

        // packet for ticks
        if (event.getPacket() instanceof CPacketPlayer) {

            // check if we are moving
            if (((ICPacketPlayer) event.getPacket()).isMoving()) {

                // check if we are slowed down
                if (isSlowed()) {

                    // Updated NCP bypass
                    if (strict.getValue()) {
                        mc.player.connection.sendPacket(new CPacketHeldItemChange(mc.player.inventory.currentItem));
                    }

                    // Updated NCP bypass, specifically strict configurations
                    if (groundStrict.getValue() && ((CPacketPlayer) event.getPacket()).isOnGround()) {
                        if (groundTimer.passedTime(2, Format.TICKS)) {
                            ((ICPacketPlayer) event.getPacket()).setY(((CPacketPlayer) event.getPacket()).getY(mc.player.posY) + 0.05);
                            groundTimer.resetTime();
                        }

                        // force ground
                        ((ICPacketPlayer) event.getPacket()).setOnGround(false);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onItemInputUpdate(ItemInputUpdateEvent event) {

        // remove vanilla slowdown effect
        if (isSlowed()) {
            event.getMovementInput().moveForward *= 5;
            event.getMovementInput().moveStrafe *= 5;
        }
    }

    @SubscribeEvent
    public void onUseItem(EntityUseItemEvent event) {
        if (nullCheck()) {

            // send sneaking packet when we use an item
            if (isSlowed() && airStrict.getValue() && !isSneaking) {
                isSneaking = true;

                if (mc.getConnection() != null) {
                    mc.getConnection().getNetworkManager().sendPacket(new CPacketEntityAction(mc.player, Action.START_SNEAKING));
                }
            }
        }
    }

    @SubscribeEvent
    public void onSoulSand(SoulSandEvent event) {

        // remove soul sand slowdown effect
        if (soulsand.getValue()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onSlime(SlimeEvent event) {

        // remove soul slime effect
        if (slime.getValue()) {
            event.setCanceled(true);
        }
    }

    /**
     * Checks if the player is slowed
     * @return Whether the player is slowed
     */
    private boolean isSlowed() {
        return (mc.player.isHandActive() && items.getValue()) && !mc.player.isRiding() && !mc.player.isElytraFlying();
    }
}