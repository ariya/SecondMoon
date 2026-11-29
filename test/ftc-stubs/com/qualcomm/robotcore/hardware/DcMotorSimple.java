package com.qualcomm.robotcore.hardware;

/** Stand-in for the FTC SDK interface; only what Second Moon uses. */
public interface DcMotorSimple {
    enum Direction {
        FORWARD, REVERSE
    }

    void setDirection(Direction direction);

    Direction getDirection();

    void setPower(double power);

    double getPower();
}
