# Differences from Lua 5.1

Second Moon is a small part of Lua 5.1, chosen for driving a robot rather than
for general programming. Where being faithful to Lua and staying small
conflict, it stays small. Anything not listed here works as in Lua 5.1.

## Tables and printing

- **`print` and `tostring` show a table's contents,** such as
  `{x = 1, y = 2}`, rather than an address such as `table: 0x55d0`.
- **`pairs` visits keys in the order they were added,** so a loop over a
  table always goes the same way. In Lua the order is not defined.
- **Robot functions copy a table they are given.** A list (keys 1 to `n` and
  nothing else) becomes a list, and any other table a set of keys and values,
  so a change the function makes does not reach your table, and the other way
  round.

```lua
> print({x = 1, y = 2})
{x = 1, y = 2}
> for k, v in pairs({c = 3, a = 1, b = 2}) do print(k, v) end
c	3
a	1
b	2
```

## Strings

- **No string patterns.** `string.find` searches for plain text only, and
  `string.gsub`, `string.match` and `string.gmatch` don't exist. A search for
  text with a pattern character, such as `-` or `.`, needs `true` as the 4th
  argument: `string.find(s, "-", 1, true)`.
- **`string.format` uses Java's formatter** for `%f`, `%e` and `%g`, so `%g`
  keeps its trailing zeros and a half is rounded up:

```lua
> string.format("%g", 0.1)
0.100000
> string.format("%.0f", 2.5)
3
```

- **`#` and `string.len` count characters, not bytes,** so `#"héllo"` is `5`.

## Library

- **Extra functions:** the robot tables (`motor`, `servo`, `task`, `time` and
  the others in [Functions](functions.md)), and helpers in `math`:
  `math.clamp`, `math.deadband`, `math.lerp`, `math.wrap_degrees` and
  `math.wrap_radians`.
- **A few things come from later versions of Lua:** `table.unpack` instead of
  the global `unpack`, `math.atan(y, x)` instead of `math.atan2`,
  `math.log(x, base)` instead of `math.log10`, and a separator as the 3rd
  argument of `string.rep`.
- **An error from a library function gives its full name,** such as
  `bad argument #1 to 'math.floor'` where Lua says `'floor'`.
- **Missing functions:**
  - `select`, `xpcall`, `rawget`, `rawset`, `rawequal`,
    `setmetatable`, `getmetatable`, `getfenv`, `setfenv` and
    `collectgarbage`
  - `string.byte`, `string.char` and `string.dump`
  - `math.cosh`, `math.sinh`, `math.tanh`, `math.frexp`, `math.ldexp` and
    `math.modf`
  - `table.maxn`
  - `require`, `load`, `loadstring` and `dofile`
  - the `io`, `os`, `debug` and `coroutine` libraries

Time comes from [`time.elapsed()` and `time.sleep(s)`](../robot/time.md), both
in seconds, rather than from `os.clock` and `os.time`.

## Left out of the language

- varargs (`...`)
- metatables
- coroutines: use a [task](../robot/task.md) instead

The additions of Lua 5.2 and later, such as `goto`, integers, the `//`
operator and bitwise operators, are not there either.

```lua
> function f(...) return 1 end
stdin:1: varargs (...) are not supported
> setmetatable
nil
```

## Tasks

Lua runs one thing at a time, but a [task](../robot/task.md) runs at the same
time as the REPL and other tasks.

- **Globals are shared** by every connection and every task, so a change at
  the REPL reaches a running task at once.
- **An error in a task is printed at once** as `Task failed: ...` by the
  connection that started it, so a dead control loop does not go unnoticed.
- **`pcall` never catches a stop.** `task.stop()` and STOP on the Driver Hub
  always end the code, even inside a `pcall`.

## The REPL

- **An expression shows its values,** as in the Lua 5.3 REPL, so there is no
  need for `=` in front of it as in Lua 5.1. A statement shows nothing.
