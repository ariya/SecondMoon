# Pinpoint

The [goBILDA Pinpoint](https://www.gobilda.com/pinpoint-odometry-computer-imu-sensor-fusion-for-2-wheel-odometry/)
is an [odometry](https://gm0.org/en/latest/docs/software/concepts/odometry.html)
computer. It reads two odometry pods and its own IMU (inertial measurement
unit), and works out where the robot is on the field. Plug it into an I2C
port, and add it to the robot configuration as a "goBILDA Pinpoint Odometry
Computer" named `"pinpoint"`.

Before reading it, tell the Pinpoint about the pods. For goBILDA 4-bar pods,
with the X pod 3 inches to the right of the robot's center and the Y pod 7
inches behind it:

```lua
> pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7}
ready
> pinpoint.pose()
{x = 0, y = 0, heading = 0}
```

Distances are in inches, the unit of the FTC field. Angles are in radians, as
for the [IMU](imu.md).

The offsets are measured from the point that `pinpoint.pose` tracks, usually
the center that the robot turns around. When the robot turns on the spot, that
point stays where it is, so `x` and `y` should stay near 0. If an offset is
wrong, they drift away from 0.

Over a full turn, the drift cancels out, so check with a half turn instead.
This function prints the pose every 100 ms while you turn the robot by hand,
and stops when the heading reaches about π (180°):

```lua
function check_offsets()
  while true do
    local p = pinpoint.pose()
    print(string.format("x %.2f  y %.2f  heading %.0f°", p.x, p.y, math.deg(p.heading)))
    if math.abs(p.heading) > 3.1 then   -- about 178° (pi is 180°)
      return
    end
    time.sleep(0.1)
  end
end
```

Run it right after `pinpoint.init`, with the robot on the floor. Turn the
robot slowly on the spot, around its center, in either direction:

```lua
> check_offsets()
x -0.00  y 0.00  heading 0°
x -0.00  y 0.00  heading 1°
...
x -0.00  y 0.00  heading 178°
x -0.00  y 0.00  heading -180°
```

The last `x` and `y` should be within a few hundredths of an inch of 0. If they
are about 1 inch off, an offset is wrong by about half an inch. Change one
offset a little, run `pinpoint.init` and `check_offsets` again, and see whether
the result moves closer to 0.

With a drivetrain, the robot can also measure the offsets itself by turning on
the spot: see [Pinpoint Calibration](../examples/pinpoint-calibration.md).

## status

`pinpoint.status()` is the state of the device, such as `"ready"`. It works
before `pinpoint.init`, so use it first to check the wiring:

```lua
> pinpoint.status()
ready
```

A status of `"fault_x_pod_not_detected"`, `"fault_y_pod_not_detected"` or
`"fault_no_pods_detected"` means that a pod is not plugged in.

`"not_configured"` means that the robot configuration has no device named
`"pinpoint"`. In that case `pinpoint.init` returns `"not_configured"` as well,
but `pinpoint.pose`, `pinpoint.velocity` and `pinpoint.reset` are an error. A
program that should also run without a Pinpoint therefore checks for `"ready"`
before reading.

## init

`pinpoint.init{pods = ..., x_offset = ..., y_offset = ...}` tells the Pinpoint
about the pods, then resets the pose to 0. Call it once, before the other
`pinpoint` functions. It takes
[named arguments](../language/functions.md#named-arguments), in curly
brackets:

- **pods:** `"swingarm"` for goBILDA swingarm pods, `"4_bar"` for goBILDA 4-bar
  pods, or for other encoders the number of encoder ticks per inch.
- **x_offset:** how far the X (forward) pod is to the side of the robot's
  center. Left is positive, right is negative.
- **y_offset:** how far the Y (sideways) pod is in front of the center.
  Forward is positive, backward is negative.
- **x_direction, y_direction:** optional, `"forward"` (the default) or
  `"reverse"` for a pod that counts the wrong way.

`pinpoint.init` also calibrates the IMU, which takes about a quarter of a
second, so keep the robot still while it runs. It waits for the calibration,
then returns the same status as `pinpoint.status`: `"ready"`, a fault such as
`"fault_y_pod_not_detected"`, or `"not_configured"` if there is no Pinpoint in
the robot configuration. If the calibration has not finished after half a
second, it stops waiting and returns `"calibrating"`.

When you push the robot forward by hand, `x` should go up, and when you push
it to the left, `y` should go up. If one of them goes down instead, that pod
counts the wrong way. To fix it, set `x_direction` or `y_direction` to
`"reverse"`. Here the X pod is reversed:

```lua
> pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7, x_direction = "reverse"}
ready
```

Reading before `pinpoint.init` is an error, rather than a position measured
with the wrong pods:

```lua
> pinpoint.pose()
stdin:1: The Pinpoint is not set up: first call pinpoint.init
```

## pose

`pinpoint.pose()` is a table of `x`, `y` and `heading`, all read at the same
moment.

`x` and `y` are measured from where the robot was at the last reset: `x`
forward and `y` to the left. `heading` works like the IMU's yaw: it goes from
-π to π, and turning left (counter-clockwise) increases it.

```lua
> pinpoint.pose()
{x = 35.064133695957, y = -0.0012486627684759, heading = -7.5816377321264e-06}
> pinpoint.pose().x
35.06435952392
```

A number such as `-7.5816377321264e-06` is written in scientific notation: it
means -7.58 × 10⁻⁶, which is -0.00000758, so almost 0.

To show the pose on the Driver Hub with [Telemetry](telemetry.md), round it:

```lua
> pose = pinpoint.pose()
> telemetry.add_line(string.format("x %.1f  y %.1f  heading %.0f°", pose.x, pose.y, math.deg(pose.heading)))
```

The Driver Hub shows `x 35.1  y -0.0  heading -0°`.

## velocity

`pinpoint.velocity()` is a table of `x` and `y`, in inches per second, and
`heading`, in radians per second. This one was read while the robot drove
forward:

```lua
> pinpoint.velocity()
{x = 34.64361830945, y = -0.0013161789927928, heading = -1.2808047026136e-06}
```

To show it on the Driver Hub with [Telemetry](telemetry.md), round it:

```lua
> v = pinpoint.velocity()
> telemetry.add_line(string.format("x %.1f in/s  y %.1f in/s  heading %.0f°/s", v.x, v.y, math.deg(v.heading)))
```

The Driver Hub shows `x 34.7 in/s  y -0.0 in/s  heading -0°/s`.

## reset

`pinpoint.reset()` sets `x`, `y` and `heading` back to 0 and calibrates the
IMU again. Call it while the robot is still, for example at the start of a
match:

```lua
> pinpoint.reset()
ready
```

Like `pinpoint.init`, it waits up to half a second for the calibration, then
returns the status. Because the robot has to be still, don't call it inside a
driving loop.
