# Motors

A DC motor is named by the string it has in the robot configuration on the
Driver Hub, such as `"front_left_drive"` or `"flywheel"`. There is nothing to
look up first: every `motor` function takes that name.

This program spins the flywheel as hard as the right trigger on gamepad 1 is
pressed:

```lua
function spin()
  while true do
    motor.set_power("flywheel", gamepad(1).right_trigger)
    time.sleep(0.02)
  end
end

task.start(spin)
```

The trigger reads from 0 when released to 1 when fully pressed, which is
exactly the range of a motor power. Stop it with `task.stop()` (see
[Task](task.md)), then `motor.set_power("flywheel", 0)`, because a stopped task
leaves the motor at its last power. Pressing STOP on the Driver Hub stops
every motor.

A typo in a name, or a device that isn't a DC motor, is reported with the name:

```lua
> motor.set_power("moter", 0.1)
stdin:1: No motor named "moter" in the robot configuration
```

## direction

`motor.direction(name)` is `"forward"` or `"reverse"`: which way a positive
power turns the motor.

```lua
> motor.direction("front_left_drive")
forward
```

## set_direction

`motor.set_direction(name, d)` sets the direction to `"forward"` or
`"reverse"`, and returns it.

On a drivetrain, the motors on one side are mounted the other way round.
Reverse them once, and the same positive power then drives every wheel forward:

```lua
> motor.set_direction("front_left_drive", "reverse")
reverse
> motor.direction("front_left_drive")
reverse
```

## zero_power_behavior

`motor.zero_power_behavior(name)` is what the motor does when its power is 0:
`"brake"` or `"float"`.

```lua
> motor.zero_power_behavior("front_left_drive")
brake
```

## set_zero_power_behavior

`motor.set_zero_power_behavior(name, b)` sets what the motor does when its
power is 0, and returns it. `b` is one of:

- `"brake"`: the motor resists turning, so it stops quickly and holds its
  place. Use it for a drivetrain, so the robot stops where the driver lets go
  of the stick instead of rolling on.
- `"float"`: the motor turns freely and slows down only by friction. Use it
  for a flywheel or launcher: a heavy wheel that is stopped hard puts a lot of
  strain on the motor and gearbox, and spins down gently instead.

```lua
> motor.set_zero_power_behavior("front_left_drive", "brake")
brake
> motor.set_zero_power_behavior("flywheel", "float")
float
```

Set it once at the start of the program, rather than relying on the default.
It changes nothing while the motor has power.

## run_mode

`motor.run_mode(name)` is the mode the motor controller is in:
`"run_without_encoder"`, `"run_using_encoder"`, `"stop_and_reset_encoder"` or
`"run_to_position"`.

```lua
> motor.run_mode("flywheel")
run_without_encoder
```

## set_run_mode

`motor.set_run_mode(name, m)` switches the motor to mode `m`, and returns it.
For example, switch the flywheel to `"run_using_encoder"`, spin it, and read
its speed:

```lua
> motor.set_run_mode("flywheel", "run_using_encoder")
run_using_encoder
> motor.set_power("flywheel", 0.5)
0.5
> motor.velocity("flywheel")
1455
```

