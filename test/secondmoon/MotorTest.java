package secondmoon;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Checks the motor functions against stand-in motors. Run: java -cp build/classes secondmoon.MotorTest */
public final class MotorTest {
    private static final String TEST_MOTOR =
            "motor_name = \"motor\"\n" +
            "power = power or 0.1         -- change it from the REPL too: power = 0.15\n" +
            "\n" +
            "-- True when button k is down now but was up in the previous snapshot.\n" +
            "function pressed(prev, pad, k)\n" +
            "  return pad[k] and not prev[k]\n" +
            "end\n" +
            "\n" +
            "function step(prev, pad)\n" +
            "  if pressed(prev, pad, \"a\") then motor.set_direction(motor_name, \"forward\") end\n" +
            "  if pressed(prev, pad, \"b\") then motor.set_direction(motor_name, \"reverse\") end\n" +
            "  if pressed(prev, pad, \"dpad_up\") then power = math.clamp(power + 0.01, 0, 0.2) end\n" +
            "  if pressed(prev, pad, \"dpad_down\") then power = math.clamp(power - 0.01, 0, 0.2) end\n" +
            "  motor.set_power(motor_name, pad.right_trigger > 0 and power or 0)\n" +
            "  telemetry.clear()\n" +
            "  telemetry.add_line(\"Motor\", motor_name)\n" +
            "  telemetry.add_line(\"Direction\", motor.direction(motor_name))\n" +
            "  telemetry.add_line(string.format(\"Power %6.2f\", power))\n" +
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

    private static final String MECANUM_DRIVE =
            "-- Sets the four wheel powers and returns them. If the inputs add up to more\n" +
            "-- than 1, the powers are scaled down together.\n" +
            "function mecanum_drive(forward, strafe, rotate)\n" +
            "  local d = math.max(math.abs(forward) + math.abs(strafe) + math.abs(rotate), 1)\n" +
            "  local front_left  = (forward + strafe + rotate) / d\n" +
            "  local front_right = (forward - strafe - rotate) / d\n" +
            "  local back_left   = (forward - strafe + rotate) / d\n" +
            "  local back_right  = (forward + strafe - rotate) / d\n" +
            "  motor.set_power(\"front_left_drive\", front_left)\n" +
            "  motor.set_power(\"front_right_drive\", front_right)\n" +
            "  motor.set_power(\"back_left_drive\", back_left)\n" +
            "  motor.set_power(\"back_right_drive\", back_right)\n" +
            "  return {front_left, front_right, back_left, back_right}\n" +
            "end\n" +
            "\n" +
            "function drive_with_gamepad()\n" +
            "  while true do\n" +
            "    local pad = gamepad(1)\n" +
            "    mecanum_drive(-pad.left_stick_y, pad.left_stick_x, pad.right_stick_x)\n" +
            "    time.sleep(0.02)\n" +
            "  end\n" +
            "end\n";

    private static int failures;
    private static int count;

    /** Remembers what was set, like a motor would. */
    static final class FakeMotor implements DcMotorEx {
        Direction direction = Direction.FORWARD;
        RunMode mode = RunMode.RUN_USING_ENCODER;
        ZeroPowerBehavior zeroPowerBehavior = ZeroPowerBehavior.BRAKE;
        double power;
        double velocity;
        int modeChanges;
        int targetPosition;
        int currentPosition;
        RunMode pidfMode;
        PIDFCoefficients pidf = new PIDFCoefficients(10, 3, 0, 0);

        @Override
        public void setPIDFCoefficients(RunMode mode, PIDFCoefficients pidf) {
            this.pidfMode = mode;
            this.pidf = pidf;
        }

        @Override
        public PIDFCoefficients getPIDFCoefficients(RunMode mode) {
            return pidf;
        }

        @Override
        public void setVelocity(double velocity) {
            this.velocity = velocity;
        }

        @Override
        public double getVelocity() {
            return velocity;
        }

        @Override
        public void setZeroPowerBehavior(ZeroPowerBehavior zeroPowerBehavior) {
            this.zeroPowerBehavior = zeroPowerBehavior;
        }

        @Override
        public ZeroPowerBehavior getZeroPowerBehavior() {
            return zeroPowerBehavior;
        }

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

        @Override
        public void setMode(RunMode mode) {
            this.mode = mode;
            modeChanges++;
        }

        @Override
        public RunMode getMode() {
            return mode;
        }

        @Override
        public void setTargetPosition(int position) {
            this.targetPosition = position;
        }

        @Override
        public int getTargetPosition() {
            return targetPosition;
        }

        @Override
        public int getCurrentPosition() {
            return currentPosition;
        }
    }

    private static String powers(FakeMotor... motors) {
        StringBuilder sb = new StringBuilder();
        for (FakeMotor m : motors) {
            sb.append(String.format("%.2f ", m.power));
        }
        return sb.toString().trim();
    }

