# Function Reference

Every function Second Moon has, grouped by the page that explains it. The
library functions work as in Lua 5.1; [Differences](differences.md) lists
where they don't.

## Language

| Area | Functions | Page |
| --- | --- | --- |
| Basics | `print tostring tonumber type` | [Syntax](../language/basics.md) |
| Tables | `pairs ipairs next table.insert table.remove table.concat table.sort table.unpack` | [Tables](../language/tables.md) |
| Strings | `string.len string.sub string.upper string.lower string.rep string.reverse string.format string.find` | [Strings](../language/strings.md) |
| Errors | `error assert pcall` | [Errors](../language/errors.md) |
| Math | `math.abs math.floor math.ceil math.sqrt math.sin math.cos math.tan math.asin math.acos math.atan math.exp math.log math.pow math.fmod math.deg math.rad math.min math.max math.random math.randomseed math.pi math.huge` | |
| Robot helpers | `math.clamp math.deadband math.lerp math.wrap_degrees math.wrap_radians` | [Functions](../language/functions.md#robot-helpers) |

`math.atan(y, x)` takes an optional second value, and then gives the angle of
the point `(x, y)`, as `atan2` does in other languages. `math.log(x, base)`
takes an optional base. Angles are in radians; `math.deg` and `math.rad`
convert.

## On the robot

| Area | Functions | Page |
| --- | --- | --- |
| Telemetry | `telemetry.add_line telemetry.clear` | [Telemetry](../robot/telemetry.md) |
| Time | `time.elapsed time.sleep` | [Time](../robot/time.md) |
| Tasks | `task.start task.stop task.running` | [Task](../robot/task.md) |
| Gamepad | `gamepad` | [Gamepad](../robot/gamepad.md) |
| Battery | `battery.voltage` | [Battery](../robot/battery.md) |
| IMU | `imu.init imu.reset_yaw imu.angles imu.yaw imu.pitch imu.roll` | [IMU](../robot/imu.md) |
| Motors | `motor.set_power motor.power motor.set_velocity motor.velocity motor.set_pidf motor.pidf motor.set_direction motor.direction motor.set_zero_power_behavior motor.zero_power_behavior motor.set_run_mode motor.run_mode motor.set_target_position motor.target_position motor.current_position` | [Motors](../robot/motors.md) |
| Servos | `servo.set_position servo.position servo.set_direction servo.direction crservo.set_power crservo.power crservo.set_direction crservo.direction` | [Servos](../robot/servos.md) |
| Pinpoint | `pinpoint.init pinpoint.pose pinpoint.velocity pinpoint.reset pinpoint.status` | [Pinpoint](../robot/pinpoint.md) |
| Publish | `publish.setup` | [Publish](../robot/publish.md) |
| Version | `version` | [REPL](repl.md#version) |

## Written in Lua

The robot helpers and `publish.setup` are written in Lua itself, and loaded
when the OpMode starts. They are ordinary functions, so you can define them
again from the REPL; [Functions](../language/functions.md#robot-helpers) shows
their code.

```lua
> math.clamp(1.3, -1, 1)
1
> math.deadband(0.02, 0.05)
0
> math.wrap_degrees(350)
-10
> math.lerp(0, 10, 0.5)
5
```

## Argument checks

Functions check their arguments, and the error names the function, so a
mistake shows up as:

```lua
> math.floor("x")
stdin:1: bad argument #1 to 'math.floor' (number expected, got string)
> motor.set_power("flywheel", "fast")
stdin:1: motor.set_power expects a number, got: "fast"
```
