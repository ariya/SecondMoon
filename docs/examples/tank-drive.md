# Tank Drive

!!! info

    If your robot has a mecanum drivetrain instead, see
    [Mecanum Drive](mecanum-drive.md).

If your robot has two driving motors and wheels, with a
[tank drivetrain](https://gm0.org/en/latest/docs/common-mechanisms/drivetrains/tank.html),
Tank Drive is one way to drive it around from the gamepad. If driving like a
tank is not for you, see [Arcade Drive](arcade-drive.md) instead.

Each stick drives one side of the robot, just like the two tracks of a tank.
Push both sticks forward to drive forward. To turn, push one stick forward and
pull the other back, so the two sides spin in opposite directions:

![Two top views of a robot with two driving wheels at the rear, with a gamepad below each. On the left, both sticks are pushed forward, both sides drive forward, and the robot drives forward. On the right, the left stick is pushed forward and the right stick is pulled back, the left side drives forward and the right side backward, and the robot turns to the right in place.](tank-drive.svg#only-light)
![Two top views of a robot with two driving wheels at the rear, with a gamepad below each. On the left, both sticks are pushed forward, both sides drive forward, and the robot drives forward. On the right, the left stick is pushed forward and the right stick is pulled back, the left side drives forward and the right side backward, and the robot turns to the right in place.](tank-drive-dark.svg#only-dark)

Assuming the two motors are named `left_drive` and `right_drive`, this loop
gives the left stick to the left motor and the right stick to the right motor:

```lua
function drive_tank()
  motor.set_direction("left_drive", "reverse")
  motor.set_zero_power_behavior("left_drive", "brake")
  motor.set_zero_power_behavior("right_drive", "brake")
  while true do
    local pad = gamepad(1)
    motor.set_power("left_drive", -pad.left_stick_y)
    motor.set_power("right_drive", -pad.right_stick_y)
    time.sleep(0.02)  -- 50 times a second
  end
end
```

The two motors face opposite ways, so one of them is reversed. If the robot
spins in place or drives backward, reverse `right_drive` instead of
`left_drive`. Pushing a stick forward gives a negative value, so the loop
negates it (see [Gamepad](../robot/gamepad.md)). Both motors brake at power 0,
so the robot stops as soon as you let go of the sticks, instead of rolling on
(see [set_zero_power_behavior](../robot/motors.md#set_zero_power_behavior)).

Paste the code into the notebook and run it, then start driving:

```lua
> drive_tank()
```

That's it: about ten lines of code, and the robot is ready to drive. The loop
keeps going until you press STOP on the Driver Hub.

Next, drive the same robot with one stick to drive and the other to turn, in
[Arcade Drive](arcade-drive.md).
