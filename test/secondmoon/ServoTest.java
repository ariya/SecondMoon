package secondmoon;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Checks the servo/* functions against stand-in servos. Run: java -cp build/classes secondmoon.ServoTest */
public final class ServoTest {
    private static final String TEST_SERVO =
            "servo_name = \"servo\"\n" +
            "position = position or 0.5      -- change it from the REPL too: position = 0.25\n" +
            "\n" +
            "-- True when button k is down now but was up in the previous snapshot.\n" +
            "function pressed(prev, pad, k)\n" +
            "  return pad[k] and not prev[k]\n" +
            "end\n" +
            "\n" +
            "function nudge(d)\n" +
            "  position = math.clamp(position + d, 0, 1)\n" +
            "end\n" +
            "\n" +
            "function step(prev, pad)\n" +
            "  if pressed(prev, pad, \"a\") then servo.set_direction(servo_name, \"forward\") end\n" +
            "  if pressed(prev, pad, \"b\") then servo.set_direction(servo_name, \"reverse\") end\n" +
            "  if pressed(prev, pad, \"dpad_up\") then nudge(0.01) end\n" +
            "  if pressed(prev, pad, \"dpad_down\") then nudge(-0.01) end\n" +
            "  if pressed(prev, pad, \"right_bumper\") then nudge(0.1) end\n" +
            "  if pressed(prev, pad, \"left_bumper\") then nudge(-0.1) end\n" +
            "  servo.set_position(servo_name, position)\n" +
            "  telemetry.clear()\n" +
            "  telemetry.add_line(\"Servo\", servo_name)\n" +
            "  telemetry.add_line(\"Direction\", servo.direction(servo_name))\n" +
            "  telemetry.add_line(string.format(\"Position %5.2f\", position))\n" +
            "end\n" +
            "\n" +
            "function control_loop()\n" +
            "  local prev = gamepad(1)\n" +
            "  while true do\n" +
            "    local pad = gamepad(1)\n" +
            "    step(prev, pad)\n" +
            "    prev = pad\n" +
            "    time.sleep(0.02)\n" +
            "  end\n" +
            "end\n";

    private static int failures;
    private static int count;

    /** Remembers what was set, like a servo would. */
    static final class FakeServo implements Servo {
        Direction direction = Direction.FORWARD;
        double position;

        @Override
        public void setDirection(Direction direction) {
            this.direction = direction;
        }

        @Override
        public Direction getDirection() {
            return direction;
        }

        @Override
        public void setPosition(double position) {
            this.position = position;
        }

        @Override
        public double getPosition() {
            return position;
        }
    }

    /** Remembers what was set, like a continuous rotation servo would. */
    static final class FakeCRServo implements CRServo {
        Direction direction = Direction.FORWARD;
        double power;

        @Override
        public void setDirection(Direction direction) {
            this.direction = direction;
        }

        @Override
        public Direction getDirection() {
            return direction;
        }

        @Override
        public void setPower(double power) {
            this.power = power;
        }

        @Override
        public double getPower() {
            return power;
        }
    }

    private final Map<String, Object> devices = new HashMap<String, Object>();
    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private ServoTest() {
        opMode.hardwareMap = new HardwareMap() {
            @Override
            public <T> T tryGet(Class<? extends T> type, String name) {
                Object device = devices.get(name);
                return type.isInstance(device) ? type.cast(device) : null;
            }
        };
        Env globals = new Lua().createGlobals();
        ServoModule.install(globals, opMode);
        GamepadModule.install(globals, opMode);
        new TelemetryModule().install(globals);
        repl = new Lua().newRepl(globals, new PrintWriter(buffer));
    }

    private void check(String expected, String line) {
        buffer.getBuffer().setLength(0);
        repl.feed(line);
        check(expected, buffer.toString().trim(), line);
    }

