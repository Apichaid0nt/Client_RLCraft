package cope.cosmos.client.features.modules.combat;

import cope.cosmos.asm.mixins.accessor.IEntityLivingBase;
import cope.cosmos.client.events.entity.player.RotationUpdateEvent;
import cope.cosmos.client.events.network.PacketEvent;
import cope.cosmos.client.features.modules.Category;
import cope.cosmos.client.features.modules.Module;
import cope.cosmos.client.features.modules.exploits.SwingModule;
import cope.cosmos.client.features.setting.Setting;
import cope.cosmos.client.manager.managers.InventoryManager.Switch;
import cope.cosmos.client.manager.managers.SocialManager.Relationship;
import cope.cosmos.client.manager.managers.TickManager.TPS;
import cope.cosmos.util.combat.EnemyUtil;
import cope.cosmos.util.entity.EntityUtil;
import cope.cosmos.util.entity.InterpolationUtil;
import cope.cosmos.util.holder.Rotation;
import cope.cosmos.util.holder.Rotation.Rotate;
import cope.cosmos.util.math.Timer;
import cope.cosmos.util.math.Timer.Format;
import cope.cosmos.util.player.AngleUtil;
import cope.cosmos.util.player.InventoryUtil;
import cope.cosmos.util.player.PlayerUtil;
import cope.cosmos.util.render.RenderBuilder;
import cope.cosmos.util.render.RenderUtil;
import cope.cosmos.util.string.ColorUtil;
import cope.cosmos.util.string.StringFormatter;
import cope.cosmos.util.world.RaytraceUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.*;
import net.minecraft.network.play.client.*;
import net.minecraft.network.play.server.SPacketAnimation;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.TreeMap;

/**
 * @author linustouchtips
 * @since 10/05/2021
 * @code Dxn2
 * @since 2/06/2026
 */
public class AuraModule extends Module {
    public static AuraModule INSTANCE;

    public AuraModule() {
        super("KillAura", new String[] {"KillAura", "ForceField", "KA"}, Category.COMBAT, "Attacks nearby entities", () -> StringFormatter.formatEnum(target.getValue()));
        INSTANCE = this;
    }

    // **************************** Anticheat ****************************

    public static Setting<Rotate> rotate = new Setting<>("Rotation", Rotate.NONE)
            .setAlias("Rotate")
            .setDescription("Rotate to the current attack");

    public static Setting<Boolean> yawStep = new Setting<>("YawStep", false)
            .setDescription("Limits yaw rotations")
            .setVisible(() -> !rotate.getValue().equals(Rotate.NONE));

    public static Setting<Double> yawStepThreshold = new Setting<>("YawStepThreshold", 1.0, 180.0, 180.0, 0)
            .setDescription("Max angle to rotate in one tick")
            .setVisible(() -> !rotate.getValue().equals(Rotate.NONE) && yawStep.getValue());

    public static Setting<Boolean> stopSprint = new Setting<>("StopSprint", false)
            .setDescription("Stops sprinting and sneaking before attacking");

    public static Setting<Boolean> swing = new Setting<>("Swing", true)
            .setDescription("Swings the players hand when attacking");

    public static Setting<Raytrace> raytrace = new Setting<>("Raytrace", Raytrace.EYES)
            .setDescription("Trace vector");

    // **************************** general ****************************

    public static Setting<Boolean> attackDelay = new Setting<>("AttackDelay", true)
            .setAlias("HitDelay")
            .setDescription("Delays attacks according to minecraft hit delays for maximum damage per attack");

    public static Setting<Double> attackSpeed = new Setting<>("AttackSpeed", 1.0, 20.0, 20.0, 1)
            .setDescription("Speed to attack")
            .setVisible(() -> !attackDelay.getValue());

    public static Setting<Double> switchDelay = new Setting<>("SwitchDelay", 0.0, 0.0, 10.0, 1)
            .setDescription("Delay to pause after switching items");

