# Branching

Branching runs some code only when a test is true. [Loops](loops.md) covers
running code again and again.

## if

`if` runs its body when the test is true. `else` runs when it is not:

```lua
> if 3 > 4 then print("big") else print("small") end
small
```

Remember that only `nil` and `false` count as false; `0` is true (see
[Syntax](basics.md#true-and-false)).

## elseif

`elseif` adds more tests. They are checked from the top, and the first true
one wins:

```lua
function power_band(power)
  if power > 0.8 then
    return "fast"
  elseif power > 0.2 then
    return "cruising"
  else
    return "slow"
  end
end
```

```lua
> power_band(0.9)
fast
> power_band(0.5)
cruising
> power_band(0.1)
slow
```

Without a final `else`, nothing runs when no test is true.

## Choosing by name

There is no `switch`. A chain of `elseif` that compares one value with
several strings does the same job, which suits a state machine:

```lua
function describe(state)
  if state == "intake" then
    return "running the intake"
  elseif state == "score" or state == "dump" then
    return "scoring"
  else
    return "idle"
  end
end
```

```lua
> describe("intake")
running the intake
> describe("dump")
scoring
> describe("teleop")
idle
```

## Tests

A test can compare with `== ~= < > <= >=`, and combine with `and`, `or` and
`not`:

```lua
> speed = 0.5
> speed > 0 and speed <= 1
true
> not (speed > 0)
false
```

`==` compares values of the same type. A number is never equal to a string,
and comparing them with `<` is an error:

```lua
> 5 == "5"
false
> 5 < "5"
stdin:1: attempt to compare number with string
```

## and and or as values

`and` and `or` stop as soon as they know the answer, and give back the value
they stopped at:

- `a and b` gives `a` if `a` is false or `nil`, otherwise `b`.
- `a or b` gives `a` if `a` is true, otherwise `b`.

```lua
> nil or 7
7
> 1 and nil
nil
> false and (1 / nil)
false
```

In the last one, `1 / nil` would be an error, but it never runs.

`or` gives a default for a value that may be `nil`, and `test and a or b`
chooses between two values in one expression:

```lua
> slow = true
> slow and 0.3 or 1
0.3
```

`test and a or b` only works when `a` is neither `nil` nor `false`. Otherwise
it gives `b`, so use a full `if` for that case:

```lua
> true and false or "oops"
oops
```
