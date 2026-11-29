package secondmoon;

import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.YawPitchRollAngles;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Checks the imu functions against a stand-in IMU. Run: java -cp build/classes secondmoon.ImuTest */
public final class ImuTest {
    private static int failures;
    private static int count;

    /** Reports the angles a test sets; resetYaw makes the current heading 0. */
    static final class FakeImu implements IMU {
        RevHubOrientationOnRobot orientation;
        boolean initializes = true;
        double heading;
        double yawOffset;
        double pitch;
        double roll;

        @Override
        public boolean initialize(Parameters parameters) {
            orientation = (RevHubOrientationOnRobot) parameters.imuOrientationOnRobot;
            return initializes;
        }

        @Override
        public void resetYaw() {
            yawOffset = heading;
        }

        @Override
        public YawPitchRollAngles getRobotYawPitchRollAngles() {
            return new YawPitchRollAngles(AngleUnit.RADIANS, heading - yawOffset, pitch, roll, 0);
        }
    }

    private final Map<String, Object> devices = new HashMap<String, Object>();
    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private ImuTest() {
        opMode.hardwareMap = new HardwareMap() {
            @Override
            public <T> T tryGet(Class<? extends T> type, String name) {
                Object device = devices.get(name);
                return type.isInstance(device) ? type.cast(device) : null;
            }
        };
        Env globals = new Lua().createGlobals();
        ImuModule.install(globals, opMode);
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
        ImuTest t = new ImuTest();
        String notSetUp = "stdin:1: The IMU is not set up: first call imu.init with the way the hub is mounted, e.g. imu.init{logo = \"up\", usb = \"backward\"}";

        t.check("stdin:1: No IMU named \"imu\" in the robot configuration", "imu.init{logo = \"up\", usb = \"backward\"}");
        FakeImu imu = new FakeImu();
        t.devices.put("imu", imu);
        t.check(notSetUp, "imu.angles()");
        t.check(notSetUp, "imu.reset_yaw()");
        t.check(notSetUp, "imu.yaw()");

        t.check("stdin:1: imu.init expects logo as \"up\", \"down\", \"left\", \"right\", \"forward\" or \"backward\", got: \"top\"",
                "imu.init{logo = \"top\", usb = \"backward\"}");
        t.check("stdin:1: imu.init expects usb as \"up\", \"down\", \"left\", \"right\", \"forward\" or \"backward\", got: 5",
                "imu.init{logo = \"up\", usb = 5}");
        t.check("stdin:1: imu.init expects the logo and the USB port to face different axes, got: \"up\" and \"down\"",
                "imu.init{logo = \"up\", usb = \"down\"}");
        t.check(notSetUp, "imu.angles()");
        imu.initializes = false;
        t.check("stdin:1: imu.init could not initialize the IMU", "imu.init{logo = \"up\", usb = \"backward\"}");
        t.check(notSetUp, "imu.angles()");
        imu.initializes = true;
        t.check("", "imu.init{logo = \"left\", usb = \"forward\"}");
        check("LEFT FORWARD", imu.orientation.logo + " " + imu.orientation.usb, "orientation passed to the IMU");
        // Named arguments, so a swapped or misspelled one is not taken silently.
        String table = "stdin:1: imu.init expects a table such as {logo = \"up\", usb = \"backward\"}, got: ";
        t.check(table + "\"up\"", "imu.init(\"up\", \"backward\")");
        t.check(table + "nil", "imu.init()");
        t.check(table + "{\"up\", \"backward\"}", "imu.init({\"up\", \"backward\"})");
        t.check("stdin:1: imu.init expects 1 argument, got 2", "imu.init({logo = \"up\", usb = \"backward\"}, 1)");
        t.check("stdin:1: imu.init expects the keys logo and usb, got: \"lgo\"", "imu.init{lgo = \"up\", usb = \"backward\"}");
        t.check("stdin:1: imu.init expects usb as \"up\", \"down\", \"left\", \"right\", \"forward\" or \"backward\", got: nil",
                "imu.init{logo = \"up\"}");

        imu.heading = 0.5;
        imu.pitch = -0.25;
        imu.roll = 0.125;
        t.check("{yaw = 0.5, pitch = -0.25, roll = 0.125}", "imu.angles()");
        t.check("0.5", "imu.angles().yaw");
        t.check("0.5", "imu.yaw()");
        t.check("-0.25", "imu.pitch()");
        t.check("0.125", "imu.roll()");
        t.check("stdin:1: imu.roll expects 0 arguments, got 1", "imu.roll(1)");
        t.check("", "imu.reset_yaw()");
        t.check("{yaw = 0, pitch = -0.25, roll = 0.125}", "imu.angles()");
        imu.heading = 0.5 + Math.PI / 2;
        t.check("1.5707963267949", "imu.angles().yaw");
        t.check("90", "math.deg(imu.angles().yaw)");
        t.check("stdin:1: imu.angles expects 0 arguments, got 1", "imu.angles(\"imu\")");

        // docs/robot/imu.md, Turn to a heading.
        imu.heading = 0.5 + 1.5;           // a yaw of 1.5
        t.check("", "-- Rotate power that turns the robot towards heading, in radians.\n"
                + "function turn_power(heading)\n"
                + "  return 0.6 * math.clamp(math.wrap_radians(imu.angles().yaw - heading), -1, 1)\n"
                + "end");
        t.check("0.3", "turn_power(1)");
        t.check("0.6", "turn_power(-1)");
        t.check("-0.6", "turn_power(-2.5)");     // the short way round is to the left
        t.check("0.3", "turn_power(math.rad(57.29577951308232))");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