    public static Setting<TPS> tps = new Setting<>("TPS", TPS.NONE)
            .setDescription("Server TPS factor");

    public static Setting<Double> range = new Setting<>("Range", 0.0, 5.0, 6.0, 1)
            .setDescription("Range to attack entities");

    public static Setting<Double> wallsRange = new Setting<>("WallsRange", 0.0, 3.5, 6.0, 1)
            .setDescription("Range to attack entities through walls")
            .setVisible(() -> !raytrace.getValue().equals(Raytrace.NONE));

    // **************************** weapon ****************************

    public static Setting<Weapon> weapon = new Setting<>("Weapon", Weapon.SWORD)
            .setDescription("Weapon to use for attacking");

    public static Setting<Boolean> weaponOnly = new Setting<>("OnlyWeapon", true)
            .setAlias("WeaponOnly")
            .setDescription("Only attack if holding weapon");

    public static Setting<Switch> autoSwitch = new Setting<>("Switch", Switch.NORMAL)
            .setAlias("AutoSwitch", "Swap", "AutoSwap")
            .setDescription("Mode for switching to weapon");

    public static Setting<Boolean> autoBlock = new Setting<>("AutoBlock", false)
            .setAlias("Block", "AutoShield")
            .setDescription("Automatically blocks with a shield");

    // **************************** targeting ****************************

    public static Setting<Target> target = new Setting<>("Target", Target.CLOSEST)
            .setDescription("Priority for searching target");

    public static Setting<Boolean> targetPlayers = new Setting<>("TargetPlayers", true)
            .setDescription("Target players");

    public static Setting<Boolean> targetPassives = new Setting<>("TargetPassives", false)
            .setDescription("Target passives");

    public static Setting<Boolean> targetNeutrals = new Setting<>("TargetNeutrals", false)
            .setDescription("Target neutrals");

    public static Setting<Boolean> targetHostiles = new Setting<>("TargetHostiles", false)
            .setDescription("Target hostiles");

    // **************************** render ****************************

    public static Setting<Boolean> render = new Setting<>("Render", true)
            .setDescription("Render a visual over the target");

    // **************************** targets ****************************

    private Entity attackTarget;
    private final Timer attackTimer = new Timer();
    private final Timer switchTimer = new Timer();
    private final Timer autoSwitchTimer = new Timer();
    private Vec3d angleVector;
    private Rotation rotateAngles;
    private int rotateTicks;

