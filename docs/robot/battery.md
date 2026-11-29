# Battery

`battery.voltage()` is the [battery](https://ftc-docs.firstinspires.org/en/latest/control_hard_compon/rc_components/power_distr/power-distr.html)
voltage in volts:

```lua
> battery.voltage()
12.89
```

Every Control Hub and Expansion Hub measures the voltage it receives. With more
than one hub, `battery.voltage` gives the lowest reading, because that hub is
the first to suffer when the voltage sags. If no hub reports a voltage, it is
`0`.

A fully charged 12 V FTC battery reads about 13 V or more, and it drops under
load, for example while the drivetrain accelerates.

A quick way to keep an eye on the battery is to show its voltage in the
[telemetry](telemetry.md) on the Driver Hub:

```lua
> telemetry.add_line(string.format("Battery %.1f V", battery.voltage()))
```

The Driver Hub then shows `Battery 12.9 V`.

One way to use the battery voltage is to compensate the motor power.
[`motor.set_power`](motors.md#power) gives a fraction of the battery voltage, so
the same power turns a motor more slowly on a tired battery. To get the same
speed, scale the power by a reference voltage, here 12 V, over the voltage now:

```lua
function compensated(p)
  return math.clamp(p * 12 / battery.voltage(), -1, 1)
end
```

```lua
> compensated(0.6)
0.55857253685027
> motor.set_power("flywheel", compensated(0.6))
0.55857253685027
```

At 12.89 V that gives 0.56, and at 10.5 V it gives 0.69. With an encoder,
[`motor.set_velocity`](motors.md#velocity) does this for you.
