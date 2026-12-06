# Pinpoint Calibration

A correctly calibrated [Pinpoint](../robot/pinpoint.md) keeps x and y of
[`pinpoint.pose`](../robot/pinpoint.md#pose) constant when the robot turns on
its own center, since the center does not move.

![Left: top view of a robot that drives north, turns sharply toward the east, then goes straight, with a dot for every sample of the pose. Below it, x of the pose over three seconds goes up to about 11 inches in the first second, then flattens out near 14 inches once the robot heads east, one dot per sample. Right: top view of a robot turning on its own center. Below it, x of the pose over three seconds stays almost flat near 0, wobbling by about half an inch, on the same scale as the left chart, one dot per sample.](pinpoint-calibration-intro.svg#only-light)
![Left: top view of a robot that drives north, turns sharply toward the east, then goes straight, with a dot for every sample of the pose. Below it, x of the pose over three seconds goes up to about 11 inches in the first second, then flattens out near 14 inches once the robot heads east, one dot per sample. Right: top view of a robot turning on its own center. Below it, x of the pose over three seconds stays almost flat near 0, wobbling by about half an inch, on the same scale as the left chart, one dot per sample.](pinpoint-calibration-intro-dark.svg#only-dark)

If the pose does not stay constant while the robot turns, the pod offsets, given
to [`pinpoint.init`](../robot/pinpoint.md#init), are incorrect. Rather than
measuring them with a ruler, a robot with a
[mecanum drivetrain](mecanum-drive.md) can turn around a few times and infer
the pod offsets.

This example uses [`mecanum_drive`](mecanum-drive.md#wheel-powers) from
[Mecanum Drive](mecanum-drive.md), with the motor directions and the `"brake"`
zero power behavior set up as shown there, so that the robot stops where it
stops turning.

## How it works

When the robot turns on the spot, its center does not move. So with the right
offsets, x and y of [`pinpoint.pose`](../robot/pinpoint.md#pose) stay at
(0, 0) the whole turn. The Pinpoint only sees its pods, which roll along as the
robot turns, and it uses the offsets to take that rolling away. With a wrong
offset, some is left, so x and y drift away during the turn and come back only
when the turn is complete.

So the robot can measure its own offsets. Set `x_offset` and `y_offset` to 0
in [`pinpoint.init`](../robot/pinpoint.md#init), turn on the spot, and watch x
and y go up and down. How far they go gives the offsets, and that is what
[`find_offsets`](#find-the-offsets) measures.

The drawing shows it for the X pod alone, with the Y offset already right. The
X pod is 3 inches to the right of the center C, so its offset should be −3 in,
but it is set to 0. The Pinpoint then tracks P, 3 inches to the right of C:

![Left: top view of the robot, front up. The X pod is 3 inches to the right of the center C, but its offset is set to 0, so the Pinpoint tracks the point P, 3 inches to the right of C. As the robot turns right, P goes round C, and it is behind C at −90°, on the left at −180° and in front at −270°. Right: x of the tracked point during three turns, on the same scale. With the x offset set to 0, x follows a wave that goes down to −3 inches at −90° and up to +3 inches at −270°, once per turn, so the wave is as high as the x offset. With the x offset set to −3 inches, the Pinpoint tracks C and x stays at 0.](pinpoint-calibration.svg#only-light)
![Left: top view of the robot, front up. The X pod is 3 inches to the right of the center C, but its offset is set to 0, so the Pinpoint tracks the point P, 3 inches to the right of C. As the robot turns right, P goes round C, and it is behind C at −90°, on the left at −180° and in front at −270°. Right: x of the tracked point during three turns, on the same scale. With the x offset set to 0, x follows a wave that goes down to −3 inches at −90° and up to +3 inches at −270°, once per turn, so the wave is as high as the x offset. With the x offset set to −3 inches, the Pinpoint tracks C and x stays at 0.](pinpoint-calibration-dark.svg#only-dark)

As the robot turns right, P goes round C, and x, how far P is to the front,
goes up and down once per turn. After a quarter turn, at −90°, P is behind C
and x is −3 in, exactly the X offset. After three quarters, at −270°, P is in
front and x is +3 in. With the offset set to −3 in, the Pinpoint tracks C
itself, which does not move, so x stays at 0. So the height of the wave is the
X offset, and three turns give three waves to measure it from.

## Spin and record

`spin` turns the robot on the spot at power 0.4, enough to overcome the
friction of the floor, until the Pinpoint has counted the given number of full
turns. A positive number turns it right, and a negative one, such as
`spin(-2)`, turns it left. It reads the pose every 100 ms, prints it after
every quarter turn, and returns all the poses it read, in a table:

```lua
function spin(turns)
  local power = 0.4
  if turns < 0 then
    power = -1 * power
  end
  mecanum_drive(0, 0, power)
  local prev = pinpoint.pose().heading
  local total, shown = 0, 0
  local poses = {}
  while true do
    local p = pinpoint.pose()
    total = total + math.wrap_radians(p.heading - prev)
    prev = p.heading
    poses[#poses + 1] = p
    local quarter = math.floor(math.abs(total) / (math.pi / 2))
    if quarter > shown then
      print(string.format("%5.0f°  x %6.2f  y %6.2f", math.deg(total), p.x, p.y))
      shown = quarter
    end
    if math.abs(total) >= math.abs(turns) * 2 * math.pi then
      break
    end
    time.sleep(0.1)
  end
  mecanum_drive(0, 0, 0)
  return poses
end
```

The heading jumps from -π to π once per turn, so `spin` adds up the change
between two reads, wrapped with
[`math.wrap_radians`](../language/functions.md#robot-helpers), to count the
turns.

Try it first with the offsets you have, for example 0, and spin two turns to
the right:

```lua
> pinpoint.init{pods = "4_bar", x_offset = 0, y_offset = 0}
ready
> local poses = spin(2)
  -99°  x   5.13  y  10.38
 -190°  x  14.40  y   4.79
 -277°  x   9.13  y  -4.31
 -364°  x  -0.20  y   0.53
 -452°  x   4.20  y  10.08
 -551°  x  14.45  y   4.56
 -639°  x   8.91  y  -4.37
 -726°  x  -0.28  y   0.75
```

The quarter-turn lines appear as the robot turns. `spin` returns every pose it
read, about twenty per turn, so keep them in `poses` rather than have the REPL
print them all.

## Find the offsets

`find_offsets` spins to the right, then the same number of turns to the left,
and fits all the poses to the path the tracked point follows. It prints the
offsets and also returns them, so that a program can use them:

```lua
function find_offsets(turns)
  local poses = spin(turns)
  time.sleep(0.5)                -- let the robot come to rest
  for _, p in ipairs(spin(-turns)) do
    poses[#poses + 1] = p
  end
  local n = #poses
  local c, s, x, y, cx_sy, cy_sx = 0, 0, 0, 0, 0, 0
  for _, p in ipairs(poses) do
    local cos_h = math.cos(p.heading)
    local sin_h = math.sin(p.heading)
    c = c + cos_h / n
    s = s + sin_h / n
    x = x + p.x / n
    y = y + p.y / n
    cx_sy = cx_sy + (cos_h * p.x + sin_h * p.y) / n
    cy_sx = cy_sx + (cos_h * p.y - sin_h * p.x) / n
  end
  local d = 1 - c * c - s * s
  local y_offset = (cx_sy - (c * x + s * y)) / d
  local x_offset = (cy_sx - (c * y - s * x)) / d
  print(string.format("x offset %.2f  y offset %.2f", x_offset, y_offset))
  return x_offset, y_offset
end
```

The fit is a least-squares fit of x and y to waves of the heading, explained
below. It does not need the poses to be spread evenly around the turn, nor the
robot to start at 0.

Put the robot on the floor with room to turn. Check first that the pods count
the right way (see [init](../robot/pinpoint.md#init)), since turning on the
spot cannot tell. A pod that counts the wrong way only flips the sign of its offset,
so `find_offsets` gives the right size with the wrong sign, and the robot still
seems to turn perfectly. Only driving straight shows the mistake. Give the same
pod type and directions here, but with both offsets 0. Then turn twice each
way, four turns in all:

```lua
> pinpoint.init{pods = "4_bar", x_offset = 0, y_offset = 0}
ready
> find_offsets(2)
 -100°  x   5.25  y  10.41
 -192°  x  14.48  y   4.42
 -280°  x   8.68  y  -4.43
 -369°  x  -0.37  y   1.08
 -457°  x   4.82  y  10.30
 -544°  x  14.21  y   5.44
 -632°  x   9.69  y  -4.12
 -720°  x  -0.02  y   0.04
   97°  x   7.93  y  -4.55
  185°  x  14.59  y   3.61
  272°  x   6.70  y  10.62
  372°  x  -0.45  y   1.39
  460°  x   8.31  y  -4.49
  548°  x  14.54  y   4.02
  636°  x   6.28  y  10.59
  723°  x  -0.61  y   2.59
x offset -3.00  y offset -7.00
-3.0001061761809	-6.9999160809627
```

The last line shows the two values `find_offsets` returns, the x offset and
the y offset.

The wrong point goes round in a circle and comes back near 0 after every full
turn. After half a turn it is farthest away, at twice the offsets, since 14 is
twice 7, and 6 is twice 3. The turns to the left go round the same circle the
other way. They start where the robot stopped, a little past its last full
turn, so their lines are on other spots of the circle.

As the drawing in [How it works](#how-it-works) shows, with the x offset at 0,
x of the pose follows a wave whose height is the x offset. `find_offsets`
does not trust one point, since noise or a little slip can move any of them.
It looks for the wave that passes as close as possible to all the points, the
one with the smallest sum of squared misses, and takes its height.

When both offsets are wrong, each one adds its own wave to x and to y. For a
heading θ, the tracked point is at

```
x = Cx + (y offset) cos θ − (x offset) sin θ
y = Cy + (y offset) sin θ + (x offset) cos θ
```

where Cx and Cy are where the center C is. The x offset gives the sin wave in
x, as in the drawing, and the y offset gives the cos wave. `find_offsets`
finds the four numbers Cx, Cy, x offset and y offset that fit all the x and y
points best, at once. The heading is read from the Pinpoint, so it is not part
of the guess, and every pose counts the same, wherever in the turn it was
read.

The offsets are measured from the point the robot turns around, which for a
mecanum drivetrain is close to the middle of the four wheels. That is the point
[`pinpoint.pose`](../robot/pinpoint.md#pose) then tracks. If the robot slides
around while it turns, the result is off, so run it two or three times and
compare.

## Auto Calibrate

The pod directions are only a setting of
[`pinpoint.init`](../robot/pinpoint.md#init), so the robot can find them too.
With both pods set to `"forward"`, `find_directions` drives forward, then to the
left, each for half a second at power 0.3. A pod whose reading goes down instead
of up has to be `"reverse"`:

```lua
function find_directions()
  local start = pinpoint.pose()
  mecanum_drive(0.3, 0, 0)    -- forward
  time.sleep(0.5)
  mecanum_drive(0, 0, 0)
  time.sleep(0.5)
  local middle = pinpoint.pose()
  mecanum_drive(0, -0.3, 0)   -- to the left
  time.sleep(0.5)
  mecanum_drive(0, 0, 0)
  time.sleep(0.5)
  local finish = pinpoint.pose()
  local x_dir = "reverse"
  if middle.x > start.x then x_dir = "forward" end
  local y_dir = "reverse"
  if finish.y > middle.y then y_dir = "forward" end
  print("X pod " .. x_dir .. " and Y pod " .. y_dir)
  return x_dir, y_dir
end
```

Try it. The robot drives for 1 second in all, so leave some space around it on
every side. Set both pods to `"forward"` first, which is what
[`pinpoint.init`](../robot/pinpoint.md#init) does when you leave the directions
out:

```lua
> pinpoint.init{pods = "4_bar", x_offset = 0, y_offset = 0}
ready
> find_directions()
X pod forward and Y pod forward
forward	forward
```

Here both pods count the right way. A pod reported as `reverse` needs
`x_direction = "reverse"` or `y_direction = "reverse"` in
[`pinpoint.init`](../robot/pinpoint.md#init).

`spin_calibrate` puts it all together. Give it only the pod type. It finds the
pod directions, finds the offsets with two turns each way, gives both to the
Pinpoint, then turns once more to check them. With the right offsets, the
center stays where it is during that turn, so the pose should stay at 0 the
whole time, not only at the end, where a full turn hides any error.

```lua
function spin_calibrate(pods)
  pinpoint.init{pods = pods, x_offset = 0, y_offset = 0}
  local x_dir, y_dir = find_directions()
  pinpoint.init{pods = pods, x_offset = 0, y_offset = 0, x_direction = x_dir, y_direction = y_dir}
  local x_offset, y_offset = find_offsets(2)
  time.sleep(0.5)                -- let the robot come to rest
  pinpoint.init{pods = pods, x_offset = x_offset, y_offset = y_offset,
                x_direction = x_dir, y_direction = y_dir}
  print("Checking with one more turn")
  local drift = 0
  for _, p in ipairs(spin(1)) do
    drift = math.max(drift, math.sqrt(p.x * p.x + p.y * p.y))
  end
  print(string.format("Drift at most %.2f in", drift))
  if drift < 1 then
    print(string.format("OK, use pinpoint.init{pods = %q, x_offset = %.2f, "
      .. "y_offset = %.2f, x_direction = %q, y_direction = %q}",
      pods, x_offset, y_offset, x_dir, y_dir))
  else
    print("Too much drift, the robot slipped, so run it again")
  end
end
```

Each [`pinpoint.init`](../robot/pinpoint.md#init) resets the pose to 0 and
calibrates the IMU, which needs the robot to be still. `find_directions` and
[`spin`](#spin-and-record) stop the wheels before they return, and
`find_directions` and the pause give the robot time to come to rest.

`drift` is the farthest the pose got from 0 during the checking turn. One inch
allows for a little wheel slip; tighten it if your robot turns cleanly.
Too much drift means that the robot slid around or did not turn on the spot.

Put the robot on the floor and run it:

```lua
> spin_calibrate("4_bar")
X pod forward and Y pod forward
 -100°  x   5.32  y  10.71
 -180°  x  14.06  y   6.29
 -281°  x   8.72  y  -4.14
 -369°  x  -0.31  y   1.39
 -457°  x   4.90  y  10.60
 -545°  x  14.29  y   5.70
 -633°  x   9.72  y  -3.84
 -721°  x   0.02  y   0.40
   97°  x   7.94  y  -4.27
  185°  x  14.65  y   3.87
  273°  x   6.76  y  10.91
  361°  x  -0.56  y   3.27
  461°  x   8.45  y  -4.19
  549°  x  14.59  y   4.42
  637°  x   6.20  y  10.86
  725°  x  -0.53  y   2.72
x offset -3.01  y offset -7.00
Checking with one more turn
  -97°  x   0.00  y  -0.01
 -185°  x  -0.00  y  -0.01
 -273°  x  -0.01  y  -0.00
 -361°  x   0.00  y  -0.00
Drift at most 0.01 in
OK, use pinpoint.init{pods = "4_bar", x_offset = -3.01, y_offset = -7.00, x_direction = "forward", y_direction = "forward"}
```

During the first four turns the tracked point goes round in a circle, as before.
During the checking turn it stays at 0, so the offsets are right, and the
Pinpoint is now set up with them. From now on, use the
[`pinpoint.init`](../robot/pinpoint.md#init) it printed in your program.

Next, use it to drive relative to the field with a
[field-centric drive](field-centric-drive.md).
