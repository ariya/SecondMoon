# IMU

The Control Hub has an
[IMU](https://ftc-docs.firstinspires.org/en/latest/programming_resources/imu/imu.html)
(Inertial Measurement Unit), a sensor that tells which way the robot faces.

![Control Hub lying flat, REV logo up, USB ports towards the back](up-backward.jpg){ align=right }

Before reading it, tell the IMU how the hub is mounted. For a hub lying flat,
REV logo up, with the USB ports towards the back of the robot:

```lua
> imu.init{logo = "up", usb = "backward"}
> imu.reset_yaw()
> imu.angles().yaw
0
```

Angles are in radians, as `math.sin` and `math.cos` expect; `math.deg` turns
one into degrees, and `math.rad` turns degrees back into radians.

## init

`imu.init{logo = ..., usb = ...}` tells the IMU how the hub sits on the robot.
The IMU measures the hub, not the robot, so call it once, before the other
`imu` functions.

It takes [named arguments](../language/functions.md#named-arguments), in
curly brackets. `logo` is the direction the REV logo faces, and `usb` the
direction the USB ports face. Both are required, and each is one of:

| Value | Faces |
| --- | --- |
| `"up"` | Up, towards the ceiling |
| `"down"` | Down, towards the floor |
| `"left"` | The robot's left side |
| `"right"` | The robot's right side |
| `"forward"` | The front of the robot |
| `"backward"` | The back of the robot |

The logo and the USB ports cannot face along the same axis, such as `"up"` and
`"down"`; that is an error.

Reading before `imu.init` is an error too, rather than an angle measured the
wrong way round:

```lua
> imu.angles()
stdin:1: The IMU is not set up: first call imu.init with the way the hub is mounted, e.g. imu.init{logo = "up", usb = "backward"}
```

## reset_yaw

`imu.reset_yaw()` makes the way the robot faces now the yaw of 0. Call it with
the robot pointing where headings should be measured from, for example at the
start of a match:

```lua
> imu.reset_yaw()
```

## angles

`imu.angles()` is a table of `yaw`, `pitch` and `roll`, all read at the same
moment.

`yaw` is the heading: turning left (counter-clockwise) increases it, from -π
to π (-180° to 180°). `pitch` is the nose tilting up or down, and `roll` the
robot leaning to one side. Most programs only need the yaw.

Turn the robot a quarter turn to the left, and the yaw follows. A quarter turn
is π/2, about 1.57 radians; `math.deg` shows it in degrees:

```lua
> imu.angles()
{yaw = 1.5688177520567, pitch = 0, roll = 0}
> imu.angles().yaw
1.5688676909285
> math.deg(imu.angles().yaw)
89.889523694166
```

To show it on the Driver Hub, round it too:

```lua
> telemetry.add_line(string.format("Yaw %.1f°", math.deg(imu.yaw())))
```

The Driver Hub shows `Yaw 89.9°`.

For one angle, `imu.yaw`, `imu.pitch` and `imu.roll` are shorter. To use two or
three together, read `imu.angles()` once, so they all come from the same
moment.

## yaw

`imu.yaw()` is the heading, the same as `imu.angles().yaw`:

```lua
> imu.yaw()
1.5688845247823
```

## pitch

`imu.pitch()` is the nose tilting up or down, the same as
`imu.angles().pitch`.

## roll

`imu.roll()` is the robot leaning to one side, the same as
`imu.angles().roll`.
