package secondmoon;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.Gamepad;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * gamepad(1) and gamepad(2): a snapshot of a controller as a table, with the
 * FTC field names, such as left_trigger.
 * Values are not adjusted: as in FTC, pushing a stick forward gives a
 * negative left_stick_y.
 */
public final class GamepadModule {
    private GamepadModule() {
    }

    /** The gamepad fields are read on every call, so each snapshot is current. */
    public static void install(Env env, final OpMode opMode) {
        Builtins.define(env, new Builtin("gamepad") {
            @Override
            public Object invoke(Interp interp, Object[] args) {
                checkArity(args, 1, 1);
                Gamepad pad;
                if (Double.valueOf(1).equals(args[0])) {
                    pad = opMode.gamepad1;
                } else if (Double.valueOf(2).equals(args[0])) {
                    pad = opMode.gamepad2;
                } else {
                    throw new ScriptError("gamepad expects 1 or 2, got: " + Printer.print(args[0]));
                }
                if (pad == null) {
                    throw new ScriptError("Gamepad " + Printer.print(args[0]) + " is not available yet");
                }
                return snapshot(pad);
            }
        });
    }

    public static Map<String, Object> snapshot(Gamepad g) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        put(m, "left_stick_x", g.left_stick_x);
        put(m, "left_stick_y", g.left_stick_y);
        put(m, "right_stick_x", g.right_stick_x);
        put(m, "right_stick_y", g.right_stick_y);
        put(m, "left_trigger", g.left_trigger);
        put(m, "right_trigger", g.right_trigger);
        put(m, "a", g.a);
        put(m, "b", g.b);
        put(m, "x", g.x);
        put(m, "y", g.y);
        put(m, "left_bumper", g.left_bumper);
        put(m, "right_bumper", g.right_bumper);
        put(m, "dpad_up", g.dpad_up);
        put(m, "dpad_down", g.dpad_down);
        put(m, "dpad_left", g.dpad_left);
        put(m, "dpad_right", g.dpad_right);
        put(m, "left_stick_button", g.left_stick_button);
        put(m, "right_stick_button", g.right_stick_button);
        put(m, "start", g.start);
        put(m, "back", g.back);
        put(m, "guide", g.guide);
        return m;
    }

    /** Converts through the float's shortest text, so 0.8f shows as 0.8 rather than 0.800000011920929. */
    private static void put(Map<String, Object> m, String key, float value) {
        m.put(key, Double.parseDouble(Float.toString(value)));
    }

    private static void put(Map<String, Object> m, String key, boolean value) {
        m.put(key, value);
    }
}
