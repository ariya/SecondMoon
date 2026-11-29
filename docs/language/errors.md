# Errors

An error ends the input that caused it. The message is printed where the value
would have been, and the next input runs as usual:

```lua
> foo()
stdin:1: attempt to call a nil value (global 'foo')
> 1 + 2
3
```

- **The session carries on.** Only the failing input ends; everything you
  defined earlier is kept.
- **What already ran stays done.** If the input set a motor's power before the
  error, the motor keeps that power.
- **`pcall` can catch it.** See [pcall](#pcall) below.
- **A stop is not an error.** `task.stop()` and STOP on the Driver Hub
  can't be caught. See [Stopping is not an error](#stopping-is-not-an-error).

## Reading an error message

A message starts with where the error happened: `stdin` is what you typed,
and the number after it is the line within that input. A function you pasted
as one input counts its lines from the first line of the paste:

```lua
function set_arm(angle)
  if angle > 90 then
    error("arm too far: " .. angle)
  end
  return angle
end
```

```lua
> set_arm(95)
stdin:3: arm too far: 95
```

The rest of the message says what went wrong. These are the ones you will see
most.

**Calling something that is `nil`.** Usually a name with a typo, or a function
that was never defined. The message names the variable or field:

```lua
> foo()
stdin:1: attempt to call a nil value (global 'foo')
> motor.set_powr("flywheel", 0.5)
stdin:1: attempt to call a nil value (field 'set_powr')
```

**Reading a field of something that is `nil`.** The table you expected is not
there:

```lua
> config = {}
> config.arm.angle
stdin:1: attempt to index a nil value (field 'arm')
```

**Arithmetic on `nil`.** A variable was never set:

```lua
> target + 1
stdin:1: attempt to perform arithmetic on a nil value (global 'target')
```

**A bad argument.** A library function got the wrong kind of value:

```lua
> math.floor("x")
stdin:1: bad argument #1 to 'math.floor' (number expected, got string)
```

**A robot function that expects something else.** The message names the
function and says what it expects:

```lua
> motor.set_power("flywheel", 1.5)
stdin:1: motor.set_power expects a power from -1 to 1, got: 1.5
> motor.set_power("flywheel")
stdin:1: motor.set_power expects 2 arguments, got 1
> motor.set_power("arm", 0.5)
stdin:1: No motor named "arm" in the robot configuration
```

**A syntax error.** The input does not make sense as Lua, so none of it runs.
Fix it and send it again:

```lua
> x = = 1
stdin:1: unexpected symbol near '='
```

## error

`error(message)` raises an error of your own. It is the way to refuse a value
that would hurt the robot:

```lua
> error("arm too far")
stdin:1: arm too far
```

The message points at the line with the `error` call. In a helper that checks
its arguments, the mistake is really in the code that called it. Add `2` to
point at the caller's line instead:

```lua
function set_arm(angle)
  if angle > 90 then
    error("arm too far: " .. angle, 2)
  end
  return angle
end

function auto()
  set_arm(30)
  set_arm(120)
end
```

```lua
> auto()
stdin:3: arm too far: 120
```

Line 3 of `auto` is the `set_arm(120)` that went wrong.

## assert

`assert(test, message)` raises an error with the message when the test is
false or `nil`, and gives back its values otherwise:

```lua
> assert(1 + 1 == 2)
true
> assert(nil, "no reading")
stdin:1: no reading
> assert(false)
stdin:1: assertion failed!
```

## pcall

`pcall(f, args...)` calls `f` with the arguments and catches any error. It
gives back `true` and `f`'s values when `f` worked, or `false` and the error
message when it failed:

```lua
> pcall(set_arm, 45)
true	45
> pcall(set_arm, 95)
false	arm too far: 95
> ok, err = pcall(set_arm, 95)
> err
arm too far: 95
```

Here the message has no `stdin:` line, because `set_arm` raises its error at
the level of its caller, and its caller is `pcall` itself, not a line you
wrote.

Wrap a function around code to try it with `pcall`:

```lua
> ok = pcall(function() motor.set_power("flywheel", 2) end)
> ok
false
```

## Stopping is not an error

`task.stop()` and STOP on the Driver Hub end a loop wherever it is, even
inside a `pcall`, which does not catch a stop. So a task always ends when you
stop it:

```lua
function careful()
  while true do
    pcall(time.sleep, 10)
  end
end
```

```lua
> task.start(careful)
future: pending
> task.stop(careful)
true
> task.running(careful)
false
```

## Task failed

A [task](../robot/task.md) runs in the background, so its error doesn't belong
to anything you typed. Instead, the notebook tab that started it prints
`Task failed:` and the error as soon as the task ends, so a
[control loop](../control-loops.md) that died does not go unnoticed:

```lua
function broken()
  time.sleep(0.1)
  local power = nil
  motor.set_power("flywheel", power * 2)
end
```

```lua
> task.start(broken)
future: pending
```

A moment later, the same tab prints:

```
Task failed: stdin:4: attempt to perform arithmetic on a nil value (local 'power')
```

The line can arrive between other output. A task you stop with `task.stop()`
prints no such line, because it was stopped, not broken.
