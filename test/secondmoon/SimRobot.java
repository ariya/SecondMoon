package secondmoon;

import com.qualcomm.robotcore.hardware.VoltageSensor;

/**
 * The simulated robot of RobotSimulator: the battery, the Flywheel, the intake and transfer, and a mecanum
 * drivetrain with the pose it drives. Every motor runs from the one battery, so
 * they all advance together, in steps of STEP_SECONDS: the motors move, their
 * current drains the battery, and the robot moves with its wheels. The wheels
 * do not slip, so their speeds follow from the robot's, with the usual
 * mecanum kinematics. Each drive motor pulls its wheel toward the speed it is
 * commanded, as a first-order response, and the four pulls together speed up
 * the robot, forward, sideways and around. Alone, a wheel would follow its
 * motor's time constant, but the robot turns faster than it drives (see
 * TURN_LAG). The drive motors have no encoders, since driving is done by power.
 *
 * The pose is in inches and radians, as the Pinpoint reports it: x forward and
 * y to the left of where the robot started, heading counterclockwise.
 */
final class SimRobot {
    /** Launches the game artifacts. */
    static final String SHOOTER = "shooter";
    /** Picks up the game artifacts. */
    static final String INTAKE = "intake";
    /** Moves the game artifacts to the flywheel. */
    static final String TRANSFER = "transfer";
    /** The drive motors, named as in the docs' mecanum example: front left, front right, back left, back right. */
    static final String[] NAMES = {"front_left_drive", "front_right_drive", "back_left_drive", "back_right_drive"};
    /** A goBILDA 104 mm mecanum wheel. */
    static final double WHEEL_CIRCUMFERENCE = Math.PI * 104 / 25.4;
    /** Half the distances between the left and right wheels, and between the front and back wheels. */
    static final double HALF_TRACK = 7;
    static final double HALF_WHEELBASE = 5;
    /** How far the wheels roll for each radian the robot turns on the spot. */
    static final double TURN_RADIUS = HALF_TRACK + HALF_WHEELBASE;
    /**
     * The rollers and the weight of the robot hold the wheels to this part of
     * the motors' free speed. With the constants here, a robot on a 12.7 V
     * battery drives, brakes and turns as a real one measured with the Drive
     * Limits example: about 82 in/s, 90% of that after 0.65 s, about 19 in
     * to stop from full speed, and 7 rad/s.
     */
    static final double ROLLING = 0.92;
    /**
     * Most of the robot's weight is close to its center, so a turn speeds up
     * and slows down faster than a drive: with this part of the time constant.
     */
    static final double TURN_LAG = 0.55;
    /**
     * The tires can only push so hard before they slip, so a wheel cannot
     * speed up or slow down the robot faster than this, in in/s². This is why
     * a real robot speeds up at an almost steady rate, then levels off sharply.
     */
    static final double GRIP = 155;
    /**
     * The rollers and the bearings always slow the robot down by this much, in
     * in/s². This is why a real robot brakes harder than it speeds up.
     */
    static final double DRAG = 30;
    /** Small enough that the robot follows a curve when it drives and turns at once. */
    static final double STEP_SECONDS = 0.005;

    final SimBattery battery;
    final SimMotor shooter;
    final SimMotor intake;
    final SimMotor transfer;
    final SimMotor[] motors = new SimMotor[4];
    private final SimMotor.Clock clock;
    private SimPinpoint pinpoint;
    private long lastNanos;
    private double x;
    private double y;
    private double heading;
    /** In inches and radians per second. */
    private double forwardSpeed;
    private double leftSpeed;
    private double turnSpeed;

    SimRobot(final SimBattery battery, SimMotor.Clock clock) {
        this.battery = battery;
        this.clock = clock;
        // The voltage the motors see within a step, without advancing the robot again.
        VoltageSensor terminals = new VoltageSensor() {
            @Override
            public double getVoltage() {
                return battery.volts();
            }
        };
        shooter = SimMotor.flywheel(terminals, clock, this);
        intake = SimMotor.roller(terminals, clock, this);
        transfer = SimMotor.roller(terminals, clock, this);
        for (int i = 0; i < 4; i++) {
            motors[i] = SimMotor.driveWheel(terminals, clock, this);
        }
        battery.attach(this);
        lastNanos = clock.nanos();
    }