`m` is one of these
[`DcMotor.RunMode`](https://javadoc.io/doc/org.firstinspires.ftc/RobotCore/latest/com/qualcomm/robotcore/hardware/DcMotor.RunMode.html)
values:

- `"run_without_encoder"`
- `"run_using_encoder"`
- `"run_to_position"`, after
  [`motor.set_target_position`](#set_target_position)
- `"stop_and_reset_encoder"`

## current_position

`motor.current_position(name)` is where the encoder is, in encoder ticks
counted from the last reset:

```lua
> motor.current_position("flywheel")
2359
```

To count from zero again, reset the encoder, then switch back to a mode that
runs the motor:

```lua
> motor.set_run_mode("flywheel", "stop_and_reset_encoder")
stop_and_reset_encoder
> motor.current_position("flywheel")
0
> motor.set_run_mode("flywheel", "run_using_encoder")
run_using_encoder
```

## target_position

`motor.target_position(name)` is the position, in encoder ticks, that the
motor was last asked to go to:

```lua
> motor.target_position("flywheel")
0
```

## set_target_position

`motor.set_target_position(name, t)` sets the target position to `t` encoder
ticks, and returns it. Ticks are whole numbers, so `t` is rounded, and the
result shows what was sent:

```lua
> motor.set_target_position("flywheel", 300)
300
> motor.set_target_position("flywheel", 1.5 * 537.7)
807
```

The motor moves to the target only in the `"run_to_position"` mode, and only
with a power to move it. The power is the top speed on the way there, and the
hub slows the motor down as it gets close. This is how an arm or a lift moves
to a set height. Here the flywheel turns to 300 ticks at 30% power:

```lua
> motor.set_target_position("flywheel", 300)
300
> motor.set_run_mode("flywheel", "run_to_position")
run_to_position
> motor.set_power("flywheel", 0.3)
0.3
> motor.current_position("flywheel")
292
```

The motor keeps holding the target, so move it again by giving it a new one. A
[velocity](#set_velocity) also works as the top speed.

`"run_to_position"` without a target is an error:

```lua
> motor.set_run_mode("flywheel", "run_to_position")
stdin:1: motor.set_run_mode needs a target first: call motor.set_target_position
```

!!! warning "Start slow"

    The motor pushes as hard as the power allows to reach the target. If the
    target is past the end of an arm's travel, or the encoder isn't plugged
    in, it keeps pushing. Try a small power first, and stop it with
    `motor.set_power(name, 0)`.

## power

`motor.power(name)` is the power the motor was last given:

```lua
> motor.power("flywheel")
0.1
```

## set_power

`motor.set_power(name, p)` runs the motor at power `p`, from -1 to 1, and
returns it, so you can see what was sent to the motor. 0 stops it.

```lua
> motor.set_power("flywheel", 0.1)
0.1
> motor.set_power("flywheel", 0)
0
```

The power is a fraction of the battery voltage. A negative power turns the
motor the other way. A power outside -1 to 1 is an error instead of being
silently clipped, so a mistake in a formula shows up at once:

```lua
> motor.set_power("flywheel", 1.5)
stdin:1: motor.set_power expects a power from -1 to 1, got: 1.5
```

To limit a computed power on purpose, use `math.clamp`, for example
`motor.set_power("flywheel", math.clamp(p, 0, 0.2))`.

`motor.set_power` switches the motor to `"run_without_encoder"`, so the power
means the same thing whether or not an encoder is plugged in. A motor in
`"run_to_position"` stays there, and the power is its top speed on the way to
the [target](#set_target_position).

## velocity

`motor.velocity(name)` is the speed the encoder measures, in encoder ticks per
second:

```lua
> motor.velocity("flywheel")
1192
```

The number of ticks in one turn depends on the motor; check its data sheet.

## set_velocity

`motor.set_velocity(name, v)` asks the hub to hold a speed of `v` encoder ticks
per second, and returns it. A flywheel should spin at the same speed no matter
how charged the battery is, and with an encoder plugged in, this does that:

```lua
> motor.set_velocity("flywheel", 1200)
1200
> motor.velocity("flywheel")
1192
> motor.set_velocity("flywheel", 0)
0
```

The measured speed settles close to the target after a moment. A negative
velocity turns the motor the other way.

`motor.set_velocity` switches the motor to `"run_using_encoder"`, and a later
`motor.set_power` switches it back, so the two can be mixed on one motor. A
motor in `"run_to_position"` stays there, as with `motor.set_power`.

!!! warning "Check the encoder cable first"

    The hub keeps raising the power until the encoder reports the target
    speed. If the encoder isn't plugged in, that never happens, and the motor
    runs at full power. Try a small velocity first and watch
    `motor.velocity(name)`.

## pidf

`motor.pidf(name)` is the set of gains the hub uses to hold a speed for
[`motor.set_velocity`](#set_velocity):

```lua
> motor.pidf("flywheel")
{p = 10, i = 3, d = 0, f = 0}
```

The numbers shown are typical defaults; yours depend on the motor.

## set_pidf

`motor.set_pidf(name, gains)` changes those gains and returns the full set. A
gain that is left out becomes 0:

```lua
> motor.set_pidf("flywheel", {p = 20, f = 14})
{p = 20, i = 0, d = 0, f = 14}
```

Each gain must be 0 or more. `f` gives power in proportion to the target
speed, and `p`, `i` and `d` correct the error between the target and the
measured speed. [PIDF Tuning](../examples/pidf-tuning.md) shows how to pick
them for a flywheel.

Keep the gains you start with, so you can go back to them:

```lua
> original = motor.pidf("flywheel")
> motor.set_pidf("flywheel", original)
{p = 10, i = 3, d = 0, f = 0}
```

The hub does not keep the gains for good. After it restarts, they are back to
the defaults.