    private static void check(String expected, String actual, String label) {
        count++;
        if (!actual.equals(expected)) {
            failures++;
            System.out.println("FAIL: " + label);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    public static void main(String[] args) throws Exception {
        ServoTest t = new ServoTest();
        FakeServo claw = new FakeServo();
        t.devices.put("claw", claw);
        t.devices.put("left", "not a servo");

        t.check("0", "servo.position(\"claw\")");
        t.check("0.3", "servo.set_position(\"claw\", 0.3)");
        check("0.3", String.valueOf(claw.position), "position set");
        t.check("0.3", "servo.position(\"claw\")");
        t.check("1", "servo.set_position(\"claw\", 1)");
        t.check("1", "servo.position(\"claw\")");
        t.check("0", "servo.set_position(\"claw\", 0)");
        t.check("0", "servo.position(\"claw\")");

        t.check("forward", "servo.direction(\"claw\")");
        t.check("reverse", "servo.set_direction(\"claw\", \"reverse\")");
        t.check("reverse", "servo.direction(\"claw\")");
        check("REVERSE", String.valueOf(claw.direction), "direction set");
        t.check("forward", "servo.set_direction(\"claw\", \"forward\")");
        t.check("forward", "servo.direction(\"claw\")");

        t.check("stdin:1: servo.set_position expects a position from 0 to 1, got: 1.5", "servo.set_position(\"claw\", 1.5)");
        t.check("stdin:1: servo.set_position expects a position from 0 to 1, got: -0.1", "servo.set_position(\"claw\", -0.1)");
        t.check("stdin:1: servo.set_position expects a position from 0 to 1, got: nan", "servo.set_position(\"claw\", math.sqrt(-1))");
        t.check("0", "servo.position(\"claw\")");
        t.check("stdin:1: servo.set_position expects a number, got: \"open\"", "servo.set_position(\"claw\", \"open\")");
        t.check("stdin:1: servo.set_direction expects \"forward\" or \"reverse\", got: \"backward\"",
                "servo.set_direction(\"claw\", \"backward\")");
        t.check("stdin:1: No servo named \"clow\" in the robot configuration", "servo.set_position(\"clow\", 0.5)");
        t.check("stdin:1: No servo named \"left\" in the robot configuration", "servo.position(\"left\")");
        t.check("stdin:1: servo.position expects a servo name as a string, got: {}", "servo.position({})");
        t.check("stdin:1: servo.set_position expects 2 arguments, got 1", "servo.set_position(\"claw\")");

        FakeCRServo intake = new FakeCRServo();
        t.devices.put("intake", intake);
        t.check("0", "crservo.power(\"intake\")");
        t.check("0.5", "crservo.set_power(\"intake\", 0.5)");
        check("0.5", String.valueOf(intake.power), "crservo power set");
        t.check("0.5", "crservo.power(\"intake\")");
        t.check("-1", "crservo.set_power(\"intake\", -1)");
        t.check("-1", "crservo.power(\"intake\")");
        t.check("forward", "crservo.direction(\"intake\")");
        t.check("reverse", "crservo.set_direction(\"intake\", \"reverse\")");
        t.check("reverse", "crservo.direction(\"intake\")");
        check("REVERSE", String.valueOf(intake.direction), "crservo direction set");
        t.check("stdin:1: crservo.set_power expects a power from -1 to 1, got: 1.5", "crservo.set_power(\"intake\", 1.5)");
        t.check("stdin:1: crservo.set_power expects a power from -1 to 1, got: nan", "crservo.set_power(\"intake\", math.sqrt(-1))");
        t.check("-1", "crservo.power(\"intake\")");
        t.check("stdin:1: crservo.set_direction expects \"forward\" or \"reverse\", got: \"up\"",
                "crservo.set_direction(\"intake\", \"up\")");
        t.check("stdin:1: No continuous rotation servo named \"claw\" in the robot configuration", "crservo.set_power(\"claw\", 0.5)");
        t.check("stdin:1: No servo named \"intake\" in the robot configuration", "servo.set_position(\"intake\", 0.5)");
        t.check("stdin:1: crservo.power expects a servo name as a string, got: nil", "crservo.power(nil)");
        t.check("stdin:1: crservo.set_power expects 2 arguments, got 3", "crservo.set_power(\"intake\", 0.5, 1)");

        // The servo test program from the manual, one round at a time.
        FakeServo servo = new FakeServo();
        t.devices.put("servo", servo);
        t.check("", TEST_SERVO);
        Gamepad prev = new Gamepad();
        Gamepad pad = new Gamepad();
        t.opMode.gamepad1 = prev;
        t.opMode.gamepad2 = pad;
        t.check("", "step(gamepad(1), gamepad(2))");
        check("0.50 FORWARD", String.format("%.2f", servo.position) + " " + servo.direction, "example holds the start position");
        pad.dpad_up = true;
        pad.b = true;
        t.check("", "step(gamepad(1), gamepad(2))");
        check("0.51 REVERSE", String.format("%.2f", servo.position) + " " + servo.direction, "example nudges the servo");
        t.check("", "step(gamepad(2), gamepad(2))");
        check("0.51", String.format("%.2f", servo.position), "a held button counts once");
        pad.dpad_up = false;
        pad.right_bumper = true;
        for (int i = 0; i < 6; i++) {
            t.check("", "step(gamepad(1), gamepad(2))");
        }
        check("1.00", String.format("%.2f", servo.position), "the position stops at 1");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
