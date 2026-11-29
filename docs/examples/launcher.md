# Launcher Motor

If a [motor](../robot/motors.md) is connected, such as a flywheel that launches
artifacts, you can control it from your laptop. Assuming the motor is named
`flywheel` in the robot configuration, this sets its direction, spins it for
three seconds, and then stops it:

```lua
motor.set_direction("flywheel", "reverse")
motor.set_zero_power_behavior("flywheel", "float") -- spin down gently
motor.set_power("flywheel", 0.8)                   -- spin with 80% power
time.sleep(3)                                      -- for 3 seconds
motor.set_power("flywheel", 0)                     -- then stop
```

If the flywheel spins the wrong way, use `"forward"` instead of `"reverse"`.

With `"float"`, the flywheel isn't stopped hard at power 0, it coasts and spins
down by itself over a few seconds, which is easier on the motor and its
gearbox (see [set_zero_power_behavior](../robot/motors.md#set_zero_power_behavior)).

Next, hold the flywheel at a steady speed with [PIDF tuning](pidf-tuning.md).
