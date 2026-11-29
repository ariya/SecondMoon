# Gamepad

![An Xbox-style controller with its controls labelled: triggers, bumpers, both sticks, the D-pad, the A, B, X and Y buttons, and back, guide and start.](gamepad.svg#only-light)
![An Xbox-style controller with its controls labelled: triggers, bumpers, both sticks, the D-pad, the A, B, X and Y buttons, and back, guide and start.](gamepad-dark.svg#only-dark)

`gamepad(1)` and `gamepad(2)` each return a snapshot of the controller's
current state as a table. The fields have the same names as in the FTC SDK's
`Gamepad`:

| Fields | Values |
| --- | --- |
| `left_stick_x` `left_stick_y` `right_stick_x` `right_stick_y` | -1 to 1 |
| `left_trigger` `right_trigger` | 0 to 1 |
| `a` `b` `x` `y` `left_bumper` `right_bumper` | `true` or `false` |
| `dpad_up` `dpad_down` `dpad_left` `dpad_right` | `true` or `false` |
| `left_stick_button` `right_stick_button` | `true` or `false` |
| `start` `back` `guide` | `true` or `false` |

Read one field to check one control:

```lua
> gamepad(1).a
true
> gamepad(1).right_trigger
0.8
```

To read several controls from the same moment, keep the snapshot in a
variable:

```lua
> pad = gamepad(1)
> pad.a, pad.b, pad.x, pad.y
true	false	false	true
> pad.left_stick_x, pad.left_stick_y
0	-0.35
```

The values are passed through exactly as the SDK reports them. As in FTC,
pushing a stick forward gives a *negative* `left_stick_y`, so negate it to get
a forward motor power:

```lua
> -gamepad(1).left_stick_y
0.35
```

Because each call returns a snapshot, a loop that watches the controller must
call `gamepad` again on every pass. This one shows A, B, X, Y, LT and RT on the
Driver Hub as you press them:

```lua
function show_gamepad()
  while true do
    local pad = gamepad(1)
    telemetry.clear()
    telemetry.add_line("A", pad.a, "B", pad.b, "X", pad.x, "Y", pad.y)
    telemetry.add_line(string.format("LT %.2f  RT %.2f", pad.left_trigger, pad.right_trigger))
    time.sleep(0.02)   -- about 50 snapshots a second
  end
end
```

Start it in the background with `task.start(show_gamepad)` and stop it with
`task.stop()`; see [Task](task.md). While it runs, the Driver Hub updates as
you press buttons:

```
A true B false X false Y false
LT 0.00  RT 0.42
```
