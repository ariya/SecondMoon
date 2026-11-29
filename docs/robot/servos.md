# Servos

A servo is named by the string it has in the robot configuration on the
Driver Hub, such as `"claw"` or `"wrist"`. As with [motors](motors.md),
every `servo` function takes that name.

This program moves the claw as far as the right trigger on gamepad 1 is
pressed:

```lua
function grip()
  while true do
    servo.set_position("claw", gamepad(1).right_trigger)
    time.sleep(0.02)
  end
end

task.start(grip)
```

The trigger reads from 0 when released to 1 when fully pressed, which is
exactly the range of a servo position. Stop it with `task.stop()` (see
[Task](task.md)).

The `servo` functions are for standard servos, configured as *Servo*. A servo
configured as *Continuous Rotation Servo* turns round and round, like a small
motor, which suits an intake roller or a turntable. It has its own `crservo`
functions, and is given a power instead of a position. There is no encoder, so
there is no velocity to set or read.

A typo in a name, or a device of the wrong kind, is reported with the name:

```lua
> servo.set_position("clow", 0.3)
stdin:1: No servo named "clow" in the robot configuration
> crservo.set_power("claw", 0.5)
stdin:1: No continuous rotation servo named "claw" in the robot configuration
```

## direction

`servo.direction(name)` is `"forward"` or `"reverse"`: which end of its travel
0 is. `crservo.direction(name)` is which way a positive power turns it.

```lua
> servo.direction("left_claw")
forward
> crservo.direction("intake")
forward
```

## set_direction

`servo.set_direction(name, d)` and `crservo.set_direction(name, d)` set the
direction to `"forward"` or `"reverse"`, and return it.

Two servos that mirror each other, such as the two sides of a claw, turn the
opposite way for the same position. Reverse one, and the same position moves
both the same way:

```lua
> servo.set_direction("left_claw", "reverse")
reverse
> servo.direction("left_claw")
reverse
```

Reversed, a position `p` moves the servo to where `1 - p` would move it
forward. A reversed continuous rotation servo turns the other way for the same
power:

```lua
> crservo.set_direction("intake", "reverse")
reverse
```

## position

`servo.position(name)` is the position the servo was last given:

```lua
> servo.position("claw")
0.3
```

A servo cannot tell where it is, so this is only what it was last told, not a
measurement. If something blocks the arm, the two differ.

## set_position

`servo.set_position(name, p)` moves the servo to position `p`, from 0 to 1,
and returns it, so you can see what was sent to the servo.

```lua
> servo.set_position("claw", 0.3)
0.3
```

0 and 1 are the two ends of the servo's travel, and 0.5 is the middle.
`servo.set_position` returns at once, while the servo is still on its way; it
then holds that position until it is given another. A servo stays limp until it
is first given a position.

Anything outside 0 to 1 is an error rather than being cut down silently:

```lua
> servo.set_position("claw", 1.5)
stdin:1: servo.set_position expects a position from 0 to 1, got: 1.5
```

Use `math.clamp` to limit a computed position on purpose, e.g.
`servo.set_position("claw", math.clamp(p, 0, 1))`.

## power

This applies only to continuous rotation servos; a standard servo has a
[position](#position) instead. `crservo.power(name)` is the power it was last
given:

```lua
> crservo.power("intake")
0.5
```

## set_power

This applies only to continuous rotation servos; a standard servo is moved with
[set_position](#set_position) instead. `crservo.set_power(name, p)` runs it at
power `p`, from -1 to 1, and returns it. 0 stops it. As with
`motor.set_power`, a power outside -1 to 1 is an error.

```lua
> crservo.set_power("intake", 0.5)
0.5
> crservo.set_power("intake", 0)
0
```
