package secondmoon;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Reads RobotSimulator's simulated Pinpoint while the mecanum drivetrain moves,
 * with time stepped by hand. Run: java -cp build/classes secondmoon.SimPinpointTest
 */
public final class SimPinpointTest {
    private static int failures;
    private static int count;

    private final SimMotorTest.StepClock clock = new SimMotorTest.StepClock();
    private final StringWriter out = new StringWriter();
    private final Repl repl;

    private SimPinpointTest() {
        SimRobot drivetrain = new SimRobot(new SimBattery(12, Double.POSITIVE_INFINITY, 0), clock); // no sag or drain, for numbers worked out by hand
        Env globals = new Lua().createGlobals();
        com.qualcomm.robotcore.eventloop.opmode.OpMode opMode = RobotSimulator.createOpMode(drivetrain);
        MotorModule.install(globals, opMode);
        PinpointModule.install(globals, opMode);
        repl = new Lua().newRepl(globals, new PrintWriter(out));
        // Same powers as mecanum_drive in the docs, without the scaling.
        feed("motor.set_direction(\"front_left_drive\", \"reverse\")"
                + " motor.set_direction(\"back_left_drive\", \"reverse\")");
        feed("function drive(f, s, r)\n"
                + "  motor.set_power(\"front_left_drive\", f + s + r)\n"
                + "  motor.set_power(\"front_right_drive\", f - s - r)\n"
                + "  motor.set_power(\"back_left_drive\", f - s + r)\n"
                + "  motor.set_power(\"back_right_drive\", f + s - r)\n"
                + "end");
        feed("function r(x) return math.floor(10 * x + 0.5) / 10 end");
        feed("function pose() local p = pinpoint.pose() return {r(p.x), r(p.y), r(math.deg(p.heading))} end");
    }

    private String feed(String line) {
        out.getBuffer().setLength(0);
        repl.feed(line);
        return out.toString().trim();
    }

    private void check(String expected, String line) {
        check(expected, feed(line), line);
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

    /**
     * How long to turn left at power 0.3 so that the robot ends up turned by
     * the given angle once it stops. The grip and the drag make this hard to
     * work out by hand, so it is found by turning a robot of its own.
     */
    private static double turnTime(double angle) {
        double low = 0;
        double high = 5;
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) / 2;
            SimMotorTest.StepClock clock = new SimMotorTest.StepClock();
            SimRobot robot = new SimRobot(new SimBattery(12, Double.POSITIVE_INFINITY, 0), clock);
            for (SimMotor m : robot.motors) {
                m.setPower(0.3); // the left motors are mounted the other way round, so the left wheels roll back
            }
            clock.seconds(mid);
            for (SimMotor m : robot.motors) {
                m.setPower(0);
            }
            clock.seconds(3);
            if (robot.heading() < angle) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low; // just short, so that a half turn reads 180, not -180
    }

    public static void main(String[] args) {
        SimPinpointTest t = new SimPinpointTest();
        t.check("ready", "pinpoint.status()");
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = -3, y_offset = -7}");
        t.check("{0, 0, 0}", "pose()");

        // Power 0.3 rolls 22.1 in/s; 3 s of driving and the stop cover 65.4 in, as in SimDrivetrainTest.
        t.feed("drive(0.3, 0, 0)");
        t.clock.seconds(3);
        t.check("{22.1, 0, 0}", "local v = pinpoint.velocity() return {r(v.x), r(v.y), r(v.heading)}");
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{65.4, 0, 0}", "pose()");
        t.check("{0, 0, 0}", "local v = pinpoint.velocity() return {r(v.x), r(v.y), r(v.heading)}");

        // Strafing left is +y.
        t.feed("drive(0, -0.3, 0)");
        t.clock.seconds(3);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{65.4, 65.4, 0}", "pose()");

        // A quarter turn left, then forward: now along +y.
        double quarterTurn = turnTime(Math.PI / 2);
        t.check("ready", "pinpoint.reset()");
        t.feed("drive(0, 0, -0.3)");
        t.clock.seconds(quarterTurn);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("90", "r(math.deg(pinpoint.pose().heading))");
        t.feed("drive(0.3, 0, 0)");
        t.clock.seconds(3);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{0, 65.4, 90}", "pose()");

        // A Y pod set the wrong way: strafing left reads as -y, as the docs describe.
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = -3, y_offset = -7, x_direction = \"forward\", y_direction = \"reverse\"}");
        t.feed("drive(0, 0, 0.3)"); // back to facing along x
        t.clock.seconds(quarterTurn);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("ready", "pinpoint.reset()");
        t.feed("drive(0, -0.3, 0)");
        t.clock.seconds(3);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{0, -65.4, 0}", "pose()");

        // Offsets of 0 track the point between the pods, 7 in behind and 3 in
        // to the right; a half turn on the spot moves it to twice that, ahead and left.
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = 0, y_offset = 0}");
        t.feed("drive(0, 0, -0.3)");
        t.clock.seconds(turnTime(Math.PI));
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{14, 6, 180}", "pose()");

        // The pods are 4-bar pods, so :swingarm counts them 1.5 times too far.
        t.check("ready", "pinpoint.init{pods = \"swingarm\", x_offset = -3, y_offset = -7}");
        t.feed("drive(0.3, 0, 0)");
        t.clock.seconds(3);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{98.1, 0, 0}", "pose()");
        // The 4-bar resolution in ticks per inch counts right again.
        t.check("ready", "pinpoint.init{pods = 505.3169, x_offset = -3, y_offset = -7}");
        t.feed("drive(0.3, 0, 0)");
        t.clock.seconds(3);
        t.feed("drive(0, 0, 0)");
        t.clock.seconds(3);
        t.check("{65.4, 0, 0}", "pose()");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
