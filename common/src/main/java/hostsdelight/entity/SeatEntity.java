package hostsdelight.entity;

import hostsdelight.block.DiningChairBlock;
import hostsdelight.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SeatEntity extends Entity {
    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Seats someone on the chair at {@code pos}. Returns false if there is no chair there or it is taken. */
    public static boolean sit(Level level, BlockPos pos, Entity sitter) {
        BlockState state = level.getBlockState(pos);
        if (level.isClientSide || !(state.getBlock() instanceof DiningChairBlock) || isTaken(level, pos)) {
            return false;
        }
        SeatEntity seat = new SeatEntity(ModEntities.SEAT.get(), level);
        float yaw = state.getValue(DiningChairBlock.FACING).toYRot();
        seat.moveTo(pos.getX() + 0.5, pos.getY() + DiningChairBlock.SEAT_HEIGHT, pos.getZ() + 0.5, yaw, 0.0F);
        level.addFreshEntity(seat);
        sitter.setYRot(yaw);
        sitter.setYHeadRot(yaw);
        if (!sitter.startRiding(seat, true)) {
            seat.discard();
            return false;
        }
        return true;
    }

    public static boolean isTaken(Level level, BlockPos pos) {
        List<SeatEntity> seats = level.getEntitiesOfClass(SeatEntity.class, new AABB(pos), seat -> seat.isAlive() && seat.isVehicle());
        return !seats.isEmpty();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (!isVehicle() || !(level().getBlockState(blockPosition()).getBlock() instanceof DiningChairBlock))) {
            ejectPassengers();
            discard();
        }
    }

    /** Mobs sit where Minecraft 1.21 puts them, as here most would hover above the chair. */
    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) {
            move.accept(passenger, getX(), getY() + lift(passenger), getZ());
        }
    }

    /** Endermen would still hover on their long legs, and spiders and phantoms would vanish behind the table. */
    private static double lift(Entity passenger) {
        if (passenger instanceof Zombie zombie) {
            return zombie.isBaby() ? -0.35 : -0.7;
        }
        return passenger instanceof AbstractSkeleton ? -0.7 : passenger instanceof Player ? -0.6 : passenger instanceof EnderMan ? -1.3
                : passenger instanceof Phantom ? 0.475 : passenger instanceof Spider ? 0.35 : 0.0;
    }

    /** Stand the sitter on the floor beside the chair, away from the table first, rather than on top of the chair. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Direction facing = Direction.fromYRot(getYRot());
        BlockPos pos = blockPosition();
        for (Direction direction : new Direction[]{facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise()}) {
            for (int dy = 0; dy >= -1; dy--) {
                Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos.relative(direction).above(dy), false);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
