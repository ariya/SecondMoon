# Tables

A table holds many values under one name. The same kind of table works as a
list of values in order, or as a record of named fields.

## Lists

Write a list in curly brackets. Positions start at 1, and `#` gives the
length:

```lua
> powers = {0.3, 0.5, 0.7}
> powers[1]
0.3
> #powers
3
> powers[4]
nil
```

A position past the end is `nil`, not an error.

## Records

A record names its values. Read a field with `.` and the field name:

```lua
> robot = {name = "Bolt", speed = 0.5}
> robot.name
Bolt
> robot.speed
0.5
> robot.arm
nil
```

`robot["speed"]` is the same as `robot.speed`. The square brackets are for a
key that is in a variable, or is not a plain name:

```lua
> field = "speed"
> robot[field]
0.5
```

Tables can hold tables, which suits a robot configuration:

```lua
> config = {arm = {angle = 30}, wheels = {"front_left", "front_right"}}
> config.arm.angle
30
> config.wheels[2]
front_right
```

## Changing a table

Set a field to add or change it, and set it to `nil` to remove it:

```lua
> robot.arm = 30
> robot
{name = "Bolt", speed = 0.5, arm = 30}
> robot.arm = nil
> robot
{name = "Bolt", speed = 0.5}
```

`table.insert` adds to the end of a list, or at a position, and
`table.remove` takes from the end, or from a position, and gives back what it
removed:

```lua
> parts = {}
> table.insert(parts, "a")
> table.insert(parts, "c")
> table.insert(parts, 2, "b")
> parts
{"a", "b", "c"}
> table.remove(parts)
c
> table.remove(parts, 1)
a
> parts
{"b"}
```

`t[#t + 1] = x` also adds to the end:

```lua
> squares = {}
> for i = 1, 3 do squares[#squares + 1] = i * i end
> squares
{1, 4, 9}
```

## Going through a table

`ipairs` goes through a list from position 1, and `pairs` goes through every
key and value. `pairs` gives the keys in the order they were added:

```lua
> for i, power in ipairs({0.3, 0.5}) do print(i, power) end
1	0.3
2	0.5
> for key, value in pairs(robot) do print(key, value) end
name	Bolt
speed	0.5
```

A table is empty when `next(t)` is `nil`:

```lua
> next({}) == nil
true
```

## Table functions

`table.concat` joins a list of strings or numbers into one string:

```lua
> table.concat({"a", "b", "c"}, ", ")
a, b, c
```

`table.sort` puts a list in order, smallest first. Give it a function that
tells whether `a` comes before `b` to choose another order:

```lua
> nums = {3, -1, 2}
> table.sort(nums)
> nums
{-1, 2, 3}
> table.sort(nums, function(a, b) return a > b end)
> nums
{3, 2, -1}
```

`table.unpack` gives the values of a list as separate values:

```lua
> table.unpack({10, 20, 30})
10	20	30
> x, y = table.unpack({10, 20})
> y
20
```

## Tables are shared

A variable does not hold a copy of a table, but the table itself. Setting
another variable to it, or passing it to a function, shares the same table, so
a change through one name shows through the other:

```lua
> p = {0.5, 1}
> q = p
> q[1] = 9
> p
{9, 1}
```

A function can change the table it is given:

```lua
function scale(list, k)
  for i = 1, #list do
    list[i] = list[i] * k
  end
end
```

```lua
> p = {0.5, 1}
> scale(p, 0.5)
> p
{0.25, 0.5}
```

The same goes for a [task](../robot/task.md): a table it reads from a global is
the very table you change at the REPL, so it sees the change at once.

Because a table is shared, `==` asks whether two names hold the same table,
not whether two tables look alike:

```lua
> {1} == {1}
false
> p == p
true
```

## Printing

A table prints its contents. A list shows its values in order, a record shows
`key = value`, and a string inside a table keeps its quotes:

```lua
> {1, 2, x = 3}
{1, 2, x = 3}
> {name = "Bolt", tags = {"fast", "red"}}
{name = "Bolt", tags = {"fast", "red"}}
```
