# Mecanum Drive

This example assumes your motors are named `front_left_drive`,
`front_right_drive`, `back_left_drive` and `back_right_drive`. If yours
have other names, change the code to match.

The rollers of a mecanum wheel sit at 45°, so each wheel pushes the robot
diagonally (the blue arrows). When all four wheels spin forward, their sideways
pushes cancel, and the robot drives forward. When the front-left and back-right
wheels spin backward, the forward pushes cancel instead, and the robot strafes
to the left:

![Two top views of a mecanum robot, with a gamepad below each. Each wheel shows its rollers at 45 degrees, forming an X, and a blue arrow for the diagonal push of that wheel. On the left, the left stick is pushed forward: all four wheels push forward and to the side, the sideways parts cancel, and the robot, turned slightly to the right, drives forward. On the right, the left stick is pushed to the left: the front-left and back-right wheels spin backward, the forward parts cancel, and the robot strafes to the left.](mecanum-drive.svg#only-light)
![Two top views of a mecanum robot, with a gamepad below each. Each wheel shows its rollers at 45 degrees, forming an X, and a blue arrow for the diagonal push of that wheel. On the left, the left stick is pushed forward: all four wheels push forward and to the side, the sideways parts cancel, and the robot, turned slightly to the right, drives forward. On the right, the left stick is pushed to the left: the front-left and back-right wheels spin backward, the forward parts cancel, and the robot strafes to the left.](mecanum-drive-dark.svg#only-dark)

## Wheel powers

A [mecanum drivetrain](https://gm0.org/en/latest/docs/software/tutorials/mecanum-drive.html)
has four motors. Define a function that turns three numbers into four wheel
powers: how fast to drive forward, strafe right and turn right, each from -1.0
to 1.0. If the three numbers add up to more than 1, all four powers are scaled
down together, so the robot still moves in the direction you asked for:

```lua
function mecanum_drive(forward, strafe, rotate)
  local d = math.max(math.abs(forward) + math.abs(strafe) + math.abs(rotate), 1)
  local front_left  = (forward + strafe + rotate) / d
  local front_right = (forward - strafe - rotate) / d
  local back_left   = (forward - strafe + rotate) / d
  local back_right  = (forward + strafe - rotate) / d
  motor.set_power("front_left_drive", front_left)
  motor.set_power("front_right_drive", front_right)
  motor.set_power("back_left_drive", back_left)
  motor.set_power("back_right_drive", back_right)
  return {front_left, front_right, back_left, back_right}
end
```

The two motors on the left are mounted the other way round, so reverse them
and keep the two on the right forward:

```lua
motor.set_direction("front_left_drive", "reverse")
motor.set_direction("back_left_drive", "reverse")
motor.set_direction("front_right_drive", "forward")
motor.set_direction("back_right_drive", "forward")
```

If the robot later drives backward when it should go forward, swap the
directions. Set the two left motors to `"forward"` and the two right motors to
`"reverse"`.

Also make all four motors brake when their power is 0, so the robot stops
where you stop it instead of rolling on (see
[set_zero_power_behavior](../robot/motors.md#set_zero_power_behavior)):

```lua
motor.set_zero_power_behavior("front_left_drive", "brake")
motor.set_zero_power_behavior("front_right_drive", "brake")
motor.set_zero_power_behavior("back_left_drive", "brake")
motor.set_zero_power_behavior("back_right_drive", "brake")
```

Paste all three into the notebook and run them.

Now drive the robot by hand, one move at a time.

First, drive forward slowly, then stop by setting everything to 0:

```lua
> mecanum_drive(0.3, 0, 0)
{0.3, 0.3, 0.3, 0.3}
> mecanum_drive(0, 0, 0)
{0, 0, 0, 0}
```

Each table is what `mecanum_drive` returns: the power it gave each wheel, in
the order front left, front right, back left, back right. Driving forward sets
all four wheels to 0.3, and stopping sets them all to 0.

Move sideways to the right, then stop:

```lua
> mecanum_drive(0, 0.3, 0)
{0.3, -0.3, -0.3, 0.3}
> mecanum_drive(0, 0, 0)
{0, 0, 0, 0}
```

Turn right on the spot, then stop:

```lua
> mecanum_drive(0, 0, 0.3)
{0.3, -0.3, 0.3, -0.3}
> mecanum_drive(0, 0, 0)
{0, 0, 0, 0}
```

If a wheel turns the wrong way, fix its direction with [`motor.set_direction`](../robot/motors.md#set_direction)
and try again.

## Drive a square

Instead of typing each move, put them in a function. This one drives forward,
strafes right, drives backward, then strafes left, each for 3 seconds at power
0.3, so the robot ends up roughly where it started:

![A top view of a mecanum robot driving a square while always facing forward. From the solid robot at the bottom left, it drives forward, strafes right, drives backward, then strafes left, and ends where it started.](drive-square.svg#only-light){ .half }
![A top view of a mecanum robot driving a square while always facing forward. From the solid robot at the bottom left, it drives forward, strafes right, drives backward, then strafes left, and ends where it started.](drive-square-dark.svg#only-dark){ .half }

```lua
function drive_square()
  local speed = 0.3
  mecanum_drive(speed, 0, 0)    -- forward
  time.sleep(3)
  mecanum_drive(0, speed, 0)    -- strafe right
  time.sleep(3)
  mecanum_drive(-speed, 0, 0)   -- backward
  time.sleep(3)
  mecanum_drive(0, -speed, 0)   -- strafe left
  time.sleep(3)
  mecanum_drive(0, 0, 0)        -- stop
end
```

Pasting this only defines `drive_square`; the robot doesn't move yet. To drive
the square, call it:

```lua
> drive_square()
```

The robot drives the square, but you have to wait the full 12 seconds. The
prompt comes back only after the robot stops, and nothing else you run gets a
turn in the meantime.

**While it drives, the robot can't do anything else.** Each [`time.sleep`](../robot/time.md#sleep) holds
the notebook, so you can't spin the launcher, read the [gamepad](../robot/gamepad.md) or change the
speed until the square is done.

To keep typing while the robot drives, use [`task.start`](../robot/task.md#start) instead. It runs
the function in the background and returns at once:

```lua
> task.start(drive_square)
future: pending
```

`future: pending` means the work hasn't finished yet: the robot is still
driving the square, and you can type the next command while it does.
[Control Loops](../control-loops.md) and [Task](../robot/task.md) explain how
to run and stop background work like this.

## Driver control

Now hand the robot over to the [gamepad](../robot/gamepad.md). This loop reads gamepad 1 fifty times
a second: the left stick drives forward, backward and sideways, and the right
stick turns:

![Three top views of a mecanum robot, with a gamepad below each. On the left, the left stick is pushed up, and the robot drives forward. In the middle, the left stick is pushed to the left, and the robot strafes to the left. On the right, the right stick is pushed to the right, and the robot turns clockwise in place.](driver-control.svg#only-light)
![Three top views of a mecanum robot, with a gamepad below each. On the left, the left stick is pushed up, and the robot drives forward. In the middle, the left stick is pushed to the left, and the robot strafes to the left. On the right, the right stick is pushed to the right, and the robot turns clockwise in place.](driver-control-dark.svg#only-dark)

```lua
function drive_with_gamepad()
  while true do
    local pad = gamepad(1)
    local forward = -pad.left_stick_y
    local strafe = pad.left_stick_x
    local rotate = pad.right_stick_x
    mecanum_drive(forward, strafe, rotate)
    time.sleep(0.02)
  end
end
```

Start it with `task.start(drive_with_gamepad)` and end it with [`task.stop()`](../robot/task.md#stop).
The wheels keep their last power after the loop ends, so stop them with
`mecanum_drive(0, 0, 0)`. Pressing STOP on the Driver Hub stops them too.

Pushing a stick forward gives a negative `left_stick_y`, so the loop negates
it (see [Gamepad](../robot/gamepad.md)). The directions are relative to the
robot: forward is the way it faces.

Next, make the robot easier to steer with a [speed adjustment](speed-adjustment.md).
