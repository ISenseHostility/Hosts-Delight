package hostsdelight.guest;

import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.entity.SeatEntity;
import hostsdelight.mixin.PhantomAccessor;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Everything a guest does from hearing the bell to going home. Which part they are at lives in {@link GuestState}. */
public class AttendDinnerGoal extends Goal {
    /** How long a guest whose dinner ended early, but politely, leaves people alone. */
    static final int POLITE_CALM_TICKS = 1200;
    /** How long a guest who ate leaves people alone, and stays too full for another dinner. */
    static final int FED_CALM_TICKS = 6000;

    private static final ResourceLocation RANGE_MODIFIER = HostsDelight.id("invited");
    private static final int ARRIVAL_TIMEOUT = 1800;
    private static final int LOOK_AT_PLATES_AT = 20;
    private static final int FIRST_BITE_AT = 40;
    private static final int EAT_TICKS = 60;
    private static final int HUNGRY_LIMIT = 100;
    private static final int LEAVE_TICKS = 300;
    private static final int LEAVE_AT_DAWN_TICKS = 40;
    private static final int FLY_OFF_TICKS = 60;
    private static final int SHOT_INTERVAL = 25;
    private static final int TEND_RADIUS = 12;
    private static final int TEND_INTERVAL = 100;
    private static final int TEND_GIVE_UP = 300;

    private final Mob mob;
    private final GuestType type;
    private GuestState.Phase lastPhase = GuestState.Phase.IDLE;
    private int ticks;
    private int eaten;
    private int hungry;
    @Nullable
    private BlockPos crop;
    private int cropTicks;
    private int restTicks;

    public AttendDinnerGoal(Mob mob, GuestType type) {
        this.mob = mob;
        this.type = type;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return GuestState.of(mob).isActive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        lastPhase = GuestState.Phase.IDLE;
    }

    @Override
    public void tick() {
        GuestState state = GuestState.of(mob);
        if (state.phase() != lastPhase) {
            lastPhase = state.phase();
            ticks = 0;
            eaten = 0;
            hungry = 0;
            crop = null;
            restTicks = 0;
        }
        ticks++;
        if (mob instanceof EnderMan enderman && enderman.isCreepy()) {
            // Someone looked at it. It still opens its mouth when the truce holds it back, so close it again.
            enderman.setTarget(null);
        }
        if (mob instanceof Phantom phantom) {
            holdStill(phantom);
        }
        switch (state.phase()) {
            case INVITED -> walkToChair(state);
            case SEATED -> dine(state);
            case LEAVING -> leave(state);
            case TENDING -> tendCrops(state);
            default -> {
            }
        }
    }

    // ---- Arriving ----

