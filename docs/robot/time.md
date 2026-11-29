# Time

The `time` functions measure time on the robot, like the SDK's
[`ElapsedTime`](https://javadoc.io/doc/org.firstinspires.ftc/RobotCore/latest/com/qualcomm/robotcore/util/ElapsedTime.html).
All times are in seconds.

## elapsed

`time.elapsed()` is the number of seconds since START was pressed on the Driver
Hub:

```lua
> time.elapsed()
1.169886822
> string.format("%.1f s", time.elapsed())
1.2 s
```

It tells you how far into the match you are: autonomous lasts 30 seconds and
TeleOp 2 minutes. Before START it counts from INIT, and every press of INIT
starts a new count.

## sleep

`time.sleep(s)` pauses for `s` seconds, so `time.sleep(0.02)` is 20
milliseconds.

To do something for a fixed duration, set a deadline once, then compare against
it each round:

```lua
function drive_for(seconds)
  local deadline = time.elapsed() + seconds
  while time.elapsed() < deadline do
    print("driving")   -- e.g. set the motor power
    time.sleep(0.5)
  end
end
```

This is the usual "drive for two seconds" shape:

```lua
> drive_for(2)
driving
driving
driving
driving
```

A time of zero or less does not wait at all, so
`time.sleep(deadline - time.elapsed())` is safe even after the deadline.

To measure how long something takes, read the time before and after:

```lua
> start = time.elapsed()
> drive_for(1)
driving
driving
> time.elapsed() - start
1.00104957
```
