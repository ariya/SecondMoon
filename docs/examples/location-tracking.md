# Location Tracking

![Left: top view, on a grid, of a robot that drives forward from the start, turns right, then goes straight, with a dot for every sample of the pose and arrows showing x forward and y to the left. Right: x, y and heading of the pose over three seconds, one dot per sample. x goes up to about 11 inches in the first second, then flattens out near 14 inches once the robot faces right. y stays at 0 while the robot drives forward, then goes down to about −23 inches, since the robot moves to the right. The heading stays at 0, then drops to about −85° during the right turn and stays there. A dot on each chart follows the robot.](location-tracking.svg#only-light)
![Left: top view, on a grid, of a robot that drives forward from the start, turns right, then goes straight, with a dot for every sample of the pose and arrows showing x forward and y to the left. Right: x, y and heading of the pose over three seconds, one dot per sample. x goes up to about 11 inches in the first second, then flattens out near 14 inches once the robot faces right. y stays at 0 while the robot drives forward, then goes down to about −23 inches, since the robot moves to the right. The heading stays at 0, then drops to about −85° during the right turn and stays there. A dot on each chart follows the robot.](location-tracking-dark.svg#only-dark)

If the robot has a [goBILDA Pinpoint](../robot/pinpoint.md) odometry computer,
the driving loop from [Speed Adjustment](speed-adjustment.md) can also show
where the robot is, which way it faces and how fast it is moving:

```lua
speed = speed or 0.5

function drive_with_gamepad()
  -- set up once, robot still
  pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7, y_direction = "reverse"}
  while true do
    local pad = gamepad(1)
    local forward = speed * -pad.left_stick_y
    local strafe = speed * pad.left_stick_x
    local rotate = speed * pad.right_stick_x
    mecanum_drive(forward, strafe, rotate)
    if pinpoint.status() == "ready" then
      local p = pinpoint.pose()
      local v = pinpoint.velocity()
      telemetry.clear()
      telemetry.add_line(string.format("xy    = (%6.1f, %6.1f) in", p.x, p.y))
      telemetry.add_line(string.format("vx,vy = (%6.1f, %6.1f) in/s", v.x, v.y))
      telemetry.add_line(string.format("heading %4.0f°", math.deg(p.heading)))
    end
    time.sleep(0.02)
  end
end
```

`pinpoint.init` runs only once, before the loop, because it resets the position
to 0 and calibrates the IMU. Keep the robot still when you start the loop.

The values given to `pinpoint.init` describe one particular robot: its type of
odometry pods, where they are mounted, and which way each pod counts. On this
robot the Y pod is reversed, because `y` went down instead
of up when the robot strafed left. Change them to match your robot, as
explained under [init](../robot/pinpoint.md#init) on the Pinpoint page.

Every round, the loop clears the [telemetry](../robot/telemetry.md) and adds
three fresh lines, so the Driver Hub always shows the latest values in place.
After `task.start(drive_with_gamepad)`, drive forward, and the Driver Hub
shows something like:

```
xy    = (  13.0,   -0.2) in
vx,vy = (  21.0,   -0.7) in/s
heading   -2°
```

The position is in inches, measured from where the robot was when the loop
started: `x` is forward and `y` is to the left. `vx` and `vy` are the speeds
along `x` and `y`, in inches per second. The heading increases as the robot
turns left.

The robot in the drawing at the top turns right, so its heading goes below 0,
and it ends up to the right of where it started, so `y` goes below 0 too.

Since `x` and `y` stay fixed to the field, so do `vx` and `vy`. They tell how
fast the robot moves forward and sideways only while it still faces the way it
did when the loop started. Turn left a quarter turn and drive forward, and
`vx` stays near 0 while `vy` grows.

To see the velocity the way the robot does, turn it by the heading.
`robot_velocity` does that, so that `forward` is along the way the robot
faces now and `left` is toward its left side:

```lua
-- The Pinpoint's velocity as seen from the robot, forward and left.
function robot_velocity()
  local v = pinpoint.velocity()
  local h = pinpoint.pose().heading
  local cos_h = math.cos(h)
  local sin_h = math.sin(h)
  return {forward = v.x * cos_h + v.y * sin_h,
          left = v.y * cos_h - v.x * sin_h}
end
```

While the robot still faces the way it did at `pinpoint.init`, the heading is
0, and `forward` and `left` are the same as `x` and `y`.

Add it to the telemetry, as one more line in the loop:

```lua
function drive_with_gamepad()
  -- set up once, robot still
  pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7, y_direction = "reverse"}
  while true do
    local pad = gamepad(1)
    local forward = speed * -pad.left_stick_y
    local strafe = speed * pad.left_stick_x
    local rotate = speed * pad.right_stick_x
    mecanum_drive(forward, strafe, rotate)
    if pinpoint.status() == "ready" then
      local p = pinpoint.pose()
      local v = pinpoint.velocity()
      local r = robot_velocity()
      telemetry.clear()
      telemetry.add_line(string.format("xy    = (%6.1f, %6.1f) in", p.x, p.y))
      telemetry.add_line(string.format("vx,vy = (%6.1f, %6.1f) in/s", v.x, v.y))
      telemetry.add_line(string.format("heading %4.0f°", math.deg(p.heading)))
      telemetry.add_line(string.format("robot velocity = (%6.1f, %6.1f) in/s", r.forward, r.left))
    end
    time.sleep(0.02)
  end
end
```

Run `task.start(drive_with_gamepad)` again to use the new loop. Turn left a
quarter turn, then drive forward, and the Driver Hub shows something like:

```
xy    = (  -1.0,   22.5) in
vx,vy = (  -1.9,   28.1) in/s
heading   94°
robot velocity = (  28.2,   -0.0) in/s
```

The robot drives forward at 28.2 inches per second. On the field, that is
along `y`, since it now faces left, so `vx` is near 0. The robot velocity
shows it as the robot sees it, forward and to the left, whichever way it
faces.
