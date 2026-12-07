---
hide:
  - navigation
  - toc
  - footer
---

<div class="sm-hero" markdown>
<div class="sm-hero__text" markdown>

# Instant robot coding

**Second Moon** is a live scripting environment for your FTC robot. Type a
command in the Notebook and the robot responds at once. No more waiting
through the long cycle of build, deploy, and restart.

[Get started](setup.md){ .md-button .md-button--primary }
[See examples](examples/heading.md){ .md-button }

</div>
<div class="sm-hero__image" markdown>

![Notebook window](notebook.png){ .screenshot }

</div>
</div>

<div class="sm-features" markdown>
<div markdown>

### :lucide-graduation-cap: Easy to learn

Simple Lua, great for beginners. One short function to access motors,
servos, the odometry, the gamepad, etc.

</div>
<div markdown>

### :lucide-zap: Live coding

Tune the launcher PID, adjust the drivetrain, or calibrate the odometry,
and see the result at once. [Try the examples](examples/heading.md) and
have your robot moving in minutes.

</div>
<div markdown>

### :lucide-tablet-smartphone: Code anywhere

No laptop required. No Android Studio is necessary. Works in any web
browser, so you can code from a tablet, or even from your phone.

</div>
</div>

## Quick tour

The examples in this manual are written as a transcript. What you type
comes after the `> ` prompt, and the result appears on the next lines.

First, ask the robot for its [battery voltage](robot/battery.md):

```lua
> battery.voltage()
12.7
```

Next, show a few messages in the [telemetry](robot/telemetry.md).

```lua
> telemetry.add_line("Hello from my computer")
> telemetry.add_line("Battery", battery.voltage())
```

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
