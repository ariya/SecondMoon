# Control Loops

A robot does several things at once: it drives, spins a flywheel, and reports
what it sees. Each of these is a [loop](language/loops.md) of its own: read
the world, act on it, sleep, and repeat. This page starts with one loop, then
runs it in the background, and finally runs several loops side by side.

## One loop

This loop drives with gamepad 1, using `mecanum_drive` from
[Mecanum Drive](examples/mecanum-drive.md#wheel-powers):

```lua
function drive()
  while true do
    local pad = gamepad(1)
    mecanum_drive(-pad.left_stick_y, pad.left_stick_x, pad.right_stick_x)
    time.sleep(0.02)
  end
end
```

Call it:

```lua
> drive()
```

The robot follows the sticks, but driving is now the only thing it can do. The
loop never ends, so nothing else gets a turn: no spinning up a flywheel to
launch game elements while the robot drives, and no other command in the
notebook.

## In the background

[`task.start`](robot/task.md#start) runs a function in the background as a
[task](robot/task.md) and returns right away, leaving room for other work:

```lua
> task.start(drive)
future: pending
```

The robot keeps driving, and other loops can now run alongside it (see
[Parallel tasks](#parallel-tasks)). `future: pending` means the task is still
running.

If a round of the loop fails, the task ends, and the notebook tab that
started it prints `Task failed:` and the error at once. Here `left_stick_y`
is misspelled, so the loop reads `nil` and can't do arithmetic with it:

```lua
> task.start(drive)
future: pending
Task failed: stdin:4: attempt to perform arithmetic on a nil value (field 'left_stik_y')
```

`stdin:4` is line 4 of the input that defined `drive`. See
[Errors](language/errors.md).

## Stopping

[`task.stop`](robot/task.md#stop) ends a task:

```lua
> task.stop(drive)
true
```

It returns `true` if the task was running. `task.stop()` with no argument ends
every task at once. Everything you defined stays, so you can edit `drive` and
start it again. `task.start` also stops the task of the same name before
starting it, so after an edit, `task.start(drive)` alone is enough.

Closing the notebook does **not** stop a running task. Open it again and call
`task.stop()`.

## Stopping the wheels

When a loop ends, by `task.stop` or by an error, whatever it set last stays
set: the wheels keep their last power. So after you stop a driving task, stop
the wheels too:

```lua
> task.stop(drive)
true
> mecanum_drive(0, 0, 0)
{0, 0, 0, 0}
```

Pressing STOP on the Driver Hub stops every motor as well.

## Parallel tasks

Each function started with `task.start` gets its own task, named after the
function. Add a second loop that spins the flywheel as fast as the right
trigger is pressed (see [Motors](robot/motors.md)):

```lua
function spin()
  while true do
    motor.set_power("flywheel", gamepad(1).right_trigger)
    time.sleep(0.02)
  end
end
```

Start both loops. They run side by side, each at its own pace:

```lua
> task.start(drive)
future: pending
> task.start(spin)
future: pending
```

The robot drives and the flywheel follows the trigger. Stop one task and the
other carries on, as [`task.running`](robot/task.md#running) shows:

```lua
> task.stop(spin)
true
> task.running(drive)
true
```

Give each task its own hardware. Two tasks that set the same motor take turns
overriding each other, and the motor jitters between their values.

[Task](robot/task.md) covers every `task` function, including how to name a
task yourself.
