package hostsdelight.guest;

import hostsdelight.HostsConfig;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.entity.SeatEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One dinner around one candelabra: it invites mobs, keeps their chairs, and decides when the evening is over. */
public class Dinner {
    private static final int VERTICAL_REACH = 3;
    private static final int VERTICAL_INVITE_RANGE = 16;
    private static final int PATHS_PER_ROUND = 4;
    private static final int ASK_AGAIN_AFTER = 200;
    private static final int LINGER_TICKS = 100;
    private static final double CAT_SCARE_RANGE = 6.0;

    private final ServerLevel level;
    private final BlockPos candles;
    private final UUID host;
    private final CandelabraBlockEntity candelabra;

    /** Mobs on their way or at the table, and the chair kept for each. */
    private final Map<UUID, BlockPos> guests = new HashMap<>();
    /** Mobs that could not find a way here, and the dinner tick at which to try them again. */
    private final Map<UUID, Integer> declined = new HashMap<>();
    /** Skeletons that have fallen out with the creeper beside them. */
    private final Map<UUID, UUID> quarrels = new HashMap<>();
    private int age;
    private int lastActivity;
    private boolean anyoneCame;

    public Dinner(ServerLevel level, BlockPos candles, UUID host, CandelabraBlockEntity candelabra) {
        this.level = level;
        this.candles = candles;
        this.host = host;
        this.candelabra = candelabra;
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos candles() {
        return candles;
    }

    public UUID host() {
        return host;
    }

    public int guestCount() {
        return guests.size();
    }

    public boolean covers(Entity entity) {
        return entity.position().closerThan(Vec3.atCenterOf(candles), HostsConfig.TRUCE_RADIUS.get() + 0.5);
    }

    public void tick() {
        age++;
        if (!level.isNight()) {
            end(EndReason.DAWN, null);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            end(EndReason.NOBODY_CAME, null);
            return;
        }
        if (age % 10 == 0) {
            calmTheRoom();
        }
        if (age % 20 == 0) {
            forgetMissingGuests();
            invite();
            endIfOver();
        }
    }

    public void end(EndReason reason, @Nullable LivingEntity offender, Object... messageArgs) {
        candelabra.endDinner(reason, offender, messageArgs);
    }

    /** Mobs that were already chasing someone when the bell rang have to be told to stop. */
    private void calmTheRoom() {
        AABB room = new AABB(candles).inflate(HostsConfig.TRUCE_RADIUS.get() + 16);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, room, mob -> mob.getTarget() != null)) {
            if (Dinners.forbidsAttack(mob, mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }

    private void forgetMissingGuests() {
        guests.keySet().removeIf(id -> {
            Entity guest = level.getEntity(id);
            return guest == null || !guest.isAlive() || !isMyGuest(guest);
        });
        quarrels.entrySet().removeIf(quarrel -> !guests.containsKey(quarrel.getKey()) || !guests.containsKey(quarrel.getValue()));
    }

    private boolean isMyGuest(Entity entity) {
        GuestState state = GuestState.of(entity);
        return state.isDining() && state.candles().equals(candles);
    }

    private void invite() {
        if (guests.size() >= HostsConfig.MAX_GUESTS.get()) {
            return;
        }
        List<BlockPos> chairs = freeServedChairs();
        if (chairs.isEmpty()) {
            return;
        }
        int range = HostsConfig.INVITE_RANGE.get();
        List<PathfinderMob> mobs = level.getEntitiesOfClass(PathfinderMob.class, new AABB(candles).inflate(range, VERTICAL_INVITE_RANGE, range), this::canInvite);
        mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(Vec3.atCenterOf(candles))));

        int paths = 0;
        for (PathfinderMob mob : mobs) {
            GuestType type = GuestType.of(mob);
            for (BlockPos chair : chairs) {
                if (!type.likes(dishAt(level, chair)) || type == GuestType.CREEPER && catNear(chair)) {
                    continue;
                }
                if (++paths > PATHS_PER_ROUND) {
                    return;
                }
                if (AttendDinnerGoal.canReach(mob, chair)) {
                    GuestState.invited(candles, chair).applyTo(mob);
                    mob.setTarget(null);
                    guests.put(mob.getUUID(), chair);
                    lastActivity = age;
                    chairs.remove(chair);
                } else {
                    declined.put(mob.getUUID(), age + ASK_AGAIN_AFTER);
                }
                break;
            }
            if (chairs.isEmpty() || guests.size() >= HostsConfig.MAX_GUESTS.get()) {
                return;
            }
        }
    }

    private boolean canInvite(PathfinderMob mob) {
        GuestState state = GuestState.of(mob);
        return GuestType.of(mob) != null && mob.isAlive() && !mob.isNoAi() && !mob.isPassenger() && !mob.isVehicle()
                && !state.isActive() && state.calmUntil() <= level.getGameTime()
                && declined.getOrDefault(mob.getUUID(), 0) <= age;
    }

    private boolean catNear(BlockPos chair) {
        AABB area = new AABB(chair).inflate(CAT_SCARE_RANGE);
        return !level.getEntitiesOfClass(Cat.class, area).isEmpty() || !level.getEntitiesOfClass(Ocelot.class, area).isEmpty();
    }

    private void endIfOver() {
        if (!guests.isEmpty()) {
            lastActivity = age;
            return;
        }
        int quiet = age - lastActivity;
        boolean nothingLeft = anyoneCame && freeServedChairs().isEmpty();
        if (quiet >= (nothingLeft ? LINGER_TICKS : HostsConfig.PATIENCE_SECONDS.get() * 20)) {
            end(anyoneCame ? EndReason.FINISHED : EndReason.NOBODY_CAME, null);
        }
    }

