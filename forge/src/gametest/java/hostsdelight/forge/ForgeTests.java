package hostsdelight.forge;

import hostsdelight.HostsDelight;
import hostsdelight.gametest.DinnerTests;
import hostsdelight.gametest.DuskbellTests;
import hostsdelight.gametest.PipeTests;
import hostsdelight.gametest.PlatformTests;
import hostsdelight.gametest.RegularTests;
import hostsdelight.gametest.SpecialGuestTests;
import hostsdelight.gametest.WoodTests;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;

/** Forge would add its own prefix to the name of the template, so the shared tests can't be registered directly. */
@Mod.EventBusSubscriber(modid = HostsDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
@GameTestHolder(HostsDelight.MOD_ID)
public class ForgeTests {
    @SubscribeEvent
    static void prepareBatches(RegisterGameTestsEvent event) {
        shared(BeforeBatch.class).forEach(event::register);
        MinecraftForge.EVENT_BUS.addListener(ForgeTests::keepTheWorldQuiet);
    }

    /** The game itself runs tests under these rules, but Forge does so under those of any other server. */
    private static void keepTheWorldQuiet(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
    }

    @GameTestGenerator
    public static Collection<TestFunction> sharedTests() {
        return shared(GameTest.class).map(ForgeTests::toFunction).toList();
    }

    private static Stream<Method> shared(Class<? extends Annotation> annotation) {
        return Stream.of(DinnerTests.class, DuskbellTests.class, PipeTests.class, PlatformTests.class, RegularTests.class, SpecialGuestTests.class, WoodTests.class)
                .flatMap(tests -> Arrays.stream(tests.getDeclaredMethods())).filter(method -> method.isAnnotationPresent(annotation));
    }

    private static TestFunction toFunction(Method method) {
        GameTest test = method.getAnnotation(GameTest.class);
        return new TestFunction(test.batch(), method.getName().toLowerCase(), test.template(), StructureUtils.getRotationForRotationSteps(test.rotationSteps()),
                test.timeoutTicks(), test.setupTicks(), test.required(), test.requiredSuccesses(), test.attempts(), helper -> run(method, helper));
    }

    private static void run(Method method, GameTestHelper helper) {
        try {
            method.invoke(null, helper);
        } catch (InvocationTargetException exception) {
            // The game tells a failed test from a broken one by the type of the exception
            throw exception.getCause() instanceof RuntimeException cause ? cause : new RuntimeException(exception.getCause());
        } catch (IllegalAccessException exception) {
            throw new RuntimeException(exception);
        }
    }
}
