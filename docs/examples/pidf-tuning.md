# PIDF Tuning

A flywheel should launch every artifact at the same speed, whether the battery
is full or nearly empty, and it should get back to that speed quickly after
each shot. [`motor.set_velocity`](../robot/motors.md#set_velocity) asks the hub
to hold a speed, and four gains decide how well it does that:

- `f` (feedforward): power for the target speed. It does most of the work.
- `p` (proportional): power for the error, the gap between target and
  measured speed. It recovers the speed after a shot.
- `i` (integral): the error added up over time. It removes a small leftover
  gap.
- `d` (derivative): reacts to how fast the error changes. A flywheel rarely
  needs it, so it stays 0.

The hub's default gains work for many motors, but not well for a heavy
flywheel. This page follows the
[REV PIDF tuning guide](https://docs.revrobotics.com/first-global/fgc-pid):
measure the top speed, then work out the gains from it.

Start with the [Launcher Motor](launcher.md) setup:

```lua
> motor.set_direction("flywheel", "reverse")
reverse
> motor.set_zero_power_behavior("flywheel", "float")
float
```

First, measure the top speed. With a fully charged battery, run the flywheel
at full power for three seconds and keep the highest speed the encoder
reports:

```lua
function max_velocity(name)
  motor.set_power(name, 1)
  local deadline = time.elapsed() + 3
  local top = 0
  while time.elapsed() < deadline do
    time.sleep(0.02)
    top = math.max(top, motor.velocity(name))
  end
  motor.set_power(name, 0)
  return top
end
```

If you stop it before the three seconds are up, the flywheel keeps spinning,
so stop it with `motor.set_power("flywheel", 0)`. Pressing STOP on the Driver
Hub stops it too.

```lua
> top = max_velocity("flywheel")
> top
2979
```

The speed is in encoder ticks per second. From it, the
[REV guide](https://docs.revrobotics.com/first-global/fgc-pid) works out a
starting point for the gains. `f` is 32767 divided by the top speed.
The hub's controller works in units where 32767 is full power, so with this
`f` alone, the target speed asks for about the power that gives that speed.
`p` is a tenth of `f`, `i` is a tenth of `p`, and `d` stays 0.

As a function, with the gains rounded to three decimals so they are easy to
read and type:

```lua
function velocity_gains(max_v)
  local function round(x) return math.floor(x * 1000 + 0.5) / 1000 end
  local f = 32767 / max_v
  local p = 0.1 * f
  local i = 0.1 * p
  return {p = round(p), i = round(i), d = 0, f = round(f)}
end
```

```lua
> velocity_gains(top)
{p = 1.1, i = 0.11, d = 0, f = 10.999}
```

Apply them with [`motor.set_pidf`](../robot/motors.md#set_pidf). The hub
forgets the gains when it restarts, so set them at the start of your program,
before the flywheel spins. Write the numbers in as constants rather than
calling `velocity_gains`, since that needs the top speed, and measuring it
again spins the flywheel at full power for three seconds every time the
program starts. The gains stay the same as long as the flywheel does:

```lua
> motor.set_pidf("flywheel", {p = 1.1, i = 0.11, f = 10.999})
{p = 1.1, i = 0.11, d = 0, f = 10.999}
> motor.set_velocity("flywheel", 1450)
1450
```

These gains are a starting point. The flywheel may overshoot the target a
little and take a few seconds to settle, so adjust `p` and `i` if needed.

Next, drive a whole robot with a [tank drivetrain](tank-drive.md).
