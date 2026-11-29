# Loops

A loop runs its body again and again. `for` counts or goes through a
[table](tables.md), `while` and `repeat` run until a test changes, and `break`
leaves any loop early. [Branching](branching.md) covers the tests a loop uses.

## for with a counter

`for i = first, last do ... end` runs the body once for each number from
`first` to `last`:

```lua
> for i = 1, 3 do print("tick", i) end
tick	1
tick	2
tick	3
```

A third number is the step. It can be negative, or a fraction:

```lua
> for i = 10, 0, -5 do print(i) end
10
5
0
> for i = 0, 1, 0.25 do print(i) end
0
0.25
0.5
0.75
1
```

`i` is a local variable of the loop, so it is gone after the loop ends.

## for with a table

`ipairs` goes through a list in order, giving the position and the value
each time:

```lua
> for i, name in ipairs({"intake", "arm", "claw"}) do print(i, name) end
1	intake
2	arm
3	claw
```

`pairs` goes through every key and value of a table. Keys come in the order
they were added:

```lua
> for key, value in pairs({speed = 0.5, name = "Bolt"}) do print(key, value) end
speed	0.5
name	Bolt
```

Use `_` as the name of a value you don't need, as in
`for _, name in ipairs(names) do`. See [Tables](tables.md#going-through-a-table).

## while

`while` checks its test before each round, and stops when it is false. It
checks again every round, so a sensor reading is fresh:

```lua
function spin_up(target)
  motor.set_power("flywheel", 1)
  while motor.velocity("flywheel") < target do
    time.sleep(0.02)
  end
  motor.set_power("flywheel", 0.7)
end
```

```lua
> spin_up(1800)
> motor.velocity("flywheel")
1851
```

`while true do ... end` runs until it is stopped. That is the usual shape of a
control loop, which you start in the background with
[`task.start`](../robot/task.md):

```lua
function hold_speed()
  while true do
    motor.set_power("flywheel", speed)
    time.sleep(0.05)
  end
end
```

## repeat

`repeat ... until test` checks its test after each round, so the body runs at
least once:

```lua
> n = 0
> repeat n = n + 1 until n >= 3
> n
3
```

## break

`break` leaves the loop at once:

```lua
> for i = 1, 10 do if i > 3 then break end print(i) end
1
2
3
```

## Stopping a loop

Every loop stops at once when you press STOP on the Driver Hub, and a loop in
a [task](../robot/task.md) stops when you call `task.stop()`. You never need to
add a test for that yourself.

When a loop is stopped, motors keep the last power it gave them. STOP on the
Driver Hub stops them too, but after `task.stop()` set them to zero yourself:

```lua
> motor.set_power("flywheel", 0)
0
```
