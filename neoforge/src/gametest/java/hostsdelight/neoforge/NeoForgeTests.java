package hostsdelight.neoforge;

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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** NeoForge would add its own prefix to the name of the template, so the shared tests can't be registered directly. */
@EventBusSubscriber(modid = HostsDelight.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
@GameTestHolder(HostsDelight.MOD_ID)
public class NeoForgeTests {
    @SubscribeEvent
    static void prepareBatches(RegisterGameTestsEvent event) {
        shared(BeforeBatch.class).forEach(event::register);
    }

    @GameTestGenerator
    public static Collection<TestFunction> sharedTests() {
        return shared(GameTest.class).map(NeoForgeTests::toFunction).toList();
    }

    private static Stream<Method> shared(Class<? extends Annotation> annotation) {
        return Stream.of(DinnerTests.class, DuskbellTests.class, PipeTests.class, PlatformTests.class, RegularTests.class, SpecialGuestTests.class, WoodTests.class)
                .flatMap(tests -> Arrays.stream(tests.getDeclaredMethods())).filter(method -> method.isAnnotationPresent(annotation));
    }

    private static TestFunction toFunction(Method method) {
        GameTest test = method.getAnnotation(GameTest.class);
        return new TestFunction(test.batch(), method.getName().toLowerCase(), test.template(), StructureUtils.getRotationForRotationSteps(test.rotationSteps()),
                test.timeoutTicks(), test.setupTicks(), test.required(), test.manualOnly(), test.attempts(), test.requiredSuccesses(), test.skyAccess(),
                helper -> run(method, helper));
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
