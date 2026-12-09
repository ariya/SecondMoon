package secondmoon;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Drives RobotSimulator's mecanum drivetrain with the mecanum_drive function from
 * the docs, with time stepped by hand. Run: java -cp build/classes secondmoon.SimDrivetrainTest
 */
public final class SimDrivetrainTest {
    private static int failures;
    private static int count;

    // From docs/examples/mecanum-drive.md.
    private static final String MECANUM_DRIVE =
            "function mecanum_drive(forward, strafe, rotate)\n"
            + "  local d = math.max(math.abs(forward) + math.abs(strafe) + math.abs(rotate), 1)\n"
            + "  local front_left  = (forward + strafe + rotate) / d\n"
            + "  local front_right = (forward - strafe - rotate) / d\n"
            + "  local back_left   = (forward - strafe + rotate) / d\n"
            + "  local back_right  = (forward + strafe - rotate) / d\n"
            + "  motor.set_power(\"front_left_drive\", front_left)\n"
            + "  motor.set_power(\"front_right_drive\", front_right)\n"
            + "  motor.set_power(\"back_left_drive\", back_left)\n"
            + "  motor.set_power(\"back_right_drive\", back_right)\n"
            + "  return {front_left, front_right, back_left, back_right}\n"
            + "end\n"
            + "motor.set_direction(\"front_left_drive\", \"reverse\")\n"
            + "motor.set_direction(\"back_left_drive\", \"reverse\")\n";

    private final SimMotorTest.StepClock clock = new SimMotorTest.StepClock();
    private final SimRobot drivetrain;
    private final StringWriter out = new StringWriter();
    private final Repl repl;

    private SimDrivetrainTest() {
        drivetrain = new SimRobot(new SimBattery(12, Double.POSITIVE_INFINITY, 0), clock); // no sag or drain, for numbers worked out by hand
        Env globals = new Lua().createGlobals();
        com.qualcomm.robotcore.eventloop.opmode.OpMode opMode = RobotSimulator.createOpMode(drivetrain);
        MotorModule.install(globals, opMode);
        ImuModule.install(globals, opMode);
        repl = new Lua().newRepl(globals, new PrintWriter(out));
        repl.feed(MECANUM_DRIVE);
        repl.feed("imu.init{logo = \"up\", usb = \"backward\"}");
    }

    private String feed(String line) {
        out.getBuffer().setLength(0);
        repl.feed(line);
        return out.toString().trim();
    }

    /** Runs a move for some seconds, stops, and lets the robot coast to rest. */
    private void move(String forwardStrafeRotate, double seconds) {
        feed("mecanum_drive(" + forwardStrafeRotate + ")");
        clock.seconds(seconds);
        feed("mecanum_drive(0, 0, 0)");
        clock.seconds(3);
    }

    /** The pose as "x y heading°", rounded, with -0 shown as 0. */
    private String pose() {
        double[] p = drivetrain.pose();
        return round(p[0], 10) + " " + round(p[1], 10) + " " + (long) round(Math.toDegrees(p[2]), 1);
    }

    /** Rounded to 1/scale, without the -0.0 a tiny negative leaves. */
    private static double round(double x, double scale) {
        return Math.round(x * scale) / scale + 0.0;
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

    public static void main(String[] args) {
        SimDrivetrainTest t = new SimDrivetrainTest();
        // At power 0.3 a wheel aims for 0.3 * 7.25 turns/s * 12.87 in * 0.92 = 25.8 in/s,
        // but the drag holds it 30 in/s² * 0.12 s = 3.6 in/s below that: 22.1 in/s.
        // Starting and stopping about cancel out, so 3 s of driving covers a
        // little less than 3 s worth: 65.4 in.
        t.move("0.3, 0, 0", 3);
        check("65.4 0.0 0", t.pose(), "forward");
        check("0", t.feed("imu.yaw()"), "driving straight does not turn");
        t.move("0, 0.3, 0", 3);
        check("65.4 -65.4 0", t.pose(), "strafe right");
        t.move("-0.3, 0, 0", 3);
        t.move("0, -0.3, 0", 3);
        check("0.0 0.0 0", t.pose(), "a square ends where it started");

        // A positive rotate turns right (clockwise), so the heading goes down.
        // The wheels roll about 44 in in 2 s, on a circle of radius 12 in (7 + 5),
        // so 209 degrees.
        t.move("0, 0, 0.3", 2);
        check("0.0 0.0 -209", t.pose(), "turn on the spot");
        check("151", t.feed("math.floor(math.deg(imu.yaw()) + 0.5)"), "imu.yaw wraps to -180..180");
        check("", t.feed("imu.reset_yaw()"), "reset yaw");
        check("0", t.feed("imu.yaw()"), "yaw is 0 after reset");

        check("0", t.feed("motor.velocity(\"front_left_drive\")"), "no encoder: velocity reads 0");
        t.feed("motor.set_power(\"front_left_drive\", 0.5)");
        t.clock.seconds(1);
        check("0", t.feed("motor.current_position(\"front_left_drive\")"), "no encoder: position reads 0");
        check("0.5", t.feed("motor.power(\"front_left_drive\")"), "power still reads back");
        t.feed("motor.set_power(\"front_left_drive\", 0)");

        // Floating, the wheels coast instead of braking, but the drag still stops the robot soon: 2.4 in more.
        t.clock.seconds(3);
        double[] start = t.drivetrain.pose();
        t.feed("motor.set_zero_power_behavior(\"front_left_drive\", \"float\")"
                + " motor.set_zero_power_behavior(\"front_right_drive\", \"float\")"
                + " motor.set_zero_power_behavior(\"back_left_drive\", \"float\")"
                + " motor.set_zero_power_behavior(\"back_right_drive\", \"float\")");
        t.move("0.3, 0, 0", 3);
        double[] end = t.drivetrain.pose();
        check("67.8", String.valueOf(round(Math.hypot(end[0] - start[0], end[1] - start[1]), 10)), "floats further");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
