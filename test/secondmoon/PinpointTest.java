package secondmoon;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.HardwareMap;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.UnnormalizedAngleUnit;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Checks the pinpoint functions against a stand-in Pinpoint. Run: java -cp build/classes secondmoon.PinpointTest */
public final class PinpointTest {
    private static int failures;
    private static int count;

    /**
     * Keeps the pose in inches and radians, and only answers in those units, so
     * a wrong unit shows up as a failed check. update() copies the live values,
     * as the real driver reads them from the device; each update moves x by step
     * and the heading by turnStep.
     */
    static final class FakePinpoint extends GoBildaPinpointDriver {
        String setup = "";
        int resets;
        int updates;
        int calibratingUpdates;      // how many updates after a reset report CALIBRATING
        private int calibrating;
        DeviceStatus status = DeviceStatus.READY;
        double x, y, heading, velX, velY, velHeading, step, turnStep;
        private double readX, readY, readHeading, readVelX, readVelY, readVelHeading;
        private DeviceStatus readStatus = DeviceStatus.NOT_READY;

        @Override
        public void update() {
            updates++;
            x += step;
            heading += turnStep;
            readX = x;
            readY = y;
            readHeading = heading;
            readVelX = velX;
            readVelY = velY;
            readVelHeading = velHeading;
            readStatus = calibrating > 0 ? DeviceStatus.CALIBRATING : status;
            if (calibrating > 0) {
                calibrating--;
            }
        }

        @Override
        public void setOffsets(double xOffset, double yOffset, DistanceUnit unit) {
            setup += "offsets " + xOffset + " " + yOffset + " " + unit + "; ";
        }

        @Override
        public void setEncoderResolution(GoBildaOdometryPods pods) {
            setup += "pods " + pods + "; ";
        }

        @Override
        public void setEncoderResolution(double ticksPerUnit, DistanceUnit unit) {
            setup += "resolution " + ticksPerUnit + " " + unit + "; ";
        }

        @Override
        public void setEncoderDirections(EncoderDirection xEncoder, EncoderDirection yEncoder) {
            setup += "directions " + xEncoder + " " + yEncoder + "; ";
        }

        @Override
        public void resetPosAndIMU() {
            resets++;
            calibrating = calibratingUpdates;
            x = 0;
            y = 0;
            heading = 0;
        }

        @Override
        public DeviceStatus getDeviceStatus() {
            return readStatus;
        }

        @Override
        public double getPosX(DistanceUnit unit) {
            return inches(readX, unit);
        }

        @Override
        public double getPosY(DistanceUnit unit) {
            return inches(readY, unit);
        }

        @Override
        public double getHeading(AngleUnit unit) {
            return unit == AngleUnit.RADIANS ? readHeading : Double.NaN;
        }

        @Override
        public double getVelX(DistanceUnit unit) {
            return inches(readVelX, unit);
        }

        @Override
        public double getVelY(DistanceUnit unit) {
            return inches(readVelY, unit);
        }

        @Override
        public double getHeadingVelocity(UnnormalizedAngleUnit unit) {
            return unit == UnnormalizedAngleUnit.RADIANS ? readVelHeading : Double.NaN;
        }

        private static double inches(double value, DistanceUnit unit) {
            return unit == DistanceUnit.INCH ? value : Double.NaN;
        }
    }