    private final Map<String, Object> devices = new HashMap<String, Object>();
    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private MotorTest() {
        opMode.hardwareMap = new HardwareMap() {
            @Override
            public <T> T tryGet(Class<? extends T> type, String name) {
                Object device = devices.get(name);
                return type.isInstance(device) ? type.cast(device) : null;
            }
        };
        Env globals = new Lua().createGlobals();
        MotorModule.install(globals, opMode);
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
        MotorTest t = new MotorTest();
        FakeMotor left = new FakeMotor();
        t.devices.put("left", left);
        t.devices.put("arm servo", "not a motor");

        t.check("0", "motor.power(\"left\")");
        t.check("0.5", "motor.set_power(\"left\", 0.5)");
        check("0.5 RUN_WITHOUT_ENCODER", left.power + " " + left.mode, "power set, encoder mode off");
        t.check("0.5", "motor.power(\"left\")");
        t.check("-1", "motor.set_power(\"left\", -1)");
        t.check("-1", "motor.power(\"left\")");
        check("1", String.valueOf(left.modeChanges), "mode is set only once");

        t.check("1200", "motor.set_velocity(\"left\", 1200)");
        check("1200.0 RUN_USING_ENCODER 2", left.velocity + " " + left.mode + " " + left.modeChanges, "velocity uses the encoder");
        t.check("1200", "motor.velocity(\"left\")");
        t.check("-300", "motor.set_velocity(\"left\", -300)");
        check("-300.0 2", left.velocity + " " + left.modeChanges, "mode is not set again for velocity");
        t.check("0", "motor.set_power(\"left\", 0)");
        check("0.0 RUN_WITHOUT_ENCODER 3", left.power + " " + left.mode + " " + left.modeChanges, "power switches the encoder off again");
        t.check("stdin:1: motor.set_velocity expects a finite velocity, got: inf", "motor.set_velocity(\"left\", math.exp(1000))");
        t.check("stdin:1: motor.set_velocity expects a number, got: nil", "motor.set_velocity(\"left\", nil)");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.velocity(\"right\")");

        t.check("{p = 10, i = 3, d = 0, f = 0}", "motor.pidf(\"left\")");
        t.check("{p = 20, i = 0, d = 0, f = 14.2}", "motor.set_pidf(\"left\", {f = 14.2, p = 20})");
        check("20.0 0.0 0.0 14.2 RUN_USING_ENCODER", left.pidf.p + " " + left.pidf.i + " " + left.pidf.d + " "
                + left.pidf.f + " " + left.pidfMode, "pidf is set on the velocity loop");
        t.check("{p = 20, i = 0, d = 0, f = 14.2}", "motor.pidf(\"left\")");
        t.check("stdin:1: motor.set_pidf expects the keys p, i, d and f, got: \"kp\"", "motor.set_pidf(\"left\", {kp = 1})");
        t.check("stdin:1: motor.set_pidf expects coefficients of 0 or more, got: -1", "motor.set_pidf(\"left\", {p = -1})");
        t.check("stdin:1: motor.set_pidf expects coefficients of 0 or more, got: nan", "motor.set_pidf(\"left\", {p = math.sqrt(-1)})");
        t.check("stdin:1: motor.set_pidf expects a number, got: \"x\"", "motor.set_pidf(\"left\", {p = \"x\"})");
        t.check("stdin:1: motor.set_pidf expects a table such as {p = 10, i = 3, d = 0, f = 14}, got: {1, 2, 3, 4}",
                "motor.set_pidf(\"left\", {1, 2, 3, 4})");
        check("20.0", String.valueOf(left.pidf.p), "a rejected pidf changes nothing");

        left.mode = DcMotor.RunMode.RUN_USING_ENCODER;
        left.modeChanges = 0;
        t.check("run_using_encoder", "motor.run_mode(\"left\")");
        t.check("stop_and_reset_encoder", "motor.set_run_mode(\"left\", \"stop_and_reset_encoder\")");
        check("STOP_AND_RESET_ENCODER 1", left.mode + " " + left.modeChanges, "run mode is set");
        t.check("stop_and_reset_encoder", "motor.run_mode(\"left\")");
        t.check("stop_and_reset_encoder", "motor.set_run_mode(\"left\", \"stop_and_reset_encoder\")");
        check("2", String.valueOf(left.modeChanges), "the same run mode is sent again");
        t.check("0.2", "motor.set_power(\"left\", 0.2)");
        check("RUN_WITHOUT_ENCODER 3", left.mode + " " + left.modeChanges, "power switches out of a reset");
        t.check("run_without_encoder", "motor.run_mode(\"left\")");
        t.check("run_using_encoder", "motor.set_run_mode(\"left\", \"run_using_encoder\")");
        t.check("0", "motor.set_power(\"left\", 0)");
        check("RUN_WITHOUT_ENCODER 5", left.mode + " " + left.modeChanges, "power switches after set_run_mode");
        t.check("run_without_encoder", "motor.set_run_mode(\"left\", \"run_without_encoder\")");
        t.check("0", "motor.set_power(\"left\", 0)");
        check("6", String.valueOf(left.modeChanges), "set_run_mode keeps the cache in step");
        left.mode = DcMotor.RunMode.RUN_TO_POSITION;
        t.check("run_to_position", "motor.run_mode(\"left\")");
        t.check("stdin:1: motor.set_run_mode needs a target first: call motor.set_target_position",
                "motor.set_run_mode(\"left\", \"run_to_position\")");
        t.check("stdin:1: motor.set_run_mode expects \"run_without_encoder\", \"run_using_encoder\", "
                + "\"run_to_position\" or \"stop_and_reset_encoder\", got: \"RUN_USING_ENCODER\"",
                "motor.set_run_mode(\"left\", \"RUN_USING_ENCODER\")");
        check("RUN_TO_POSITION", String.valueOf(left.mode), "a rejected run mode changes nothing");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.run_mode(\"right\")");

        t.check("0", "motor.target_position(\"left\")");
        t.check("300", "motor.set_target_position(\"left\", 300)");
        check("300", String.valueOf(left.targetPosition), "target position is set");
        t.check("300", "motor.target_position(\"left\")");
        t.check("-807", "motor.set_target_position(\"left\", -1.5 * 537.7)");
        check("-807", String.valueOf(left.targetPosition), "target position is rounded");
        t.check("stdin:1: motor.set_target_position expects a position in encoder ticks, got: nan",
                "motor.set_target_position(\"left\", math.sqrt(-1))");
        t.check("stdin:1: motor.set_target_position expects a position in encoder ticks, got: 10000000000",
                "motor.set_target_position(\"left\", 1e10)");
        t.check("stdin:1: motor.set_target_position expects a number, got: nil", "motor.set_target_position(\"left\", nil)");
        check("-807", String.valueOf(left.targetPosition), "a rejected target position changes nothing");
        left.currentPosition = 1234;
        t.check("1234", "motor.current_position(\"left\")");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.current_position(\"right\")");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.set_target_position(\"right\", 10)");

        left.modeChanges = 0;
        t.check("run_to_position", "motor.set_run_mode(\"left\", \"run_to_position\")");
        check("RUN_TO_POSITION 1", left.mode + " " + left.modeChanges, "run to position after a target");
        t.check("0.3", "motor.set_power(\"left\", 0.3)");
        t.check("400", "motor.set_velocity(\"left\", 400)");
        check("RUN_TO_POSITION 1 0.30 400.0", left.mode + " " + left.modeChanges + " " + powers(left)
                + " " + left.velocity, "power and velocity keep run to position");
        t.check("run_using_encoder", "motor.set_run_mode(\"left\", \"run_using_encoder\")");
        t.check("0", "motor.set_power(\"left\", 0)");
        check("RUN_WITHOUT_ENCODER 3", left.mode + " " + left.modeChanges, "power switches again after leaving it");

        t.check("forward", "motor.direction(\"left\")");
        t.check("reverse", "motor.set_direction(\"left\", \"reverse\")");
        t.check("reverse", "motor.direction(\"left\")");
        t.check("forward", "motor.set_direction(\"left\", \"forward\")");
        t.check("forward", "motor.direction(\"left\")");

        t.check("brake", "motor.zero_power_behavior(\"left\")");
        t.check("float", "motor.set_zero_power_behavior(\"left\", \"float\")");
        check("FLOAT", String.valueOf(left.zeroPowerBehavior), "zero power behavior is set");
        t.check("float", "motor.zero_power_behavior(\"left\")");
        t.check("brake", "motor.set_zero_power_behavior(\"left\", \"brake\")");
        t.check("brake", "motor.zero_power_behavior(\"left\")");
        t.check("stdin:1: motor.set_zero_power_behavior expects \"brake\" or \"float\", got: \"coast\"",
                "motor.set_zero_power_behavior(\"left\", \"coast\")");
        check("BRAKE", String.valueOf(left.zeroPowerBehavior), "a rejected zero power behavior changes nothing");
        left.zeroPowerBehavior = DcMotor.ZeroPowerBehavior.UNKNOWN;
        t.check("unknown", "motor.zero_power_behavior(\"left\")");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.set_zero_power_behavior(\"right\", \"brake\")");

        t.check("stdin:1: motor.set_power expects a power from -1 to 1, got: 1.5", "motor.set_power(\"left\", 1.5)");
        t.check("stdin:1: motor.set_power expects a power from -1 to 1, got: nan", "motor.set_power(\"left\", math.sqrt(-1))");
        t.check("0", "motor.power(\"left\")");
        t.check("stdin:1: motor.set_power expects a number, got: \"fast\"", "motor.set_power(\"left\", \"fast\")");
        t.check("stdin:1: motor.set_direction expects \"forward\" or \"reverse\", got: \"backward\"",
                "motor.set_direction(\"left\", \"backward\")");
        t.check("stdin:1: No motor named \"right\" in the robot configuration", "motor.set_power(\"right\", 0.5)");
        t.check("stdin:1: No motor named \"arm servo\" in the robot configuration", "motor.power(\"arm servo\")");
        t.check("stdin:1: motor.power expects a motor name as a string, got: 1", "motor.power(1)");
        t.check("stdin:1: motor.set_power expects 2 arguments, got 1", "motor.set_power(\"left\")");

        // The motor test program from the manual, one round at a time.
        FakeMotor motor = new FakeMotor();
        t.devices.put("motor", motor);
        t.check("", TEST_MOTOR);
        Gamepad prev = new Gamepad();
        Gamepad pad = new Gamepad();
        t.opMode.gamepad1 = prev;
        t.opMode.gamepad2 = pad;
        pad.dpad_up = true;
        pad.b = true;
        pad.right_trigger = 0.3f;
        t.check("", "step(gamepad(1), gamepad(2))");
        check("0.11 REVERSE", String.format("%.2f", motor.power) + " " + motor.direction, "example runs the motor");
        t.check("", "step(gamepad(2), gamepad(2))");
        check("0.11", String.format("%.2f", motor.power), "a held button counts once");
        pad.right_trigger = 0;
        t.check("", "step(gamepad(2), gamepad(2))");
        check("0.0", String.valueOf(motor.power), "releasing the trigger stops the motor");

        // Driver control from the Examples page.
        FakeMotor lf = new FakeMotor();
        FakeMotor rf = new FakeMotor();
        FakeMotor lb = new FakeMotor();
        FakeMotor rb = new FakeMotor();
        t.devices.put("front_left_drive", lf);
        t.devices.put("front_right_drive", rf);
        t.devices.put("back_left_drive", lb);
        t.devices.put("back_right_drive", rb);
        t.check("", MECANUM_DRIVE);
        t.check("", "motor.set_direction(\"front_left_drive\", \"reverse\")\n"
                + "motor.set_direction(\"back_left_drive\", \"reverse\")\n"
                + "motor.set_direction(\"front_right_drive\", \"forward\")\n"
                + "motor.set_direction(\"back_right_drive\", \"forward\")");
        lf.zeroPowerBehavior = DcMotor.ZeroPowerBehavior.FLOAT;
        rb.zeroPowerBehavior = DcMotor.ZeroPowerBehavior.FLOAT;
        t.check("", "motor.set_zero_power_behavior(\"front_left_drive\", \"brake\")\n"
                + "motor.set_zero_power_behavior(\"front_right_drive\", \"brake\")\n"
                + "motor.set_zero_power_behavior(\"back_left_drive\", \"brake\")\n"
                + "motor.set_zero_power_behavior(\"back_right_drive\", \"brake\")");
        check("BRAKE BRAKE BRAKE BRAKE", lf.zeroPowerBehavior + " " + rf.zeroPowerBehavior + " " + lb.zeroPowerBehavior
                + " " + rb.zeroPowerBehavior, "all four wheels brake");
        t.check("{0.3, 0.3, 0.3, 0.3}", "mecanum_drive(0.3, 0, 0)");
        check("REVERSE FORWARD REVERSE FORWARD", lf.direction + " " + rf.direction + " " + lb.direction + " " + rb.direction,
                "the left motors are reversed");
        check("0.30 0.30 0.30 0.30", powers(lf, rf, lb, rb), "forward");
        t.check("{0.3, -0.3, -0.3, 0.3}", "mecanum_drive(0, 0.3, 0)");
        check("0.30 -0.30 -0.30 0.30", powers(lf, rf, lb, rb), "strafe right");
        t.check("{0.3, -0.3, 0.3, -0.3}", "mecanum_drive(0, 0, 0.3)");
        check("0.30 -0.30 0.30 -0.30", powers(lf, rf, lb, rb), "turn right");
        t.check("{1, 0, 0, 1}", "mecanum_drive(1, 1, 0)");
        check("1.00 0.00 0.00 1.00", powers(lf, rf, lb, rb), "diagonal is scaled to 1");
        t.check("{0, 0, 0, 0}", "mecanum_drive(0, 0, 0)");
        check("0.00 0.00 0.00 0.00", powers(lf, rf, lb, rb), "stop");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
