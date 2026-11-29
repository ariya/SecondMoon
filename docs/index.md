---
hide:
  - title
---

**Second Moon** is a live coding environment for your
[FTC robot](https://www.firstinspires.org/programs/ftc/), built for
rapid iteration.

Setup takes [just 5 minutes](setup.md) and needs no Java coding. You
type commands on your laptop, and the robot runs each one
**right away**. Want to [tune the launcher PID](examples/pidf-tuning.md),
[adjust the drivetrain](examples/speed-adjustment.md), or
[calibrate the odometry](examples/pinpoint-calibration.md)? Change the code **live** and see the results at
once, **without waiting** to rebuild, redeploy, and restart.

Once Second Moon is [running](setup.md), the robot serves the
[Notebook](notebook.md) at `192.168.43.1:9002`. Open it in a web
browser on your laptop, tablet, or phone.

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
[tuning its PIDF gains](examples/pidf-tuning.md), driving a
[tank](examples/tank-drive.md) or
[mecanum](examples/mecanum-drive.md) drivetrain from the gamepad,
[changing the speed](examples/speed-adjustment.md) while driving,
[tracking where the robot is](examples/location-tracking.md) on the
field, and [calibrating the Pinpoint](examples/pinpoint-calibration.md)
pod directions and offsets.