    private final Map<String, Object> devices = new HashMap<String, Object>();
    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private PinpointTest() {
        opMode.hardwareMap = new HardwareMap() {
            @Override
            public <T> T tryGet(Class<? extends T> type, String name) {
                Object device = devices.get(name);
                return type.isInstance(device) ? type.cast(device) : null;
            }
        };
        Env globals = new Lua().createGlobals();
        PinpointModule.install(globals, opMode);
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
        PinpointTest t = new PinpointTest();
        String notSetUp = "stdin:1: The Pinpoint is not set up: first call pinpoint.init";
        String noDevice = "stdin:1: No Pinpoint named \"pinpoint\" in the robot configuration";

        t.check("not_configured", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6}");
        t.check("not_configured", "pinpoint.status()");
        // Even after pinpoint.init, reading names the missing device.
        t.check(noDevice, "pinpoint.pose()");
        t.check(noDevice, "pinpoint.velocity()");
        t.check(noDevice, "pinpoint.reset()");
        FakePinpoint p = new FakePinpoint();
        t.devices.put("pinpoint", p);
        t.check(notSetUp, "pinpoint.pose()");
        t.check(notSetUp, "pinpoint.velocity()");
        t.check(notSetUp, "pinpoint.reset()");

        // Status works before pinpoint.init, to check the wiring.
        t.check("ready", "pinpoint.status()");
        p.status = GoBildaPinpointDriver.DeviceStatus.FAULT_X_POD_NOT_DETECTED;
        t.check("fault_x_pod_not_detected", "pinpoint.status()");
        p.status = GoBildaPinpointDriver.DeviceStatus.READY;
        t.check("stdin:1: pinpoint.status expects 0 arguments, got 1", "pinpoint.status(1)");

        t.check("stdin:1: pinpoint.init expects pods as \"swingarm\", \"4_bar\" or encoder ticks per inch, got: \"odometry\"",
                "pinpoint.init{pods = \"odometry\", x_offset = -3.3, y_offset = -6.6}");
        t.check("stdin:1: pinpoint.init expects pods as \"swingarm\", \"4_bar\" or encoder ticks per inch, got: -500",
                "pinpoint.init{pods = -500, x_offset = -3.3, y_offset = -6.6}");
        t.check("stdin:1: pinpoint.init expects x_offset as a finite number, got: \"3\"", "pinpoint.init{pods = \"4_bar\", x_offset = \"3\", y_offset = -6.6}");
        t.check("stdin:1: pinpoint.init expects y_offset as a finite number, got: nan", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = math.sqrt(-1)}");
        t.check("stdin:1: pinpoint.init expects x_direction as \"forward\" or \"reverse\", got: \"reversed\"",
                "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6, x_direction = \"reversed\", y_direction = \"forward\"}");
        t.check("stdin:1: pinpoint.init expects y_offset as a finite number, got: nil", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3}");
        t.check("stdin:1: pinpoint.init expects pods as \"swingarm\", \"4_bar\" or encoder ticks per inch, got: nil",
                "pinpoint.init{x_offset = -3.3, y_offset = -6.6}");
        t.check("stdin:1: pinpoint.init expects the keys pods, x_offset, y_offset, x_direction and y_direction, got: \"x_dir\"",
                "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6, x_dir = \"reverse\"}");
        t.check("stdin:1: pinpoint.init expects a table such as {pods = \"4_bar\", x_offset = -3, y_offset = -7}, got: \"4_bar\"",
                "pinpoint.init(\"4_bar\", -3.3, -6.6)");
        check("", p.setup, "nothing sent to the Pinpoint after a bad pinpoint.init");
        t.check(notSetUp, "pinpoint.pose()");

        p.x = 5;
        t.check("ready", "pinpoint.init{pods = \"swingarm\", x_offset = -3.3, y_offset = -6.6}");
        check("offsets -3.3 -6.6 INCH; pods goBILDA_SWINGARM_POD; directions FORWARD FORWARD; ", p.setup, "swingarm setup");
        check("1", String.valueOf(p.resets), "pinpoint.init resets the pose");
        t.check("{x = 0, y = 0, heading = 0}", "pinpoint.pose()");

        p.setup = "";
        t.check("ready", "pinpoint.init{pods = \"4-bar\", x_offset = 2, y_offset = 0, x_direction = \"reverse\", y_direction = \"forward\"}");
        check("offsets 2.0 0.0 INCH; pods goBILDA_4_BAR_POD; directions REVERSED FORWARD; ", p.setup, "4-bar setup");
        p.setup = "";
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = 0, y_offset = 0, y_direction = \"reverse\"}");
        check("offsets 0.0 0.0 INCH; pods goBILDA_4_BAR_POD; directions FORWARD REVERSED; ", p.setup, "one direction, the other forward");
        p.setup = "";
        t.check("ready", "pinpoint.init{pods = 508, x_offset = 0, y_offset = 0, x_direction = \"forward\", y_direction = \"reverse\"}");
        check("offsets 0.0 0.0 INCH; resolution 20.0 MM; directions FORWARD REVERSED; ", p.setup, "custom pods, in ticks per mm");

