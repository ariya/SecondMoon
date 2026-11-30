---
hide:
  - title
---

**Second Moon** makes programming your
[FTC robot](https://www.firstinspires.org/programs/ftc/) fast and fun.

- **Easy to learn.** Simple Lua, great for beginners.
- **Live coding.** Instant, no compile or deploy.
- **Code anywhere.** Phone or tablet, no laptop needed.

Once Second Moon is [running](setup.md), open the
[Notebook](notebook.md) in a web browser and control the robot right away:
[tune the launcher PID](examples/pidf-tuning.md),
[adjust the drivetrain](examples/speed-adjustment.md), or
[calibrate the odometry](examples/pinpoint-calibration.md), and see
the result at once. No more waiting through the
[long cycle](https://ftc-docs.firstinspires.org/en/latest/programming_resources/)
of build, deploy, and restart.

Type a command in the box at the bottom of the page and press `Enter`.
The command runs on the robot right away, and the result appears below
it. Press `Up` and `Down` to bring back earlier commands.

![Notebook window](notebook.png){ .screenshot width="749" }

The examples in this manual are written as a transcript. What you type
comes after the `> ` prompt, and the result appears on the next lines.

First, ask the robot for its [battery voltage](robot/battery.md):

```lua
> battery.voltage()
12.7
```

The answer comes from the robot itself, in volts.

Next, show a few messages in the [telemetry](robot/telemetry.md) on
the Driver Hub:

```lua
> telemetry.add_line("Hello from my computer")
> telemetry.add_line("Battery", battery.voltage())
```

These lines print nothing in the notebook: their result appears on the
Driver Hub instead.

From here, the examples build up step by step:
[reading the robot heading](examples/heading.md),
[spinning a launcher motor](examples/launcher.md),
[tuning its PIDF gains](examples/pidf-tuning.md), driving a two-motor robot
[like a tank](examples/tank-drive.md) or
[arcade style](examples/arcade-drive.md) and a
[mecanum](examples/mecanum-drive.md) drivetrain from the gamepad,
[changing the speed](examples/speed-adjustment.md) while driving,
[tracking where the robot is](examples/location-tracking.md) on the
field, [calibrating the Pinpoint](examples/pinpoint-calibration.md)
pod directions and offsets, and
[driving relative to the field](examples/field-centric-drive.md).
