# Telemetry

[Telemetry](https://ftc-docs.firstinspires.org/en/latest/glossary/glossary.html#term-Telemetry)
is the data sent to the Driver Hub, where it appears as lines of text. It is the
primary way to see what a program is doing, which makes it useful for logging
and troubleshooting.

## add_line

`telemetry.add_line(...)` shows a line below Second Moon's own status line.
Like `print`, it takes any number of values, but it joins them with spaces:

```lua
> telemetry.add_line("Hello from the Driver Hub")
> telemetry.add_line("power", 0.54, "heading", 12.3)
```

It returns nothing, so the REPL prints nothing. The Driver Hub shows:

```
Hello from the Driver Hub
power 0.54 heading 12.3
```

Format the values with `string.format`, so a changing number does not make the
line jitter:

```lua
> telemetry.add_line(string.format("heading %.1f", 12.34))
```

This shows `heading 12.3`.

## clear

`telemetry.clear()` removes every line that was added. The first time, it
also removes the Second Moon status line at the top, so your program gets
the whole screen:

```lua
> telemetry.clear()
```
