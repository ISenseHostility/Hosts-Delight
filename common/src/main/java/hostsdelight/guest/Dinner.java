package hostsdelight.guest;

import hostsdelight.HostsConfig;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.entity.SeatEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One dinner around one candelabra: it invites mobs, keeps their chairs, and decides when the evening is over. */
public class Dinner {
    private static final int VERTICAL_REACH = 3;
    private static final int VERTICAL_INVITE_RANGE = 16;
    /** Phantoms circle high above their victims. */
    private static final int PHANTOM_INVITE_HEIGHT = 64;
    private static final int PATHS_PER_ROUND = 4;
    private static final int ASK_AGAIN_AFTER = 200;
    private static final int LINGER_TICKS = 100;

    private final ServerLevel level;
    private final BlockPos candles;
    private final UUID host;
    private final CandelabraBlockEntity candelabra;

    /** Mobs on their way or at the table, and the chair kept for each. */
    protected final Map<UUID, BlockPos> guests = new HashMap<>();
    /** Mobs that could not find a way here, and the dinner tick at which to try them again. */
    private final Map<UUID, Integer> declined = new HashMap<>();
    /** Skeletons that have fallen out with the creeper beside them. */
    private final Map<UUID, UUID> quarrels = new HashMap<>();
    protected int age;
    private int lastActivity;
    private boolean anyoneCame;
    private List<BlockPos> tables = List.of();
    private int tablesCheckedAt = -1;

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
        if (!level.isDarkOutside()) {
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
            serve();
        }
    }

    /** Runs once a second while the dinner lasts. */
    protected void serve() {
        if (!callBack()) {
            invite();
        }
        layNapkins();
        endIfOver();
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

    /**
     * Has one of the host's earlier guests walk in, if there is a chair and a dish for them. Strangers wait until everyone
     * who can come has come. Returns whether someone is on the way.
     */
    private boolean callBack() {
        List<BlockPos> chairs = guests.size() < HostsConfig.MAX_GUESTS.get() ? freeServedChairs() : List.of();
        if (chairs.isEmpty()) {
            return false;
        }
        for (KnownGuest known : Guestbooks.of(level.getServer()).read(host).expected(level.dimension(), Dinners.tonight(level))) {
            GuestType type = GuestType.of(known.type());
            if (type == null || declined.getOrDefault(known.id(), 0) > age || level.getEntity(known.id()) != null) {
                continue;
            }
            BlockPos chair = chairs.stream().filter(pos -> type.likes(dishAt(level, pos)) && type.wouldSitAt(level, pos)).findFirst().orElse(null);
            if (chair == null) {
                continue;
            }
            declined.put(known.id(), age + ASK_AGAIN_AFTER); // Even if it comes: should it get lost on the way, it does not try again at once.
            Mob mob = Homecoming.bring(level, known, candles, chair);
            if (mob != null) {
                GuestState.invited(candles, chair).applyTo(mob);
                if (level.addFreshEntity(mob)) {
                    guests.put(mob.getUUID(), chair);
                    lastActivity = age;
                    if (known.isRegular()) {
                        tell(Component.translatable("hostsdelight.regular.coming", known.displayName()));
                    }
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    /** Puts every regular's own napkin beside the plate that is kept for them. */
    private void layNapkins() {
        Guestbook book = Guestbooks.of(level.getServer()).read(host);
        Map<BlockPos, DyeColor> napkins = new HashMap<>();
        guests.forEach((id, chair) -> {
            KnownGuest known = book.get(id);
            SupperTableBlockEntity table = tableAt(level, chair);
            if (known != null && known.isRegular() && table != null) {
                napkins.put(table.getBlockPos(), known.regular().get().napkin());
            }
        });
        for (SupperTableBlockEntity table : tables()) {
            table.setNapkin(napkins.get(table.getBlockPos()));
        }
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
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, new AABB(candles).inflate(range, PHANTOM_INVITE_HEIGHT, range), this::canInvite);
        mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(Vec3.atCenterOf(candles))));

        int paths = 0;
        for (Mob mob : mobs) {
            GuestType type = GuestType.of(mob);
            for (BlockPos chair : chairs) {
                if (!type.likes(dishAt(level, chair)) || !type.wouldSitAt(level, chair)) {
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

    private boolean canInvite(Mob mob) {
        GuestType type = GuestType.of(mob);
        if (type == null || type != GuestType.PHANTOM && Math.abs(mob.getY() - candles.getY()) > VERTICAL_INVITE_RANGE
                || mob instanceof Raider raider && raider.hasActiveRaid()) {
            return false;
        }
        GuestState state = GuestState.of(mob);
        return mob.isAlive() && !mob.isNoAi() && !mob.isPassenger() && !mob.isVehicle()
                && !state.isActive() && state.calmUntil() <= level.getGameTime()
                && declined.getOrDefault(mob.getUUID(), 0) <= age;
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
        for (SupperTableBlockEntity table : tables()) {
            if (type.hates(table.getDish())) {
                return table.getDish();
            }
        }
        return ItemStack.EMPTY;
    }

    /** Rolls once per meeting for a fight between a skeleton and a creeper who sit side by side. Regulars are above that. */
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
            boolean friends = Guestbooks.isRegularOf(newcomer, host) || Guestbooks.isRegularOf(neighbor, host);
            if (rivals && !friends && level.getRandom().nextDouble() < HostsConfig.QUARREL_CHANCE.get()) {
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

    /** Every supper table within reach of the candles. Looked up at most twice a second, since all the guests ask. */
    List<SupperTableBlockEntity> tables() {
        if (tablesCheckedAt < 0 || age - tablesCheckedAt >= 10) {
            tables = tablesNear(level, candles).stream().map(table -> table.getBlockPos()).toList();
            tablesCheckedAt = age;
        }
        List<SupperTableBlockEntity> found = new ArrayList<>();
        for (BlockPos pos : tables) {
            if (level.getBlockEntity(pos) instanceof SupperTableBlockEntity table) {
                found.add(table);
            }
        }
        return found;
    }

    static List<SupperTableBlockEntity> tablesNear(Level level, BlockPos candles) {
        List<SupperTableBlockEntity> found = new ArrayList<>();
        for (BlockPos pos : reach(level, candles)) {
            if (level.getBlockState(pos).getBlock() instanceof SupperTableBlock && level.getBlockEntity(pos) instanceof SupperTableBlockEntity table) {
                found.add(table);
            }
        }
        return found;
    }

    /** Whether a guest is sitting at, or on the way to, this plate. */
    boolean isSpokenFor(SupperTableBlockEntity table) {
        return guests.values().stream().anyMatch(chair -> tableAt(level, chair) == table);
    }

    /** Shows a line to the host and to everyone at the table. */
    void tell(Component message) {
        for (ServerPlayer player : level.players()) {
            if (covers(player) || player.getUUID().equals(host) && player.distanceToSqr(Vec3.atCenterOf(candles)) < 64 * 64) {
                player.sendOverlayMessage(message);
            }
        }
    }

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
            if (level.getEntity(id) instanceof Mob guest && isMyGuest(guest)) {
                LivingEntity target = offender != null ? offender : level.getNearestPlayer(guest.getX(), guest.getY(), guest.getZ(), 16.0, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
                if (reason.breaksTruce() && !Guestbooks.isRegularOf(guest, target instanceof Player player ? player.getUUID() : host)) {
                    turnOn(guest, target);
                } else {
                    sendHome(guest);
                }
            }
        }
        guests.clear();
        tables().forEach(table -> table.setNapkin(null));

        tell(reason.message(messageArgs));
        if (reason.breaksTruce()) {
            level.playSound(null, candles, SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.0F, 0.7F);
            candelabra.goOut(true);
        }
    }

    protected void sendHome(Mob guest) {
        if (Guestbooks.isRegular(guest)) {
            AttendDinnerGoal.walkHome(guest);
        } else {
            AttendDinnerGoal.release(guest, AttendDinnerGoal.POLITE_CALM_TICKS);
        }
    }

    protected void turnOn(Mob guest, @Nullable LivingEntity target) {
        AttendDinnerGoal.release(guest, 0);
        if (target != null && guest.canAttack(target)) {
            guest.setTarget(target);
        }
    }
}
