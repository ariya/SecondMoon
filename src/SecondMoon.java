package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import java.io.IOException;

import secondmoon.BatteryModule;
import secondmoon.PublishModule;
import secondmoon.Env;
import secondmoon.GamepadModule;
import secondmoon.ImuModule;
import secondmoon.Language;
import secondmoon.Lua;
import secondmoon.MotorModule;
import secondmoon.PinpointModule;
import secondmoon.ReplServer;
import secondmoon.ServoModule;
import secondmoon.TelemetryModule;
import secondmoon.TimeModule;
import secondmoon.Version;

/**
 * Second Moon: a REPL for FTC robots.
 *
 * Select this OpMode on the Driver Hub and press INIT. From a laptop on
 * the robot's WiFi, open the notebook at http://ROBOT_IP:9002, or connect
 * with: nc ROBOT_IP 9001 (the address is shown on the Driver Hub telemetry).
 */
@TeleOp(name = "Second Moon", group = "Second Moon")
public class SecondMoon extends LinearOpMode {
    public static final int PORT = 9001;
    /** The notebook in a web browser. */
    public static final int WEB_PORT = 9002;

    /** How often the Driver Hub display is redrawn. */
    private static final long STATUS_MILLIS = 100;

    private final TelemetryModule telemetryModule = new TelemetryModule();
    private final PublishModule publishModule = new PublishModule();

    @Override
    public void runOpMode() {
        Language language = new Lua();
        Env globals = language.createGlobals();
        GamepadModule.install(globals, this);
        MotorModule.install(globals, this);
        ServoModule.install(globals, this);
        BatteryModule.install(globals, this);
        ImuModule.install(globals, this);
        PinpointModule.install(globals, this);
        telemetryModule.install(globals);
        publishModule.install(globals);
        ReplServer server = new ReplServer(language, globals, PORT, WEB_PORT);
        try {
            server.start();
        } catch (IOException e) {
            telemetry.addLine(Version.greeting(Version.COMMIT));
            telemetry.addData("Second Moon", "Cannot listen on port " + PORT + " or " + WEB_PORT + ": " + e.getMessage());
            telemetry.update();
            while (!isStopRequested()) {
                sleep(100);
            }
            return;
        }

        try {
            String address = ReplServer.preferredAddress(ReplServer.localAddresses());
            while (!isStarted() && !isStopRequested()) {
                showStatus(server, address);
                sleep(STATUS_MILLIS);
            }
            waitForStart();
            TimeModule.restart(globals);
            while (opModeIsActive()) {
                showStatus(server, address);
                sleep(STATUS_MILLIS);
            }
        } finally {
            server.stop();
            publishModule.stop();
        }
    }

    private void showStatus(ReplServer server, String address) {
        telemetryModule.setHeader(ReplServer.status(address, WEB_PORT, server.clientCount()));
        telemetryModule.render(telemetry);
        telemetry.update();
    }

    // @@SECONDMOON_SOURCES@@
}
