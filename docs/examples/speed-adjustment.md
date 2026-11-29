# Speed Adjustment

At full power, the robot can be hard to steer in a tight space. Keep a speed
factor in a [global variable](../language/basics.md), and multiply the
forward, strafe and rotate values by it. This builds on `mecanum_drive` and
`drive_with_gamepad` from [Mecanum Drive](mecanum-drive.md):

```lua
speed = speed or 0.5

function drive_with_gamepad()
  while true do
    local pad = gamepad(1)
    local forward = speed * -pad.left_stick_y
    local strafe = speed * pad.left_stick_x
    local rotate = speed * pad.right_stick_x
    mecanum_drive(forward, strafe, rotate)
    time.sleep(0.02)
  end
end
```

`speed = speed or 0.5` sets `speed` to 0.5 only the first time. If you paste
the code again later, `speed` keeps the value you gave it.

Paste it, then run `task.start(drive_with_gamepad)` again. A running loop
keeps the old definition, and `task.start` stops it before starting the new
one.

Now change the speed while you drive. The loop reads `speed` again every
round, so the change takes effect at once. An assignment shows nothing, so
type `speed` to see its value:

```lua
> speed = 0.3
> speed
0.3
> speed = 1
> speed
1
```

Next, show where the robot is with [location tracking](location-tracking.md).
