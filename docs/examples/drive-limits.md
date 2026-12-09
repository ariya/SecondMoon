# Drive Limits

How fast can the robot drive, how quickly does it get there, and how fast can it
turn? A program that drives on its own, such as one that follows a path in
autonomous, must not ask for more than the robot can do. Rather than guessing,
let the robot measure its own limits.

![On the left, a robot seen from above drives forward at full power past a line at 60 inches, rolls a little past it and stops, then turns right on the spot for 1.5 seconds, about one and a half turns. On the right, two charts with the same time axis, from 0 to 4.5 seconds, fill in as it moves. The top one shows the speed: it rises at an almost steady rate, levels off sharply, and drops to zero, even faster, when the power is cut. Dots show the speeds a real robot read, which wobble a little around the curve. From them, the max speed is 82.3 in/s, the average of the shaded last 0.25 seconds. A dotted line marks 90% of the max speed, reached after 0.67 seconds, and a red line from the start to that point has a slope of 110 in/s², the average acceleration. The bottom one shows the turn rate, which stays at zero until the turn starts at 3 seconds, then rises the same way and levels off at 7.05 rad/s, reaching 90% of it 0.39 seconds into the turn. A ring follows each chart as it fills in.](drive-limits.svg#only-light)
![On the left, a robot seen from above drives forward at full power past a line at 60 inches, rolls a little past it and stops, then turns right on the spot for 1.5 seconds, about one and a half turns. On the right, two charts with the same time axis, from 0 to 4.5 seconds, fill in as it moves. The top one shows the speed: it rises at an almost steady rate, levels off sharply, and drops to zero, even faster, when the power is cut. Dots show the speeds a real robot read, which wobble a little around the curve. From them, the max speed is 82.3 in/s, the average of the shaded last 0.25 seconds. A dotted line marks 90% of the max speed, reached after 0.67 seconds, and a red line from the start to that point has a slope of 110 in/s², the average acceleration. The bottom one shows the turn rate, which stays at zero until the turn starts at 3 seconds, then rises the same way and levels off at 7.05 rad/s, reaching 90% of it 0.39 seconds into the turn. A ring follows each chart as it fills in.](drive-limits-dark.svg#only-dark)

This example uses [`mecanum_drive`](mecanum-drive.md#wheel-powers) from
[Mecanum Drive](mecanum-drive.md), with the motor directions and the `"brake"`
zero power behavior set up as shown there. It reads the speed from a
[Pinpoint](../robot/pinpoint.md), so set it up first with the
[`pinpoint.init`](../robot/pinpoint.md#init) that
[Pinpoint Calibration](pinpoint-calibration.md) gave you, for example:

```lua
> pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7}
ready
```

The drawing shows the robot driving forward at full power, then turning on the
spot at full power. Both the speed and the turn rate rise quickly at first,
then more and more slowly, and level off. From these two curves, the robot
finds its three limits:

- **Max speed**, in inches per second (in/s)
- **Acceleration**, in inches per second per second (in/s²)
- **Turn rate**, in radians per second (rad/s)

The max speed is where the speed levels off. Since the readings wobble a little
on a real robot, it is the average of the last 0.25 s.

The acceleration is how quickly the speed goes up. The motors push hardest at
the start and less and less as the robot nears its max speed, so there is no
single value. Instead, take the average up to 90% of the max speed, the slope
of the red line. The last 10% takes a long time and would make the average too
low.

The turn rate is the max speed of a turn on the spot. It is measured the same
way as the max speed, from the last 0.25 s of the turn.

If you have used Road Runner, this does the same job as its
[`MaxVelocityTuner` and `MaxAngularVeloTuner`](https://learnroadrunner.com/drive-constants.html#base-constraints).

## Sprint

`sprint` drives forward at full power until the robot has gone the given number
of inches, or for at most 3 seconds. Every 20 ms it reads
[`pinpoint.velocity`](../robot/pinpoint.md#velocity) and keeps the time and the
speed. It returns them all, in a table:

```lua
function sprint(distance)
  local start = pinpoint.pose()
  local t0 = time.elapsed()
  local samples = {}
  mecanum_drive(1, 0, 0)
  while true do
    time.sleep(0.02)
    local p = pinpoint.pose()
    local v = pinpoint.velocity()
    local t = time.elapsed() - t0
    samples[#samples + 1] = {t = t, v = math.sqrt(v.x * v.x + v.y * v.y)}
    local dx, dy = p.x - start.x, p.y - start.y
    if math.sqrt(dx * dx + dy * dy) >= distance or t >= 3 then
      break
    end
  end
  mecanum_drive(0, 0, 0)
  return samples
end
```

The speed is the length of the velocity, `math.sqrt(v.x * v.x + v.y * v.y)`,
and the distance is measured from where the robot started. So both stay right
even if the robot drifts a little to the side, or does not start at 0.

`steady` takes the samples and finds the max speed, the average of the last
0.25 s. It returns it, then when the speed first reached 90% of it, then
whether the speed was still going up at the end, by more than 3% of the top
speed:

```lua
function steady(samples)
  local last = samples[#samples]
  local sum, n, first = 0, 0, nil
  for _, s in ipairs(samples) do
    if s.t >= last.t - 0.25 then
      first = first or s
      sum = sum + s.v
      n = n + 1
    end
  end
  local top = sum / n
  local rising = last.v - first.v > 0.03 * top
  for _, s in ipairs(samples) do
    if s.v >= 0.9 * top then
      return top, s.t, rising
    end
  end
end
```

Try it. **The robot drives 5 feet at full speed**, and rolls on for more than
1.5 feet after it stops, so give it at least 4 tiles of clear floor in front:

```lua
> samples = sprint(60)
> #samples
29
> samples[1]
{t = 0.062047714000016, v = 4.9269556653605}
> samples[#samples]
{t = 1.074963858, v = 81.164331458691}
> steady(samples)
82.340498990814	0.67313260899999	false
```

The robot read the speed 29 times in just over a second, about every 36 ms
rather than 20 ms, since reading the Pinpoint takes time too. It reached a top
speed of about 82.3 in/s, and 90% of it after 0.67 s, so the acceleration is
about 0.9 × 82.3 / 0.67 = 110 in/s². `false` means that the speed had stopped
going up. If it says `true`, the speed was still going up a little at the end,
so the real max speed is a bit higher.

## Whirl

`whirl` does the same for turning. It turns right on the spot at full power for
the given number of seconds and keeps the turn rate. A turn takes no room, so it
runs for a set time instead of a distance:

```lua
function whirl(seconds)
  local t0 = time.elapsed()
  local samples = {}
  mecanum_drive(0, 0, 1)
  while true do
    time.sleep(0.02)
    local t = time.elapsed() - t0
    samples[#samples + 1] = {t = t, v = math.abs(pinpoint.velocity().heading)}
    if t >= seconds then
      break
    end
  end
  mecanum_drive(0, 0, 0)
  return samples
end
```

Turning right makes the heading go down, so `whirl` keeps the size of the turn
rate, with `math.abs`, and `steady` works on it unchanged:

```lua
> spin = whirl(1.5)
> steady(spin)
7.0516489346822	0.394403082	false
```

The robot turns at about 7 radians per second, more than a full turn
(2π ≈ 6.3 radians) each second.

## Measure them all

`measure_limits` puts it all together. It sprints 60 inches, waits for the
robot to come to rest, whirls for 1.5 seconds, then prints the results and
returns them in a table:

```lua
function measure_limits()
  local volts = battery.voltage()
  local speed, speed_time, speed_rising = steady(sprint(60))
  time.sleep(1)
  local turn, turn_time, turn_rising = steady(whirl(1.5))
  local accel = 0.9 * speed / speed_time
  print(string.format("Battery    %.1f V", volts))
  print(string.format("Max speed  %.1f in/s, 90%% after %.2f s", speed, speed_time))
  print(string.format("Turn rate  %.2f rad/s (%.0f°/s), 90%% after %.2f s", turn, math.deg(turn), turn_time))
  print(string.format("Accel      %.0f in/s²", accel))
  if speed_rising or turn_rising then
    print("Still speeding up at the end, so give it more room or time")
  end
  return {max_speed = speed, max_accel = accel, max_turn_rate = turn}
end
```

Put the robot back at the start, with the same 4 tiles of clear floor, and run
it:

```lua
> measure_limits()
Battery    13.6 V
Max speed  82.3 in/s, 90% after 0.67 s
Turn rate  7.21 rad/s (413°/s), 90% after 0.41 s
Accel      110 in/s²
{max_speed = 82.349972612946, max_accel = 109.81175384994, max_turn_rate = 7.2124682532416}
```

If it says "Still speeding up at the end", the robot ran out of room or time
before it reached its max speed, so the numbers are too low. Give `sprint` more
distance or `whirl` more time.

Write the three numbers down. They are only right for the robot as it is now:

- **Battery.** The motors turn faster on a full battery, so
  measure with a charged one. `measure_limits` reads the
  [battery](../robot/battery.md) before it starts, so that you can tell two
  runs apart.
- **Build.** A heavier robot speeds up more slowly, and
  weight far from the center, such as a shooter or an arm, makes it slower to
  start turning. Measure again after changing the drivetrain or adding weight.
  Small changes are covered by the margin below.

When a program uses them:

- **Use less than the full limits.** A robot that drives at exactly its top
  speed has nothing left to catch up when it falls behind. Asking for about 80%
  leaves room for that.
- **Turning while driving has a limit too.** In a curve, the wheels must also
  push the robot sideways, or it slides wide. That sideways acceleration is
  hard to measure safely, as the robot would have to drive faster and faster
  in circles until it slides. Start with the same value as `max_accel`, and
  lower it if the robot slides wide in curves.

Next, drive relative to the field with a
[field-centric drive](field-centric-drive.md).
