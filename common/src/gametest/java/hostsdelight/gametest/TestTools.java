package hostsdelight.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.StructureBlockEntity;

/** What newer versions of {@link GameTestHelper} can do by themselves. */
final class TestTools {
    static <T> void assertValueEqual(T actual, T expected, String name) {
        if (!Objects.equals(actual, expected)) {
            throw new GameTestAssertException("Expected " + name + " to be " + expected + ", but was " + actual);
        }
    }

    static <T extends Entity> List<T> entities(GameTestHelper helper, EntityType<T> type) {
        StructureBlockEntity structure = (StructureBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
        return List.copyOf(helper.getLevel().getEntities(type, StructureUtils.getStructureBounds(structure).expandTowards(1.0, 1.0, 1.0), Entity::isAlive));
    }

    static <T extends Entity> T findOneEntity(GameTestHelper helper, EntityType<T> type) {
        List<T> found = entities(helper, type);
        if (found.size() != 1) {
            throw new GameTestAssertException("Expected one " + type.toShortString() + ", but found " + found.size());
        }
        return found.get(0);
    }

    /** Puts up walls nobody can see around the arena, so that nobody wanders off. */
    static void encase(GameTestHelper helper, int sizeX, int sizeZ) {
        for (BlockPos pos : BlockPos.betweenClosed(-1, 0, -1, sizeX, 7, sizeZ)) {
            if (pos.getX() == -1 || pos.getX() == sizeX || pos.getZ() == -1 || pos.getZ() == sizeZ) {
                helper.setBlock(pos, Blocks.BARRIER);
            }
        }
    }

    /** A player the server knows about. The one this version of the game makes has no connection at all, which Forge can't handle. */
    static ServerPlayer serverPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "test-mock-player")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return true;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        return player;
    }

    /** A crafting table with these items on it, row by row. */
    static CraftingContainer grid(ItemStack... stacks) {
        NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < stacks.length; i++) {
            items.set(i, stacks[i]);
        }
        return new TransientCraftingContainer(null, 3, 3, items);
    }

    private TestTools() {
    }
}
