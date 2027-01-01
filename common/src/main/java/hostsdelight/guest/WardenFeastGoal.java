package hostsdelight.guest;

import hostsdelight.HostsDelight;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.compat.Sounds;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.AngerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Table manners for a Warden. Wardens think with a brain rather than with goals, so for as long as this goal is in
 * charge {@code WardenMixin} keeps that brain quiet. It is too big for a chair and eats standing up.
 */
public class WardenFeastGoal extends Goal {
    private static final ResourceKey<LootTable> GIFT = ResourceKey.create(Registries.LOOT_TABLE, HostsDelight.id("gifts/warden"));
    private static final double REACH = 3.0;
    /** It leans further over when someone is standing in its way, and does not let go of a plate when nudged. */
    private static final double LONG_REACH = 4.5;
    private static final int LEAN_OVER_AFTER = 60;
    private static final int EAT_TICKS = 40;
    /** How long it tries to get to one plate before it settles for the others. */
    private static final int WALK_TIMEOUT = 300;
    private static final int RESUME_TICKS = 40;

    private final Warden warden;
    private int alone;
    private int walking;
    private int eating;
    private int eaten;
    @Nullable
    private SupperTableBlockEntity current;
    @Nullable
    private SupperTableBlockEntity lastTable;
    private final Set<BlockPos> outOfReach = new HashSet<>();

    public WardenFeastGoal(Warden warden) {
        this.warden = warden;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static boolean isUnderground(Warden warden) {
        return warden.hasPose(Pose.EMERGING) || warden.hasPose(Pose.DIGGING);
    }

    /** Whether the Warden's own brain has to stand aside. It still runs the climb out of the ground by itself. */
    public static boolean isInCharge(Warden warden) {
        return GuestState.of(warden).isActive() && !isUnderground(warden);
    }

    @Override
    public boolean canUse() {
        return isInCharge(warden);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        alone = walking = eating = eaten = 0;
        current = lastTable = null;
        outOfReach.clear();
        warden.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

    @Override
    public void tick() {
        // The feast does the listening. Without this the Warden would also bear a grudge once dinner is over.
        warden.getBrain().setMemoryWithExpiry(MemoryModuleType.VIBRATION_COOLDOWN, Unit.INSTANCE, 40L);
        warden.getBrain().setMemoryWithExpiry(MemoryModuleType.TOUCH_COOLDOWN, Unit.INSTANCE, 40L);

        GuestState state = GuestState.of(warden);
        if (!(Dinners.at(warden.level(), state.candles()) instanceof WardenFeast feast)) {
            if (++alone > RESUME_TICKS) {
                digDown(warden);
            }
            return;
        }
        feast.checkIn(warden, state.candles());
        if (feast.isListening()) {
            warden.getNavigation().stop();
            return;
        }

        if (current == null || current.isRemoved() || !WardenFeast.isServed(current)) {
            current = feast.nearestDish(warden, outOfReach);
            eating = 0;
            walking = 0;
        }
        if (current == null) {
            finish(feast);
            return;
        }
        Vec3 plate = Vec3.atBottomCenterOf(current.getBlockPos().above());
        warden.getLookControl().setLookAt(plate.x, plate.y, plate.z);
        double distance = warden.position().subtract(plate).horizontalDistance();
        double reach = eating > 0 || walking > LEAN_OVER_AFTER ? LONG_REACH : REACH;
        if (distance > reach || Math.abs(warden.getY() - current.getBlockPos().getY()) > 2.0) {
            walkTo(current);
        } else {
            eat(state, feast.host(), current, plate);
        }
    }

    private void finish(WardenFeast feast) {
        if (eaten > 0 && lastTable != null) {
            leaveGift((ServerLevel) warden.level(), lastTable);
            Guestbooks.of(warden.level().getServer()).write(feast.host(), book -> book.addVisit(Guestbook.WARDEN));
            Milestones.check(warden.level().getServer(), feast.host());
            if (feast.noises() == 0) {
                Milestones.silentFeast(warden.level().getServer(), feast.host());
            }
            feast.end(EndReason.FINISHED, null);
        } else if (!outOfReach.isEmpty()) {
            feast.end(EndReason.NOBODY_CAME, null);
        } else {
            feast.end(EndReason.NO_FOOD, null, warden.getDisplayName());
        }
    }

    private void walkTo(SupperTableBlockEntity table) {
        eating = 0;
        if (++walking > WALK_TIMEOUT) {
            outOfReach.add(table.getBlockPos());
            current = null;
        } else if (walking % 20 == 1) {
            warden.getNavigation().moveTo(warden.getNavigation().createPath(table.getBlockPos(), 1), 1.0);
        }
    }

    private void eat(GuestState state, UUID host, SupperTableBlockEntity table, Vec3 plate) {
        ServerLevel level = (ServerLevel) warden.level();
        warden.getNavigation().stop();
        if (state.phase() != GuestState.Phase.SEATED) {
            state.with(GuestState.Phase.SEATED).applyTo(warden);
        }
        ItemStack dish = table.getDish();
        if (eating % 8 == 0) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(dish)), plate.x, plate.y + 0.2, plate.z, 10, 0.2, 0.1, 0.2, 0.08);
            warden.playSound(Sounds.ofEating(dish), 1.0F, 0.4F);
        }
        if (++eating >= EAT_TICKS) {
            eating = 0;
            eaten++;
            Guestbooks.of(level.getServer()).write(host, book -> book.addDish(Guestbook.WARDEN, Guestbooks.id(dish)));
            lastTable = table;
            ItemStack container = Gifts.emptyContainer(table.takeDish());
            if (!container.isEmpty()) {
                Block.popResourceFromFace(level, table.getBlockPos(), Direction.UP, container);
            }
        }
    }

    private void leaveGift(ServerLevel level, SupperTableBlockEntity table) {
        List<ItemStack> gifts = new ArrayList<>(Gifts.roll(warden, GIFT));
        if (!gifts.isEmpty() && table.getDish().isEmpty() && !table.isRemoved()) {
            table.leaveGift(gifts.remove(0));
        }
        gifts.forEach(gift -> Block.popResourceFromFace(level, table.getBlockPos(), Direction.UP, gift));
        level.sendParticles(ParticleTypes.SCULK_SOUL, warden.getX(), warden.getEyeY(), warden.getZ(), 12, 0.5, 0.5, 0.5, 0.02);
    }

    /** Back into the ground, at once: a Warden digs down as soon as nothing keeps it. */
    static void digDown(Warden warden) {
        AttendDinnerGoal.release(warden, AttendDinnerGoal.FED_CALM_TICKS);
        Brain<Warden> brain = warden.getBrain();
        brain.eraseMemory(MemoryModuleType.DIG_COOLDOWN);
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        brain.eraseMemory(MemoryModuleType.ROAR_TARGET);
        brain.eraseMemory(MemoryModuleType.DISTURBANCE_LOCATION);
    }

    static void rage(Warden warden, @Nullable LivingEntity target) {
        AttendDinnerGoal.release(warden, 0);
        if (target != null && warden.canTargetEntity(target)) {
            warden.increaseAngerAt(target, AngerLevel.ANGRY.getMinimumAnger() + 20, false);
            warden.setAttackTarget(target);
        }
    }
}