        // pinpoint.init waits for the IMU calibration, then returns the status.
        p.calibratingUpdates = 3;
        int before = p.updates;
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6}");
        check("4", String.valueOf(p.updates - before), "pinpoint.init polls until the calibration is done");
        p.status = GoBildaPinpointDriver.DeviceStatus.FAULT_Y_POD_NOT_DETECTED;
        t.check("fault_y_pod_not_detected", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6}");
        p.status = GoBildaPinpointDriver.DeviceStatus.READY;
        // A calibration that never ends gives up after the timeout.
        p.calibratingUpdates = Integer.MAX_VALUE;
        long started = System.nanoTime();
        t.check("calibrating", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6}");
        long waited = (System.nanoTime() - started) / 1000000;
        check("true", String.valueOf(waited >= PinpointModule.CALIBRATION_TIMEOUT_MILLIS && waited < 3000),
                "pinpoint.init gives up after the timeout: " + waited + " ms");
        p.calibratingUpdates = 0;
        t.check("ready", "pinpoint.init{pods = \"4_bar\", x_offset = -3.3, y_offset = -6.6}");

        p.x = 12.5;
        p.y = -3.25;
        p.heading = 0.5;
        t.check("{x = 12.5, y = -3.25, heading = 0.5}", "pinpoint.pose()");
        t.check("12.5", "pinpoint.pose().x");
        t.check("stdin:1: pinpoint.pose expects 0 arguments, got 1", "pinpoint.pose(1)");

        p.velX = 30;
        p.velY = -2;
        p.velHeading = 7;      // faster than half a turn a second: not wrapped
        t.check("{x = 30, y = -2, heading = 7}", "pinpoint.velocity()");

        int resets = p.resets;
        t.check("ready", "pinpoint.reset()");
        check(String.valueOf(resets + 1), String.valueOf(p.resets), "pinpoint.reset");
        // Like pinpoint.init, it waits for the IMU calibration, then returns the status.
        p.calibratingUpdates = 3;
        int beforeReset = p.updates;
        t.check("ready", "pinpoint.reset()");
        check("4", String.valueOf(p.updates - beforeReset), "pinpoint.reset polls until the calibration is done");
        p.calibratingUpdates = 0;
        p.status = GoBildaPinpointDriver.DeviceStatus.FAULT_X_POD_NOT_DETECTED;
        t.check("fault_x_pod_not_detected", "pinpoint.reset()");
        p.status = GoBildaPinpointDriver.DeviceStatus.READY;
        t.check("{x = 0, y = 0, heading = 0}", "pinpoint.pose()");

        // docs/robot/pinpoint.md, Distance to a point.
        p.x = 10;
        p.y = 20;
        t.check("", "-- How far the robot is from the point x, y on the field, in inches.\n"
                + "function distance_to(x, y)\n"
                + "  local pose = pinpoint.pose()\n"
                + "  return math.sqrt((x - pose.x) ^ 2 + (y - pose.y) ^ 2)\n"
                + "end");
        t.check("5", "distance_to(13, 24)");

        // docs/robot/pinpoint.md, Driving a distance; each pose read moves the robot 5 inches.
        t.check("", "function mecanum_drive(forward, strafe, rotate) return {forward, strafe, rotate} end");
        t.check("", "-- Drives forward until the robot has gone inches.\n"
                + "function drive_forward(inches)\n"
                + "  local start = pinpoint.pose()\n"
                + "  while distance_to(start.x, start.y) < inches do\n"
                + "    mecanum_drive(0.3, 0, 0)\n"
                + "    time.sleep(0.02)\n"
                + "  end\n"
                + "  return mecanum_drive(0, 0, 0)\n"
                + "end");
        p.step = 5;
        int updates = p.updates;
        t.check("{0, 0, 0}", "drive_forward(24)");
        check("6", String.valueOf(p.updates - updates), "drive_forward reads the start, then the pose until it passes 24 inches");
        p.step = 0;

        // docs/robot/pinpoint.md, Setup: print_pose prints until task.stop.
        t.check("", "function print_pose()\n  while true do\n    print(pinpoint.pose())\n    time.sleep(0.1)\n  end\nend");
        p.x = 1.5;
        p.y = 0;
        p.heading = 0;
        t.buffer.getBuffer().setLength(0);
        t.repl.feed("task.start(print_pose) time.sleep(0.25) return task.stop()");
        String printed = t.buffer.toString().trim();
        check("true", String.valueOf(printed.startsWith("{x = 1.5, y = 0, heading = 0}\n{x = 1.5, y = 0, heading = 0}\n")
                && printed.endsWith("\ntrue")), "print_pose prints the pose until task.stop: " + printed);
        int stopped = p.updates;
        Thread.sleep(250);
        check(String.valueOf(stopped), String.valueOf(p.updates), "print_pose reads nothing after task.stop");

        // docs/robot/pinpoint.md, Checking the offsets; between pose reads, the robot turns 1 radian.
        t.check("", "function check_offsets()\n"
                + "  while true do\n"
                + "    local p = pinpoint.pose()\n"
                + "    print(string.format(\"x %.2f  y %.2f  heading %.0f°\", p.x, p.y, math.deg(p.heading)))\n"
                + "    if math.abs(p.heading) >= 3.1 then break end    -- until about 178° (pi is 180°)\n"
                + "    time.sleep(0.1)\n"
                + "  end\n"
                + "end");
        p.x = 0.5;
        p.y = -0.25;
        p.heading = 0;
        p.turnStep = 1;
        t.check("x 0.50  y -0.25  heading 57°\nx 0.50  y -0.25  heading 115°\n"
                + "x 0.50  y -0.25  heading 172°\nx 0.50  y -0.25  heading 229°", "check_offsets()");
        p.turnStep = 0;

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