    @Override
    public void onUpdate() {

        if (AutoCrystalModule.INSTANCE.isActive()) {
            return;
        }

        attackTarget = getTarget();

        // [CUSTOM] ปล่อยเมาส์ถ้าไม่มีเป้าหมาย หรือปิดเป้าเล็ง Nunchaku
        if (attackTarget == null && weapon.getValue() == Weapon.NUNCHAKU) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindAttack.getKeyCode(), false);
        }

        if (rotateTicks <= 0) {
            if (attackTarget != null) {
                boolean delayed;

                // [CUSTOM] Nunchaku ไม่มีดีเลย์
                if (isHoldingWeapon() && weapon.getValue() == Weapon.NUNCHAKU) {
                    delayed = true;
                }
                else if (attackDelay.getValue()) {
                    float adjustTicks = 20 - getCosmos().getTickManager().getTPS(tps.getValue());
                    float cooldown = mc.player.getCooledAttackStrength(adjustTicks);
                    long swapDelay = switchDelay.getValue().longValue() * 25L;
                    delayed = cooldown >= 1 && switchTimer.passedTime(swapDelay, Format.MILLISECONDS);
                }
                else {
                    long attackDelay = (long) ((attackSpeed.getMax() - attackSpeed.getValue()) * 50);
                    long swapDelay = switchDelay.getValue().longValue() * 25L;
                    delayed = attackTimer.passedTime(attackDelay, Format.MILLISECONDS) && switchTimer.passedTime(swapDelay, Format.MILLISECONDS);
                }

                if (delayed) {
                    // [CUSTOM] ปรับจุดเล็งให้อยู่ที่ "กลางลำตัว" แทนที่จะเป็น "เท้า" 
                    // เพื่อให้เป้าเล็ง (Crosshair) ชี้โดนกล่อง Hitbox มอนสเตอร์แบบแม่นยำ
                    angleVector = attackTarget.getPositionVector().addVector(0, attackTarget.height / 2.0f, 0);

                    if (attackTarget(attackTarget)) {
                        attackTimer.resetTime();
                    }
                }
            }
        } else {
            rotateTicks--;
        }
    }

    @Override
    public void onRender3D() {
        if (render.getValue()) {
            if (isActive()) {
                RenderUtil.drawCircle(new RenderBuilder()
                        .setup()
                        .line(1.5F)
                        .depth(true)
                        .blend()
                        .texture(), InterpolationUtil.getInterpolatedPosition(attackTarget, 1), attackTarget.width, attackTarget.height * (0.5 * (Math.sin((mc.player.ticksExisted * 3.5) * (Math.PI / 180)) + 1)), ColorUtil.getPrimaryColor());
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();

        attackTarget = null;
        angleVector = null;
        rotateAngles = null;

        net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindAttack.getKeyCode(), false);
    }

    @Override
    public boolean isActive() {
        return isEnabled() && attackTarget != null && (isHoldingWeapon() || !weaponOnly.getValue()) && !AutoCrystalModule.INSTANCE.isActive();
    }

    @SubscribeEvent
    public void onPacketSend(PacketEvent.PacketSendEvent event) {
        if (event.getPacket() instanceof CPacketHeldItemChange) {
            switchTimer.resetTime();
            autoSwitchTimer.resetTime();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRotationUpdate(RotationUpdateEvent event) {

        // [CUSTOM] เช็คว่าถือ Nunchaku อยู่หรือเปล่า เพื่อบังคับเล็งแบบ Aimbot
        boolean forceNunchakuAim = isHoldingWeapon() && weapon.getValue() == Weapon.NUNCHAKU;

        // ถ้ายอมให้หมุนตัว หรือ ถือ Nunchaku อยู่ (Nunchaku บังคับหมุนตัวเสมอ)
        if (!rotate.getValue().equals(Rotate.NONE) || forceNunchakuAim) {

            if (isActive()) {
                if (angleVector != null) {
                    event.setCanceled(true);
                    rotateAngles = AngleUtil.calculateAngles(angleVector);

                    if (yawStep.getValue()) {
                        Rotation serverRotation = getCosmos().getRotationManager().getServerRotation();
                        float yaw = MathHelper.wrapDegrees(serverRotation.getYaw());
                        float angleDifference = rotateAngles.getYaw() - yaw;

                        if (Math.abs(angleDifference) > 180) {
                            float adjust = angleDifference > 0 ? -360 : 360;
                            angleDifference += adjust;
                        }

                        if (Math.abs(angleDifference) > yawStepThreshold.getValue()) {
                            int rotationDirection = angleDifference > 0 ? 1 : -1;
                            yaw += yawStepThreshold.getValue() * rotationDirection;
                            rotateAngles = new Rotation(yaw, rotateAngles.getPitch());

                            // [CUSTOM] บังคับเป้าหน้าจอ (Client Rotation) ให้หันตาม ถือ Nunchaku อยู่
                            if (rotate.getValue().equals(Rotate.CLIENT) || forceNunchakuAim) {
                                mc.player.rotationYaw = rotateAngles.getYaw();
                                mc.player.rotationYawHead = rotateAngles.getYaw();
                                mc.player.rotationPitch = rotateAngles.getPitch();
                            }

                            getCosmos().getRotationManager().setRotation(rotateAngles);
                            rotateTicks++;
                        } else {
                            if (rotate.getValue().equals(Rotate.CLIENT) || forceNunchakuAim) {
                                mc.player.rotationYaw = rotateAngles.getYaw();
                                mc.player.rotationYawHead = rotateAngles.getYaw();
                                mc.player.rotationPitch = rotateAngles.getPitch();
                            }

                            getCosmos().getRotationManager().setRotation(rotateAngles);
                        }
                    } else {
                        // [CUSTOM] หมุนตัวแบบ Instant (ทันที) บังคับให้เป้าหน้าจอหันตามเป้าหมาย
                        if (rotate.getValue().equals(Rotate.CLIENT) || forceNunchakuAim) {
                            mc.player.rotationYaw = rotateAngles.getYaw();
                            mc.player.rotationYawHead = rotateAngles.getYaw();
                            mc.player.rotationPitch = rotateAngles.getPitch();
                        }

                        getCosmos().getRotationManager().setRotation(rotateAngles);
                    }
                }
            }
        }
    }

    public Entity getTarget() {
        TreeMap<Double, Entity> validTargets = new TreeMap<>();

        for (Entity entity : new ArrayList<>(mc.world.loadedEntityList)) {
            if (entity == null || entity.equals(mc.player) || entity.getEntityId() < 0 || EnemyUtil.isDead(entity) || getCosmos().getSocialManager().getSocial(entity.getName()).equals(Relationship.FRIEND)) {
                continue;
            }

            if (entity instanceof EntityEnderCrystal) {
                continue;
            }

            if (entity.isBeingRidden() && entity.getPassengers().contains(mc.player)) {
                continue;
            }

            if (entity instanceof EntityPlayer && !targetPlayers.getValue() || EntityUtil.isPassiveMob(entity) && !targetPassives.getValue() || EntityUtil.isNeutralMob(entity) && !targetNeutrals.getValue() || EntityUtil.isHostileMob(entity) && !targetHostiles.getValue()) {
                continue;
            }

            double entityRange = mc.player.getDistance(entity);

            if (entityRange > range.getValue()) {
                continue;
            }

            boolean isNotVisible = RaytraceUtil.isNotVisible(entity, raytrace.getValue().getModifier(entity));

            if (isNotVisible) {
                if (entityRange > wallsRange.getValue()) {
                    continue;
                }
            }

            validTargets.put(target.getValue().getModifier(entity), entity);
        }

        if (!validTargets.isEmpty()) {
            Entity bestTarget = validTargets.lastEntry().getValue();
            if (!EnemyUtil.isDead(bestTarget)){
                return bestTarget;
            }
        }

        return null;
    }

    public boolean attackTarget(Entity in) {
        if (in == null || in.isDead) {
            return false;
        }

        if (PlayerUtil.isEating() || PlayerUtil.isMending() || PlayerUtil.isMining()) {
            autoSwitchTimer.resetTime();
        }

        if (!isHoldingWeapon()) {
            if (autoSwitchTimer.passedTime(500, Format.MILLISECONDS)) {
                getCosmos().getInventoryManager().switchToItem(weapon.getValue().getItem(), autoSwitch.getValue());
            }
        }

        if (weaponOnly.getValue()) {
            if (!isHoldingWeapon()) {
                return false;
            }
        }

        boolean shieldState = false;

        if (autoBlock.getValue()) {
            shieldState = mc.player.getHeldItemOffhand().getItem() instanceof ItemShield && mc.player.isActiveItemStackBlocking();
            if (shieldState) {
                mc.player.connection.sendPacket(new CPacketPlayerDigging(CPacketPlayerDigging.Action.RELEASE_USE_ITEM, new BlockPos(mc.player), EnumFacing.getFacingFromVector((float) mc.player.posX, (float) mc.player.posY, (float) mc.player.posZ)));
            }
        }

        // [CUSTOM] Nunchaku กดคลิกซ้ายค้างไว้ 
        // (เนื่องจากด้านบนเราทำ Aimbot ให้แล้ว เป้าหน้าจอเราจะตรงเป๊ะ และตีโดนแน่นอน)
        if (weapon.getValue() == Weapon.NUNCHAKU) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindAttack.getKeyCode(), true);
            return true;
        }

        boolean sprintState = false;

        if (stopSprint.getValue()) {
            sprintState = mc.player.isSprinting();
            if (sprintState) {
                mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SPRINTING));
                mc.player.setSprinting(false);
            }
        }

        mc.player.connection.sendPacket(new CPacketUseEntity(in));
        mc.player.resetCooldown();

        if (swing.getValue()) {
            ItemStack stack = mc.player.getHeldItem(EnumHand.MAIN_HAND);
            if (!stack.isEmpty()) {
                if (!stack.getItem().onEntitySwing(mc.player, stack)) {
                    if (!mc.player.isSwingInProgress || mc.player.swingProgressInt >= ((IEntityLivingBase) mc.player).hookGetArmSwingAnimationEnd() / 2 || mc.player.swingProgressInt < 0) {
                        mc.player.swingProgressInt = -1;
                        mc.player.isSwingInProgress = true;
                        mc.player.swingingHand = SwingModule.INSTANCE.isEnabled() ? SwingModule.INSTANCE.getHand() : EnumHand.MAIN_HAND;

                        if (mc.player.world instanceof WorldServer) {
                            ((WorldServer) mc.player.world).getEntityTracker().sendToTracking(mc.player, new SPacketAnimation(mc.player, 0));
                        }
                    }
                }
            }
        }

        mc.player.connection.sendPacket(new CPacketAnimation(EnumHand.MAIN_HAND));

        if (shieldState && isHoldingWeapon()) {
            mc.playerController.processRightClick(mc.player, mc.world, EnumHand.OFF_HAND);
        }

        if (sprintState) {
            mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_SPRINTING));
            mc.player.setSprinting(true);
        }

        return true;
    }

    public boolean isHoldingWeapon() {
        if (weapon.getValue() == Weapon.NUNCHAKU) {
            ItemStack stack = mc.player.getHeldItemMainhand();
            return !stack.isEmpty() && stack.getItem().getRegistryName() != null && stack.getItem().getRegistryName().getResourcePath().toLowerCase().contains("nunchaku");
        }

        Class<? extends Item> weaponItem = weapon.getValue().getItem();
        return InventoryUtil.isHolding(weaponItem);
    }

    public enum Raytrace {
        EYES((in) -> (double) in.getEyeHeight()),
        TORSO((in) -> in.height / 2D),
        FEET((in) -> 0),
        NONE(null);

        private final EntityModifier modifier;

        Raytrace(EntityModifier modifier) {
            this.modifier = modifier;
        }

        public double getModifier(Entity in) {
            return modifier == null ? -1000 : modifier.modify(in);
        }
    }

    public enum Target {
        CLOSEST((in) -> -mc.player.getDistance(in)),
        LOWEST_HEALTH((in) -> -EnemyUtil.getHealth(in)),
        LOWEST_ARMOR((in) -> -EnemyUtil.getArmor(in));

        private final EntityModifier modifier;

        Target(EntityModifier modifier) {
            this.modifier = modifier;
        }

        public double getModifier(Entity in) {
            return modifier == null ? -1000 : modifier.modify(in);
        }
    }

    @FunctionalInterface
    public interface EntityModifier {
        double modify(Entity in);
    }

    public enum Weapon {
        SWORD(ItemSword.class),
        AXE(ItemAxe.class),
        PICKAXE(ItemPickaxe.class),
        NUNCHAKU(Item.class);

        private final Class<? extends Item> item;

        Weapon(Class<? extends Item> item) {
            this.item = item;
        }

        public Class<? extends Item> getItem() {
            return item;
        }
    }
}