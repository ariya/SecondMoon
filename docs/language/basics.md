# Syntax

Second Moon speaks [Lua](https://www.lua.org/), a small language that is easy
to learn and made to run inside other programs. Second Moon is a small part of
Lua 5.1, chosen for programming a robot.

This page covers what you can type and how it runs; [Functions](functions.md),
[Branching](branching.md), [Loops](loops.md), [Tables](tables.md) and
[Strings](strings.md) build on it.

The simplest thing to type is a number:

```lua
> 42
42
```

Arithmetic looks like it does in math class:

```lua
> 1 + 2
3
> 1 + 2 * 3
7
> (1 + 2) * 3
9
```

## Values

| Type | Examples | Notes |
| --- | --- | --- |
| nil | `nil` | No value. A name that was never set is `nil`. |
| boolean | `true`, `false` | |
| number | `42`, `-1.5`, `0.02`, `1e3` | Always a double, so `7 / 2` is `3.5`. |
| string | `"Bolt"`, `'Bolt'` | `\"`, `\\`, `\n` and `\t` escapes. |
| table | `{1, 2, 3}`, `{x = 1, y = 2}` | Lists and records; see [Tables](tables.md). |
| function | `function(x) return x * 2 end` | See [Functions](functions.md). |

`type` tells you which one a value is:

```lua
> type(0.5)
number
> type("Bolt")
string
> type(nil)
nil
> type({})
table
```

## Comments

`--` starts a comment that runs to the end of the line. `--[[` starts one that
runs until `]]`, over several lines:

```lua
-- Full power is 1.
power = 1

--[[
  This comment
  takes several lines.
]]
```

## Operators

| Operators | Meaning |
| --- | --- |
| `+ - * /` | Add, subtract, multiply, divide |
| `%` | Remainder, e.g. `7 % 3` is `1` |
| `^` | Power, e.g. `2 ^ 10` is `1024` |
| `..` | Join two strings |
| `== ~=` | Equal, not equal |
| `< > <= >=` | Compare two numbers, or two strings |
| `and or not` | Logic |

```lua
> 7 / 2
3.5
> 7 % 3
1
> 2 ^ 10
1024
> "power " .. 0.5
power 0.5
> 1 ~= 2
true
```

Not equal is `~=`, not `!=`. Numbers are doubles, so a result can show a tiny
rounding error, and `1 / 0` is `inf` (infinity), not an error:

```lua
> 0.1 + 0.2
0.3
> 1 / 3
0.33333333333333
> 1 / 0
inf
```

## True and false

Only `nil` and `false` count as false. Everything else is true, even `0` and
the empty string `""`:

```lua
> 0 and "zero is true"
zero is true
> not nil
true
```

`and` and `or` stop as soon as they know the answer, and give back one of their
values, not just `true` or `false`. So `or` is a short way to give a default:

```lua
> nil or "default"
default
> 0.3 or "default"
0.3
```

See [Branching](branching.md#and-and-or-as-values) for more.

## Printing

At the REPL, an expression shows its value. A string shows without quotes. A
statement, such as setting a variable, shows nothing:

```lua
> "Bolt"
Bolt
> speed = 0.5
> speed
0.5
```

`print` shows several values separated by a tab, and a table shows its
contents:

```lua
> print("speed", speed, nil)
speed	0.5	nil
> print({x = 1, y = 2})
{x = 1, y = 2}
```

An expression with several values shows them all, also separated by a tab:

```lua
> 1, 2, "three"
1	2	three
```

## Variables

`name = value` sets a variable. A name that was never set is `nil`, not an
error:

```lua
> speed = 0.5
> speed * 2
1
> turbo
nil
```

Several variables can be set at once:

```lua
> a, b = 1, 2
> a, b = b, a
> a
2
```

### Globals and locals

A variable you set without `local` is a **global**. Every notebook tab, every
`nc` connection and every [task](../robot/task.md) sees the same globals. That
is what makes live tuning work: a task reads `speed` each time round its loop,
so when you type `speed = 0.6` at the REPL, the task uses the new value at
once:

```lua
speed = 0.3

function spin()
  while true do
    motor.set_power("flywheel", speed)
    time.sleep(0.05)
  end
end
```

```lua
> task.start(spin)
future: pending
> motor.power("flywheel")
0.3
> speed = 0.6
> motor.power("flywheel")
0.6
> task.stop()
true
```

After `task.stop()` the motor keeps its last power, so stop it with
`motor.set_power("flywheel", 0)`. See [Task](../robot/task.md).

A **local** variable only exists in its block: the function, loop or `if` it
is in. Use `local` inside functions, so that their working values don't clash
with each other:

```lua
function average(a, b)
  local sum = a + b
  return sum / 2
end
```

```lua
> average(0.2, 0.4)
0.3
> sum
nil
```

At the REPL, each input is its own block, so a `local` typed there is gone
when the next input runs. Use globals for values you want to keep between
inputs:

```lua
> local x = 3
> x
nil
```

### Keeping a value

When you change your code and paste it again, `speed = 0.5` would put a value
you tuned back to where it started. Write `speed = speed or 0.5` instead: it
sets `speed` only when it is still `nil`:

```lua
> kp = kp or 0.02
> kp = 0.03
> kp = kp or 0.02
> kp
0.03
```

So the values you tuned keep their values, while the functions you pasted
again are replaced by the new code. Use plain `kp = 0.02` when you want pasting
the code again to reset the value.
