package hostsdelight.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import hostsdelight.HostsDelight;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Finds the methods with {@link GameTest}. The game wants a registered function for each of them, and a data pack that says how to run it.
 * The build writes that data pack with {@link #main}.
 */
public final class Tests {
    private static final Class<?>[] CLASSES = {DinnerTests.class, DuskbellTests.class, PipeTests.class, PlatformTests.class, RegularTests.class, SpecialGuestTests.class, WoodTests.class};

    public static void registerFunctions(BiConsumer<Identifier, Consumer<GameTestHelper>> registry) {
        with(GameTest.class).forEach(method -> registry.accept(HostsDelight.id(name(method)), helper -> call(method, helper)));
    }

    public static void registerEnvironmentTypes(BiConsumer<Identifier, MapCodec<? extends TestEnvironmentDefinition<?>>> registry) {
        registry.accept(HostsDelight.id("batch"), Batch.CODEC);
    }

    /** Runs the {@link BeforeBatch} method of a batch. Nothing needs to be undone, as each batch sets all it relies on. */
    private record Batch(String name) implements TestEnvironmentDefinition<Unit> {
        static final MapCodec<Batch> CODEC = Codec.STRING.fieldOf("name").xmap(Batch::new, Batch::name);

        @Override
        public Unit setup(ServerLevel level) {
            // The game can tick thousands of times while it makes room for the tests, and night would be over by then.
            level.getGameRules().set(GameRules.ADVANCE_TIME, false, level.getServer());
            with(BeforeBatch.class).filter(method -> method.getAnnotation(BeforeBatch.class).batch().equals(name)).forEach(method -> call(method, level));
            return Unit.INSTANCE;
        }

        @Override
        public void teardown(ServerLevel level, Unit saved) {
        }

        @Override
        public MapCodec<Batch> codec() {
            return CODEC;
        }
    }

    private static Stream<Method> with(Class<? extends Annotation> annotation) {
        return Arrays.stream(CLASSES).flatMap(tests -> Arrays.stream(tests.getDeclaredMethods())).filter(method -> method.isAnnotationPresent(annotation));
    }

    private static String name(Method method) {
        return method.getName().toLowerCase();
    }

    private static void call(Method method, Object argument) {
        try {
            method.invoke(null, argument);
        } catch (InvocationTargetException exception) {
            // The game tells a failed test from a broken one by the type of the exception
            throw exception.getCause() instanceof RuntimeException cause ? cause : new RuntimeException(exception.getCause());
        } catch (IllegalAccessException exception) {
            throw new RuntimeException(exception);
        }
    }

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0], "data", HostsDelight.MOD_ID);
        for (Method method : (Iterable<Method>) with(GameTest.class)::iterator) {
            GameTest test = method.getAnnotation(GameTest.class);
            String id = HostsDelight.MOD_ID + ":" + name(method), batch = HostsDelight.MOD_ID + ":" + test.batch();
            write(data.resolve("test_instance").resolve(name(method) + ".json"), Map.of("type", "minecraft:function", "function", id, "environment", batch,
                    "structure", test.template(), "max_ticks", test.timeoutTicks(), "sky_access", test.skyAccess()));
            write(data.resolve("test_environment").resolve(test.batch() + ".json"), Map.of("type", HostsDelight.MOD_ID + ":batch", "name", test.batch()));
        }
    }

    private static void write(Path file, Map<String, ?> json) throws IOException {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Files.createDirectories(file.getParent());
        Files.writeString(file, gson.toJson(json));
    }

    private Tests() {
    }
}
