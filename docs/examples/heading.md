# Robot Heading

The Control Hub has a built-in [IMU](../robot/imu.md), a sensor that tells
which way the robot faces. This example shows the heading on the Driver Hub,
in degrees, while you turn the robot by hand.

![Control Hub lying flat, REV logo up, USB ports towards the back](../robot/up-backward.jpg){ align=right }

The IMU measures the hub, not the robot, so first tell it how the hub is
mounted: `logo` is the way the REV logo faces, and `usb` the way the USB ports
face.

In the picture, the hub lies flat with the REV logo facing up
(`logo = "up"`), and the USB ports face the back of the robot
(`usb = "backward"`):

```lua
> imu.init{logo = "up", usb = "backward"}
```

If your hub is mounted differently, change the two values to match. The
[IMU](../robot/imu.md#init) page lists all of them.

Point the robot the way headings should be measured from, and make that 0:

```lua
> imu.reset_yaw()
```

Now show the heading on the telemetry:

```lua
function show_heading()
  while true do
    local degrees = math.deg(imu.yaw())  -- radians to degrees
    telemetry.clear()
    telemetry.add_line(string.format("Heading %6.1f°", degrees))
    time.sleep(0.1)
  end
end
```

Paste it, then run `show_heading()`.

![Left: top view of a robot, with dashed lines for 0° straight ahead and 90° to the left. It is turned by hand a quarter turn to the left, counter-clockwise, from 0° to 90°. Right: the telemetry on the Driver Hub, where the heading counts up from 0.0° to 89.7° as the robot turns.](heading.svg#only-light)
![Left: top view of a robot, with dashed lines for 0° straight ahead and 90° to the left. It is turned by hand a quarter turn to the left, counter-clockwise, from 0° to 90°. Right: the telemetry on the Driver Hub, where the heading counts up from 0.0° to 89.7° as the robot turns.](heading-dark.svg#only-dark)

Turn the robot a quarter turn to the left by hand, and the Driver Hub shows
something like:

```
Heading   89.7°
```

Turning left (counter-clockwise) increases the heading, and turning right
decreases it, from -180° to 180°. The loop keeps going until you press STOP on
the Driver Hub.

Next, add a motor and spin a [launcher](launcher.md).
