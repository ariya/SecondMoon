# Functions

`function` names a function. The parameters come in brackets, then the body,
then `end`. `return` gives the result:

```lua
> function double(x) return x * 2 end
> double(3)
6
```

A longer function reads better over several lines. Paste it as one input:

```lua
function greet(name)
  return "Hello, " .. name
end
```

```lua
> greet("Ary")
Hello, Ary
```

A function without `return` gives no value, so the REPL shows nothing after
the call:

```lua
> function drive(left, right) print("left", left, "right", right) end
> drive(0.3, 0.4)
left	0.3	right	0.4
```

## Missing and extra arguments

A missing argument is `nil`, and an extra one is ignored:

```lua
> drive(0.5)
left	0.5	right	nil
> drive(0.1, 0.2, 0.3)
left	0.1	right	0.2
```

So `or` gives a missing argument a default value. Here, one value drives
straight:

```lua
function drive(left, right)
  right = right or left
  print("left", left, "right", right)
end
```

```lua
> drive(0.5)
left	0.5	right	0.5
```

## Named arguments

When a function takes one table, the parentheses can be left out:
`f{...}` is the same as `f({...})`. The table's fields then act as named
arguments, so they can be given in any order and cannot be swapped by
mistake. The robot's setup functions work this way:

```lua
> imu.init{logo = "up", usb = "backward"}
> pinpoint.init{pods = "4_bar", x_offset = -3, y_offset = -7}
ready
```

A function of your own reads the fields from its one argument:

```lua
function drive(args)
  local right = args.right or args.left
  print("left", args.left, "right", right)
end
```

```lua
> drive{left = 0.5}
left	0.5	right	0.5
```

## Several return values

A function can return several values. Set several variables to catch them:

```lua
function min_max(a, b)
  if a < b then
    return a, b
  end
  return b, a
end
```

```lua
> min_max(5, 2)
2	5
> low, high = min_max(5, 2)
> high
5
```

## Local functions

`local function` makes a function that only the code around it can see. Use
it for a small helper inside a bigger function:

```lua
function arm_power(target, angle)
  local function limit(x)
    return math.clamp(x, -0.5, 0.5)
  end
  return limit((target - angle) * 0.02)
end
```

```lua
> arm_power(90, 30)
0.5
> arm_power(90, 80)
0.2
```

At the REPL, a `local function` is gone after the input it was typed in, the
same as a `local` variable (see [Syntax](basics.md#globals-and-locals)).

## Functions are values

A function is a value like a number, so you can put it in a variable, pass it
to another function, or keep it in a [table](tables.md). `function(...) ... end`
without a name makes a function on the spot:

```lua
> half = function(x) return x / 2 end
> half(3)
1.5
```

That is how you pass behaviour to another function. `table.sort` takes one to
choose the order, and [`task.start`](../robot/task.md) takes the function to
run in the background:

```lua
> powers = {0.2, 0.8, 0.5}
> table.sort(powers, function(a, b) return a > b end)
> powers
{0.8, 0.5, 0.2}
```

## Closures

A function made inside another function remembers the local variables around
it, even after the outer function has returned:

```lua
function counter()
  local n = 0
  return function()
    n = n + 1
    return n
  end
end
```

```lua
> count = counter()
> count()
1
> count()
2
```

Each call to `counter` makes a new `n`, so two counters count separately.

## Methods

A function kept in a table is called with a `.`. When it works on that table,
write it with `:` instead. `robot:describe()` is short for
`robot.describe(robot)`, and inside a function defined with `:`, the table is
called `self`:

```lua
robot = {name = "Bolt", speed = 0.5}

function robot:describe()
  return self.name .. " at " .. self.speed
end

function robot:faster(step)
  self.speed = self.speed + step
end
```

```lua
> robot:describe()
Bolt at 0.5
> robot:faster(0.25)
> robot.speed
0.75
```

Strings have methods too, such as `name:upper()`; see
[Strings](strings.md#methods).

## Robot helpers

These helpers come with Second Moon:

```lua
> math.clamp(1.3, -1, 1)
1
> math.deadband(0.02, 0.05)
0
> math.lerp(0, 10, 0.5)
5
> math.wrap_degrees(350)
-10
```

- `math.clamp(x, lo, hi)` keeps `x` between `lo` and `hi`, e.g. a power
  between -1 and 1.
- `math.deadband(x, width)` is `0` when `x` is close to zero, e.g. to ignore
  a joystick that does not quite rest at the center.
- `math.lerp(a, b, t)` is `a` when `t` is 0, `b` when `t` is 1, and in
  between for other values.
- `math.wrap_degrees(deg)` gives the same angle between -180 and 180, e.g. for
  the error between a heading and a target. `math.wrap_radians(rad)` does the
  same between -π and π.

They are written in Lua, as you would write them yourself:

```lua
function math.clamp(x, lo, hi)
  return math.max(lo, math.min(hi, x))
end

function math.deadband(x, width)
  if math.abs(x) < width then return 0 end
  return x
end

function math.lerp(a, b, t)
  return a + t * (b - a)
end

function math.wrap_degrees(deg)
  return (deg + 180) % 360 - 180
end

function math.wrap_radians(rad)
  return (rad + math.pi) % (2 * math.pi) - math.pi
end
```

So you can define one again from the REPL to change how it works.

Together they turn a stick reading into a motor power in one function (see
[Gamepad](../robot/gamepad.md)):

```lua
function stick_power(y)
  y = -y                        -- the stick reads forward as negative
  y = math.deadband(y, 0.05)    -- 0 near the center
  return math.clamp(y * 0.6, -1, 1)  -- slow mode
end
```

```lua
> stick_power(-1)
0.6
> stick_power(0.03)
0
```
