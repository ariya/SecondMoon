package secondmoon;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.Gamepad;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Checks gamepad(n) against stand-in gamepads. Run: java -cp build/classes secondmoon.GamepadTest */
public final class GamepadTest {
    private static int failures;
    private static int count;

    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private GamepadTest() {
        Env globals = new Lua().createGlobals();
        GamepadModule.install(globals, opMode);
        repl = new Lua().newRepl(globals, new PrintWriter(buffer));
    }

    private void check(String expected, String line) {
        buffer.getBuffer().setLength(0);
        repl.feed(line);
        String actual = buffer.toString().trim();
        count++;
        if (!actual.equals(expected)) {
            failures++;
            System.out.println("FAIL: " + line);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    public static void main(String[] args) {
        GamepadTest t = new GamepadTest();
        t.check("stdin:1: Gamepad 1 is not available yet", "gamepad(1)");

        Gamepad pad1 = new Gamepad();
        Gamepad pad2 = new Gamepad();
        t.opMode.gamepad1 = pad1;
        t.opMode.gamepad2 = pad2;
        t.check("{left_stick_x = 0, left_stick_y = 0, right_stick_x = 0, right_stick_y = 0, "
                + "left_trigger = 0, right_trigger = 0, a = false, b = false, x = false, y = false, "
                + "left_bumper = false, right_bumper = false, dpad_up = false, dpad_down = false, "
                + "dpad_left = false, dpad_right = false, left_stick_button = false, "
                + "right_stick_button = false, start = false, back = false, guide = false}", "gamepad(1)");

        pad1.right_trigger = 0.8f;
        pad1.left_stick_y = -0.35f;
        pad1.a = true;
        pad1.left_bumper = true;
        pad2.dpad_up = true;
        t.check("0.8", "gamepad(1).right_trigger");
        t.check("-0.35", "gamepad(1).left_stick_y");
        t.check("true\ttrue\tfalse", "local pad = gamepad(1) return pad.a, pad.left_bumper, pad.b");
        t.check("true", "gamepad(2).dpad_up");
        t.check("false", "gamepad(1).dpad_up");

        // A snapshot does not change when the gamepad does.
        t.check("", "before = gamepad(1)");
        pad1.a = false;
        t.check("true\tfalse", "before.a, gamepad(1).a");

        t.check("stdin:1: gamepad expects 1 or 2, got: 3", "gamepad(3)");
        t.check("stdin:1: gamepad expects 1 argument, got 0", "gamepad()");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