    /** Lets the mob plan a longer walk than usual, then checks that it can get to the chair. */
    static boolean canReach(Mob mob, BlockPos chair) {
        if (mob instanceof Phantom) {
            return true; // It only picks chairs under open sky, and flies.
        }
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            range.addOrUpdateTransientModifier(new AttributeModifier(RANGE_MODIFIER, HostsConfig.INVITE_RANGE.get() * 1.5, AttributeModifier.Operation.ADD_VALUE));
        }
        mob.getNavigation().setMaxVisitedNodesMultiplier(6.0F);
        Path path = mob.getNavigation().createPath(chair, 2);
        if (path != null && path.canReach()) {
            return true;
        }
        forgetWay(mob);
        return false;
    }

    private static void forgetWay(Mob mob) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            range.removeModifier(RANGE_MODIFIER);
        }
        mob.getNavigation().resetMaxVisitedNodesMultiplier();
    }

    private void walkToChair(GuestState state) {
        Dinner dinner = Dinners.at(mob.level(), state.candles());
        BlockPos chair = state.chair();
        if (dinner == null || ticks > ARRIVAL_TIMEOUT || !(mob.level().getBlockState(chair).getBlock() instanceof DiningChairBlock)
                || SeatEntity.isTaken(mob.level(), chair)) {
            if (dinner != null) {
                dinner.goodbye(mob);
            }
            release(mob, POLITE_CALM_TICKS);
            return;
        }
        dinner.checkIn(mob, chair);

        Vec3 seat = Vec3.atBottomCenterOf(chair);
        double distance = mob.position().distanceTo(seat);
        if (distance < 1.6 || distance < 2.5 && mob.getNavigation().isDone()) {
            if (SeatEntity.sit(mob.level(), chair, mob)) {
                forgetWay(mob);
                mob.getNavigation().stop();
                state.with(GuestState.Phase.SEATED).applyTo(mob);
                dinner.satDown();
            }
            return;
        }
        if (mob instanceof Phantom phantom) {
            boolean overhead = phantom.position().subtract(seat).horizontalDistance() < 4.0;
            flyTowards(phantom, seat.add(0.0, overhead ? 1.0 : 7.0, 0.0));
            return;
        }
        mob.getLookControl().setLookAt(seat.x, seat.y + 1.0, seat.z);
        if (ticks % 20 == 1 && (mob.getNavigation().isDone() || ticks % 100 == 1)) {
            if (ticks == 1) {
                canReach(mob, chair);
            }
            mob.getNavigation().moveTo(mob.getNavigation().createPath(chair, distance < 4.0 ? 1 : 2), 1.2);
        }
    }

    /** Phantoms are steered by a point they chase, not by a path. Pointing it at the phantom itself switches that off. */
    private static void holdStill(Phantom phantom) {
        ((PhantomAccessor) phantom).hostsdelight$setMoveTargetPoint(phantom.position());
    }

    private static void flyTowards(Phantom phantom, Vec3 goal) {
        Vec3 way = goal.subtract(phantom.position());
        Vec3 step = way.normalize().scale(Math.min(0.7, way.length() * 0.3));
        phantom.setDeltaMovement(phantom.getDeltaMovement().lerp(step, 0.3));
        if (way.horizontalDistance() > 0.5) {
            float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            phantom.setYRot(Mth.approachDegrees(phantom.getYRot(), yaw, 10.0F));
            phantom.setYBodyRot(phantom.getYRot());
        }
        phantom.setXRot((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    // ---- At the table ----

    private void dine(GuestState state) {
        Dinner dinner = Dinners.at(mob.level(), state.candles());
        if (dinner == null) {
            // After a reload the mob can wake up a moment before its candelabra does.
            if (ticks > 40) {
                release(mob, POLITE_CALM_TICKS);
            }
            return;
        }
        SupperTableBlockEntity table = Dinner.tableAt(mob.level(), state.chair());
        if (!(mob.getVehicle() instanceof SeatEntity) || table == null) {
            dinner.goodbye(mob);
            release(mob, POLITE_CALM_TICKS);
            return;
        }
        dinner.checkIn(mob, state.chair());
        faceTable(state.chair());

        if (ticks == LOOK_AT_PLATES_AT) {
            dinner.maybeQuarrel(mob);
        }
        if (dinner.isQuarrelling(mob)) {
            quarrel(dinner.rivalOf(mob));
            return;
        }
        if (ticks >= LOOK_AT_PLATES_AT && ticks % 10 == 0) {
            ItemStack insult = dinner.findHatedDish(type);
            if (!insult.isEmpty()) {
                Guestbooks.addInsult(dinner, type, insult);
                dinner.end(EndReason.INSULTED, null, mob.getDisplayName(), insult.getHoverName());
                return;
            }
        }
        if (!type.likes(table.getDish())) {
            eaten = 0;
            if (++hungry > HUNGRY_LIMIT) {
                dinner.end(EndReason.NO_FOOD, null, mob.getDisplayName());
            }
            return;
        }
        hungry = 0;
        if (ticks >= FIRST_BITE_AT) {
            takeBite(table);
            if (++eaten >= EAT_TICKS) {
                finishMeal(state, dinner, table);
            }
        }
    }

    private void faceTable(BlockPos chair) {
        float yaw = mob.level().getBlockState(chair).getValue(DiningChairBlock.FACING).toYRot();
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        Vec3 plate = Vec3.atCenterOf(chair.relative(mob.level().getBlockState(chair).getValue(DiningChairBlock.FACING)));
        mob.getLookControl().setLookAt(plate.x, plate.y + 0.6, plate.z);
    }

    private void takeBite(SupperTableBlockEntity table) {
        if (eaten % 8 == 0 && mob.level() instanceof ServerLevel level) {
            Vec3 plate = Vec3.atBottomCenterOf(table.getBlockPos().above()).add(0.0, 0.15, 0.0);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, table.getDish().copy()), plate.x, plate.y, plate.z, 5, 0.1, 0.05, 0.1, 0.05);
            mob.swing(InteractionHand.MAIN_HAND);
            mob.playSound(table.getDish().getEatingSound(), 0.6F, 0.8F + mob.getRandom().nextFloat() * 0.3F);
        }
    }

    private void finishMeal(GuestState state, Dinner dinner, SupperTableBlockEntity table) {
        ServerLevel level = dinner.level();
        ItemStack dish = table.takeDish();
        boolean hasCrops = type == GuestType.ZOMBIE && findCrop(state.candles()) != null;

        Guestbooks.addMeal(dinner, mob, dish);
        List<ItemStack> leaving = new ArrayList<>(Gifts.from(dinner, mob, type, dish, hasCrops));
        ItemStack container = Gifts.emptyContainer(dish);
        if (!container.isEmpty()) {
            leaving.add(container);
        }
        if (!leaving.isEmpty()) {
            table.leaveGift(leaving.remove(0));
        }
        for (ItemStack extra : leaving) {
            Block.popResourceFromFace(level, table.getBlockPos(), net.minecraft.core.Direction.UP, extra);
        }

        mob.playSound(SoundEvents.PLAYER_BURP, 0.8F, 0.6F);
        level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
        dinner.goodbye(mob);
        mob.stopRiding();
        state.with(hasCrops ? GuestState.Phase.TENDING : GuestState.Phase.LEAVING).applyTo(mob);
    }

    private void quarrel(@Nullable LivingEntity rival) {
        if (rival == null) {
            return;
        }
        mob.getLookControl().setLookAt(rival);
        if (ticks % SHOT_INTERVAL == 0) {
            Vec3 aim = rival.getBoundingBox().getCenter().subtract(mob.getEyePosition());
            Arrow arrow = new Arrow(mob.level(), mob, new ItemStack(Items.ARROW), null);
            arrow.setBaseDamage(4.0);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.shoot(aim.x, aim.y, aim.z, 1.6F, 0.0F);
            mob.swing(InteractionHand.MAIN_HAND);
            mob.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (mob.getRandom().nextFloat() * 0.4F + 0.8F));
            mob.level().addFreshEntity(arrow);
        }
    }

    // ---- Going home ----

    private void leave(GuestState state) {
        Vec3 table = Vec3.atCenterOf(state.candles());
        if (mob instanceof Phantom phantom && ticks <= FLY_OFF_TICKS) {
            flyTowards(phantom, table.add(0.0, 30.0, 0.0));
            return;
        }
        // Regulars are off before the sun can hurt them.
        int patience = mob.level().isDay() ? LEAVE_AT_DAWN_TICKS : LEAVE_TICKS;
        if (mob instanceof Phantom || ticks > patience || !mob.position().closerThan(table, HostsConfig.TRUCE_RADIUS.get() + 8)) {
            release(mob, FED_CALM_TICKS);
        } else if (mob instanceof PathfinderMob walker && mob.getNavigation().isDone() && ticks % 10 == 1) {
            Vec3 away = DefaultRandomPos.getPosAway(walker, 16, 7, table);
            if (away != null) {
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.0);
            }
        }
    }

    private void tendCrops(GuestState state) {
        if (!mob.level().isNight()) {
            release(mob, FED_CALM_TICKS);
            return;
        }
        if (restTicks > 0) {
            restTicks--;
            return;
        }
        if (crop == null || !isGrowing(mob.level().getBlockState(crop), crop)) {
            crop = findCrop(state.candles());
            cropTicks = 0;
            if (crop == null) {
                state.with(GuestState.Phase.LEAVING).applyTo(mob);
                return;
            }
        }
        mob.getLookControl().setLookAt(Vec3.atCenterOf(crop));
        if (mob.position().distanceTo(Vec3.atBottomCenterOf(crop)) < 1.8) {
            grow((ServerLevel) mob.level(), crop);
            mob.swing(InteractionHand.MAIN_HAND);
            crop = null;
            restTicks = Guestbooks.isRegular(mob) ? TEND_INTERVAL / 2 : TEND_INTERVAL;
        } else if (++cropTicks > TEND_GIVE_UP) {
            crop = null;
            restTicks = TEND_INTERVAL;
        } else if (cropTicks % 20 == 1) {
            mob.getNavigation().moveTo(mob.getNavigation().createPath(crop, 1), 1.0);
        }
    }

    @Nullable
    private BlockPos findCrop(BlockPos center) {
        List<BlockPos> crops = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-TEND_RADIUS, -4, -TEND_RADIUS), center.offset(TEND_RADIUS, 4, TEND_RADIUS))) {
            if (isGrowing(mob.level().getBlockState(pos), pos)) {
                crops.add(pos.immutable());
            }
        }
        return crops.isEmpty() ? null : crops.get(mob.getRandom().nextInt(crops.size()));
    }

    private boolean isGrowing(BlockState state, BlockPos pos) {
        if (!state.is(BlockTags.CROPS)) {
            return false;
        }
        if (state.getBlock() instanceof CropBlock block) {
            return !block.isMaxAge(state);
        }
        return state.getBlock() instanceof BonemealableBlock block && block.isValidBonemealTarget(mob.level(), pos, state);
    }

    private static void grow(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CropBlock block) {
            level.setBlock(pos, block.getStateForAge(block.getAge(state) + 1), Block.UPDATE_CLIENTS);
        } else if (state.getBlock() instanceof BonemealableBlock block) {
            block.performBonemeal(level, level.random, pos, state);
        }
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 5);
    }

    /** Has a guest get up and walk off, whatever it was doing. */
    static void walkHome(Mob mob) {
        if (mob.getVehicle() instanceof SeatEntity) {
            mob.stopRiding();
        }
        GuestState.of(mob).with(GuestState.Phase.LEAVING).applyTo(mob);
    }

    /**
     * Ends a mob's evening and gives it its old life back, after leaving people alone for {@code calmTicks}.
     * Regulars slip away into the night instead, and come back when the bell calls them. A name tag makes them stay.
     */
    static void release(Mob mob, int calmTicks) {
        if (mob.getVehicle() instanceof SeatEntity) {
            mob.stopRiding();
        }
        forgetWay(mob);
        mob.getNavigation().stop();
        (calmTicks > 0 ? GuestState.calm(mob.level().getGameTime() + calmTicks) : GuestState.NONE).applyTo(mob);
        if (calmTicks > 0 && mob.level() instanceof ServerLevel level && !mob.isPersistenceRequired() && Guestbooks.isRegular(mob)) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY(0.5), mob.getZ(), 12, 0.3, 0.5, 0.3, 0.01);
            mob.discard();
        }
    }
}
