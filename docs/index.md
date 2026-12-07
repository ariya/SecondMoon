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

<div class="sm-tour" markdown>
<div markdown>

Let's drive a [mecanum drivetrain](examples/mecanum-drive.md). This function
turns forward, strafe and rotate into the powers of the four motors:

```lua
function mecanum_drive(forward, strafe, rotate)
  local abs = math.abs
  local sum = abs(forward) + abs(strafe) + abs(rotate)
  local d = math.max(sum, 1)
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

The two motors on the left are mounted the other way round, so reverse them:

```lua
motor.set_direction("front_left_drive", "reverse")
motor.set_direction("back_left_drive", "reverse")
```

Try it at once. Strafe to the left for one second, then stop:

```lua
mecanum_drive(0, -0.3, 0)
time.sleep(1)
mecanum_drive(0, 0, 0)
```

</div>
<div markdown>

![A top view of a mecanum robot, with a gamepad beside it. The left stick is pushed to the left: the front-left and back-right wheels spin backward, and the robot, turned slightly to the right, strafes to its left.](strafe.svg#only-light)
![A top view of a mecanum robot, with a gamepad beside it. The left stick is pushed to the left: the front-left and back-right wheels spin backward, and the robot, turned slightly to the right, strafes to its left.](strafe-dark.svg#only-dark)

Now drive, strafe and turn with the [gamepad](robot/gamepad.md):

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

task.start(drive_with_gamepad)
```

That's all it takes: under 30 lines of code to drive the robot with a
gamepad.

Want more? Try [PIDF tuning](examples/pidf-tuning.md),
[odometry tracking](examples/location-tracking.md) or
[field-centric drive](examples/field-centric-drive.md).

</div>
</div>