    /** The Pinpoint riding on this robot, moved along with it. */
    synchronized void attach(SimPinpoint pinpoint) {
        this.pinpoint = pinpoint;
    }

    synchronized void advance() {
        long now = clock.nanos();
        double elapsed = (now - lastNanos) / 1e9;
        lastNanos = now;
        while (elapsed > 0) {
            double dt = Math.min(elapsed, STEP_SECONDS);
            elapsed -= dt;
            // The speed each wheel would roll forward at, and how quickly it
            // gets there. The left motors are mounted the other way round,
            // which is why programs reverse them.
            double[] command = new double[4];
            double[] target = new double[4];
            for (int i = 0; i < 4; i++) {
                command[i] = motors[i].command(dt);
                target[i] = (i % 2 == 0 ? -1 : 1) * command[i] * WHEEL_CIRCUMFERENCE * ROLLING;
            }
            // The wheels cannot slip, so their speeds follow from the robot's.
            double[] wheel = wheels(forwardSpeed, leftSpeed, turnSpeed);
            double[] pull = new double[4];
            for (int i = 0; i < 4; i++) {
                pull[i] = Math.max(-GRIP, Math.min(GRIP, (target[i] - wheel[i]) / motors[i].responseTime()));
            }
            double forward = forwardSpeed * dt;
            double left = leftSpeed * dt;
            double turn = turnSpeed * dt;
            forwardSpeed += (pull[0] + pull[1] + pull[2] + pull[3]) / 4 * dt;
            leftSpeed += (-pull[0] + pull[1] + pull[2] - pull[3]) / 4 * dt;
            turnSpeed += (-pull[0] + pull[1] - pull[2] + pull[3]) / (4 * TURN_RADIUS * TURN_LAG) * dt;
            // Drag only slows the robot down, so it stops at zero and never pushes it back.
            double speed = Math.hypot(forwardSpeed, leftSpeed);
            if (speed > 0) {
                double slower = Math.max(0, speed - DRAG * dt) / speed;
                forwardSpeed *= slower;
                leftSpeed *= slower;
            }
            double spinDrag = DRAG / (TURN_RADIUS * TURN_LAG) * dt;
            turnSpeed = Math.signum(turnSpeed) * Math.max(0, Math.abs(turnSpeed) - spinDrag);
            double[] next = wheels(forwardSpeed, leftSpeed, turnSpeed);
            for (int i = 0; i < 4; i++) {
                double sign = (i % 2 == 0 ? -1 : 1) / WHEEL_CIRCUMFERENCE;
                motors[i].roll(command[i], sign * wheel[i], sign * next[i], dt);
            }
            shooter.step(dt);
            intake.step(dt);
            transfer.step(dt);
            double amps = shooter.amps() + intake.amps() + transfer.amps();
            for (SimMotor motor : motors) {
                amps += motor.amps();
            }
            battery.drain(amps, dt);
            double mid = heading + turn / 2;
            x += forward * Math.cos(mid) - left * Math.sin(mid);
            y += forward * Math.sin(mid) + left * Math.cos(mid);
            heading += turn;
            if (pinpoint != null) {
                pinpoint.step(forward, left, turn, dt);
            }
        }
    }

    /** How fast each wheel rolls forward, in inches per second: front left, front right, back left, back right. */
    private static double[] wheels(double forward, double left, double turn) {
        double spin = turn * TURN_RADIUS;
        return new double[] {forward - left - spin, forward + left + spin, forward + left - spin, forward - left + spin};
    }

    /** The heading in radians, counterclockwise, not wrapped. */
    synchronized double heading() {
        advance();
        return heading;
    }

    /** {x, y, heading}: inches and radians. */
    synchronized double[] pose() {
        advance();
        return new double[] {x, y, heading};
    }
}