    // ---- What guests ask of their dinner ----

    /** Guests report in every tick, which is how a dinner finds them again after the world is reloaded. */
    void checkIn(Mob guest, BlockPos chair) {
        guests.putIfAbsent(guest.getUUID(), chair);
    }

    void satDown() {
        anyoneCame = true;
        lastActivity = age;
    }

    void goodbye(Mob guest) {
        guests.remove(guest.getUUID());
        lastActivity = age;
    }

    /** Any dish on the tables that would insult this kind of guest, or an empty stack. */
    ItemStack findHatedDish(GuestType type) {
        for (BlockPos pos : reach(level, candles)) {
            if (level.getBlockEntity(pos) instanceof SupperTableBlockEntity table && type.hates(table.getDish())) {
                return table.getDish();
            }
        }
        return ItemStack.EMPTY;
    }

    /** Rolls once per meeting for a fight between a skeleton and a creeper who sit side by side. */
    void maybeQuarrel(Mob newcomer) {
        GuestType type = GuestType.of(newcomer);
        BlockPos chair = GuestState.of(newcomer).chair();
        for (Map.Entry<UUID, BlockPos> entry : guests.entrySet()) {
            if (entry.getValue().distManhattan(chair) != 1 || !(level.getEntity(entry.getKey()) instanceof Mob neighbor)
                    || GuestState.of(neighbor).phase() != GuestState.Phase.SEATED) {
                continue;
            }
            GuestType other = GuestType.of(neighbor);
            boolean rivals = type == GuestType.SKELETON && other == GuestType.CREEPER || type == GuestType.CREEPER && other == GuestType.SKELETON;
            if (rivals && level.random.nextDouble() < HostsConfig.QUARREL_CHANCE.get()) {
                Mob skeleton = type == GuestType.SKELETON ? newcomer : neighbor;
                Mob creeper = skeleton == newcomer ? neighbor : newcomer;
                quarrels.putIfAbsent(skeleton.getUUID(), creeper.getUUID());
                return;
            }
        }
    }

    boolean isQuarrelling(Mob guest) {
        return quarrels.containsKey(guest.getUUID()) || quarrels.containsValue(guest.getUUID());
    }

    /** The creeper this skeleton is shooting at, if any. */
    @Nullable
    LivingEntity rivalOf(Mob skeleton) {
        UUID rival = quarrels.get(skeleton.getUUID());
        if (rival == null) {
            return null;
        }
        if (level.getEntity(rival) instanceof LivingEntity creeper && creeper.isAlive()) {
            return creeper;
        }
        quarrels.remove(skeleton.getUUID());
        return null;
    }

    // ---- The room ----

    private List<BlockPos> freeServedChairs() {
        List<BlockPos> chairs = servedChairs(level, candles);
        chairs.removeIf(chair -> guests.containsValue(chair) || SeatEntity.isTaken(level, chair));
        return chairs;
    }

    static boolean hasServedChair(Level level, BlockPos candles) {
        return !servedChairs(level, candles).isEmpty();
    }

    private static List<BlockPos> servedChairs(Level level, BlockPos candles) {
        List<BlockPos> chairs = new ArrayList<>();
        for (BlockPos pos : reach(level, candles)) {
            if (level.getBlockState(pos).getBlock() instanceof DiningChairBlock && GuestType.anyoneLikes(dishAt(level, pos))) {
                chairs.add(pos.immutable());
            }
        }
        return chairs;
    }

    private static Iterable<BlockPos> reach(Level level, BlockPos candles) {
        int radius = HostsConfig.TRUCE_RADIUS.get();
        return BlockPos.betweenClosed(candles.offset(-radius, -VERTICAL_REACH, -radius), candles.offset(radius, VERTICAL_REACH, radius));
    }

    @Nullable
    static SupperTableBlockEntity tableAt(Level level, BlockPos chair) {
        BlockState state = level.getBlockState(chair);
        return state.getBlock() instanceof DiningChairBlock
                && level.getBlockEntity(chair.relative(state.getValue(DiningChairBlock.FACING))) instanceof SupperTableBlockEntity table ? table : null;
    }

    static ItemStack dishAt(Level level, BlockPos chair) {
        SupperTableBlockEntity table = tableAt(level, chair);
        return table == null ? ItemStack.EMPTY : table.getDish();
    }

    // ---- The end ----

    /** Sends everyone home, or sends them after the host. Only the candelabra calls this, once it has let go of the dinner. */
    public void finish(EndReason reason, @Nullable LivingEntity offender, Object... messageArgs) {
        for (UUID id : List.copyOf(guests.keySet())) {
            if (level.getEntity(id) instanceof PathfinderMob guest && isMyGuest(guest)) {
                if (reason.breaksTruce()) {
                    AttendDinnerGoal.release(guest, 0);
                    LivingEntity target = offender != null ? offender : level.getNearestPlayer(guest.getX(), guest.getY(), guest.getZ(), 16.0, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
                    if (target != null && guest.canAttack(target)) {
                        guest.setTarget(target);
                    }
                } else {
                    AttendDinnerGoal.release(guest, AttendDinnerGoal.POLITE_CALM_TICKS);
                }
            }
        }
        guests.clear();

        for (ServerPlayer player : level.players()) {
            if (covers(player) || player.getUUID().equals(host) && player.distanceToSqr(Vec3.atCenterOf(candles)) < 64 * 64) {
                player.displayClientMessage(reason.message(messageArgs), true);
            }
        }
        if (reason.breaksTruce()) {
            level.playSound(null, candles, SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.0F, 0.7F);
            candelabra.goOut(true);
        }
    }
}
