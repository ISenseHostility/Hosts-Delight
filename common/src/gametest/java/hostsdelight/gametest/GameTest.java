package hostsdelight.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a static method that takes a {@code GameTestHelper}. See {@link Tests} for how the game gets to know about it. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@interface GameTest {
    /** The structure to play in. */
    String template();

    /** Tests of the same batch run side by side, after its {@link BeforeBatch} method. */
    String batch();

    int timeoutTicks() default 100;

    boolean skyAccess() default false;
}
