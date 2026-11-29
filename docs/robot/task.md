# Task

A *task* runs a function in the background, while the REPL stays free for
other work. This is how a [control loop](../control-loops.md) drives the robot
while you keep typing: you can read a sensor, change a
[global variable](../language/basics.md) that the loop uses, or stop it.

Every task has a name, and one task runs per name. `task.stop` and
`task.running` pick a task by the function itself or by its name as a string,
so `task.stop(arm)` and `task.stop("arm")` are the same.

The examples on this page use `mecanum_drive` and `drive_with_gamepad` from
[Mecanum Drive](../examples/mecanum-drive.md):

```lua
function drive_with_gamepad()
  while true do
    local pad = gamepad(1)
    mecanum_drive(-pad.left_stick_y, pad.left_stick_x, pad.right_stick_x)
    time.sleep(0.02)
  end
end
```

## start

`task.start(f)` calls `f()` in the background and returns at once. It returns
a value that shows how the task is doing:

```lua
> drive = task.start(drive_with_gamepad)
> drive
future: pending
```

It prints as one of:

| Shown | Meaning |
| --- | --- |
| `future: pending` | The task is still running. |
| `future: done` | The function returned. |
| `future: cancelled` | The task was stopped with `task.stop`. |
| `future: failed` | The function stopped with an error. |

The task is named after the function, here `drive_with_gamepad`.
`task.start` first stops a task with the same name, even after you redefine
the function, so after editing `drive_with_gamepad` you can just run
`task.start(drive_with_gamepad)` again. Tasks with other names keep running.

`task.start(name, f)` gives the task a name of its own, so
`task.start("battery", check_battery)` names it `battery` whatever the
function is called. A function written in place, such as
`function() ... end`, has no name, so all of them share one unnamed task, and
starting one stops the unnamed task started before. To keep such a task apart,
name it: `task.start("spin", function() ... end)`, then `task.stop("spin")`.

`print` inside the task goes back to the REPL or notebook tab that started it:

```lua
function hello()
  print("Hello from a task")
end
```

```lua
> h = task.start(hello)
Hello from a task
> h
future: done
```

### When a task fails

If the function stops with an error, the task ends, and the error is printed
at once in the REPL or notebook tab that started it. This loop has a mistake:
it doubles the trigger, so the power goes past 1 when the trigger is pressed
more than half way:

```lua
function spin()
  while true do
    motor.set_power("flywheel", gamepad(1).right_trigger * 2)
    time.sleep(0.02)
  end
end
```

```lua
> s = task.start(spin)
```

Press the right trigger, and this appears:

```
Task failed: stdin:3: motor.set_power expects a power from -1 to 1, got: 1.6
```

`stdin:3` is line 3 of the input where `spin` was typed. The task is over:

```lua
> s
future: failed
> task.running(spin)
false
```

See [Errors](../language/errors.md) for how to read an error.

## running

`task.running()` reports whether any task is still going, and
`task.running(f)` whether the task of `f` is:

```lua
> task.running(drive_with_gamepad)
true
> task.running("drive_with_gamepad")
true
```

It is `false` before the first `task.start`, after `task.stop`, after the
function returns, and after the task fails with an error.

## stop

`task.stop()` ends every task, and `task.stop(f)` only the task of `f`:

```lua
> task.stop()
true
> drive
future: cancelled
```

It returns `true` if a task was running. Any REPL connection or notebook tab
can stop a task, not only the one that started it. Stopping is prompt: the loop
cannot take one more step after a stop request. A stopped task prints no
`Task failed` line, because it was stopped rather than broken.

A stop request is never caught, not even by `pcall`, so an error handler
cannot keep a stopped loop running.

!!! warning "Stop the motors too"

    A stopped task cannot clean up after itself. The motors keep the last
    power the loop gave them, so the robot keeps driving:

    ```lua
    > motor.power("front_left_drive")
    0.5
    > mecanum_drive(0, 0, 0)
    {0, 0, 0, 0}
    ```

    After `task.stop()`, set the power of every motor the task used to 0.
    Pressing STOP on the Driver Hub stops every task and every motor.

Closing the REPL or the notebook does **not** stop a task: it keeps running
even when nobody is connected. See [Control Loops](../control-loops.md).
