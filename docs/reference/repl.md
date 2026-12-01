# REPL

Most of the time you use the REPL through the [Notebook](../notebook.md).
This page explains what the REPL is, then covers the other ways to connect
when you want something different or something goes wrong.

REPL stands for **read, evaluate, print, loop**, and it is how you work with
Second Moon: you type some Lua, it runs right away, the result is printed,
and then the REPL waits for your next input.

- **Read.** The REPL reads your input until it is complete. `1 + 2` is
  complete at once. A `function` is complete only when its `end` arrives, so
  until then the REPL waits for more lines.
- **Evaluate.** The interpreter on the robot runs it.
- **Print.** If the input is an expression, such as `1 + 2`, its value
  appears below it, in this case `3`. If it is a statement, such as
  `speed = 0.5` or a function definition, nothing is printed.
- **Loop.** You type the next input, and everything you defined is still
  there.

Because each input runs as soon as it is complete, a change takes one line
instead of a build and a deploy. If an input fails, the error is printed where
the value would have been, and the loop continues with the next input.

The pages of this manual write an exchange as a transcript, with each input
after the `> ` prompt and its result on the next lines:

```lua
> 1 + 2
3
> speed = 0.5
> speed
0.5
> function half(x)
  return x / 2
end
> half(speed)
0.25
> half("ten")
stdin:2: attempt to perform arithmetic on a string value (local 'x')
```

An expression with several values prints them all, separated by a tab:

```lua
> x, y = 1, 2
> x, y
1	2
```

## Errors

An error starts with where it happened. `stdin:2:` above means line 2 of the
input that defined the code that failed: the line `return x / 2` in `half`,
which can't divide a string. [Errors](../language/errors.md) explains the
messages and how to handle them.

## Local variables

A `local` variable lasts only until the end of the input it was typed in. On
the next input it is gone:

```lua
> local power = 0.3
> power
nil
```

A global variable, without `local`, stays until the OpMode stops, so use
globals for anything you want to type over several inputs. Inside a function,
`local` works as usual. [Syntax](../language/basics.md) explains this and
everything else you can type.

## Sessions

- The robot accepts connections from INIT until the OpMode stops, so you can
  disconnect and reconnect without losing your definitions.
- Several laptops, and several notebook tabs, can connect at once and share
  the same global variables and functions.
- Pressing STOP on the Driver Hub ends the OpMode, and everything you
  defined is gone on the next INIT. `task.stop()` stops only the
  tasks and keeps your definitions.
- A long loop started from an input keeps that notebook tab busy. To keep it
  free, start loops with `task.start(f)` instead; see
  [Control Loops](../control-loops.md).

## Version

`version()` tells which Second Moon is on the robot, which helps after you
upload a new `SecondMoon.java`:

```lua
> version()
{version = "1.1.30", major = 1, minor = 1, patch = 30, commit = "main"}
```

`commit` is `"main"` for a development build.

## Netcat

The REPL is plain text over TCP on port 9001, so Netcat (`nc`) works as a
client too. It has no line editing or history, but it is available almost
everywhere and puts nothing between you and the robot. This helps when you
want to rule out the browser as the problem.

Connect with the robot's address and port 9001, then type after the prompt:

```console
$ nc 192.168.43.1 9001
Second Moon version 1.1.30
> 1 + 2
3
```

- `nc` sends each line when you press Enter. An input can span several
  lines: while it is not complete, such as a `function` without its `end`,
  no prompt appears. The `> ` prompt comes back once the input has run.
- Output from a [task](../robot/task.md), such as `Task failed:`, appears
  in the connection that started it, even in the middle of your typing.
- Press Ctrl+C to quit. This closes only your connection, and your
  definitions stay on the robot.
- `nc` is built into macOS and most Linux systems. On Windows, install
  [Nmap](https://nmap.org/download.html) and use its `ncat` the same way.
- For line editing and history, run it as `rlwrap nc 192.168.43.1 9001`
  where [rlwrap](https://github.com/hanslub42/rlwrap) is installed.

## Troubleshooting

- Check that INIT has been pressed. The REPL listens from INIT until the
  OpMode stops.
- Use the address that the Driver Hub shows in its Second Moon status line. It is
  the robot's own IP address and depends on your setup. The notebook is
  always on port 9002, and `nc` on port 9001. If the robot has several
  addresses, it shows the Control Hub's WiFi address (`192.168.43.1`) or a
  phone's WiFi Direct address (`192.168.49.1`).
- Make sure the laptop is on the robot's WiFi.
- Type the address with `http://`, by its numbers. The notebook does not
  answer to other names for the robot.
- Try `nc 192.168.43.1 9001`. If it connects, the robot is fine and the
  problem is in the browser.
- If an input is sent but nothing responds, a loop started from an earlier
  input may be keeping that connection busy. Several connections can be open
  at once, so open another browser tab, and start long loops with
  `task.start(f)`; see [Control Loops](../control-loops.md).
- If `nc` shows no prompt after you press Enter, the input is not complete
  yet: a `function`, `if`, `for` or `while` may be missing its `end`, or a
  bracket or string may be open. Type the missing part.
