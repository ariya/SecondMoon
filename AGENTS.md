# AGENTS.md

Guidance for coding agents (Claude Code and others) working on Second Moon.

## What this project is

Second Moon is a REPL that runs on an FTC robot. The deliverable is **one
file**, `SecondMoon.java`, which a team uploads through OnBot Java. When the
OpMode runs, it listens on port 9001, and `nc <robot-ip> 9001` from a laptop
gives a REPL for driving and tuning the robot live. The notebook on port 9002
does the same in a web browser.

The language is a small subset of Lua 5.1 aimed at robot programming. When
choosing between being faithful to Lua and staying small, stay small. If you
do differ from Lua, list it under "Differences" in
`docs/reference/differences.md`.

## Layout

| Path | Contents |
| --- | --- |
| `src/secondmoon/` | The runtime: `Interp`, `Repl`, `Language`, `Env`, `Builtin`, `Builtins`, `Printer`, `Future`, the REPL and notebook servers, `PublishModule`, `TimeModule` and `Version`. Plain Java, **no FTC dependency**, and no dependency on `src/lua/`. |
| `src/lua/` | The Lua language: `LuaLexer`, `LuaParser`, `LuaNodes` (the syntax tree, which evaluates itself), `LuaInterp`, `LuaTable`, `LuaFunction`, `LuaBuiltin`, `LuaLibrary`, `LuaTasks`, `LuaPrelude`, `LuaRepl` and `Lua`. |
| `src/ftc/` | Modules that use the FTC SDK (`GamepadModule`, `MotorModule`, `ServoModule`, `BatteryModule`, `ImuModule`, `PinpointModule`, `TelemetryModule`). |
| `src/SecondMoon.java` | The OpMode template. The sources are inserted at `// @@SECONDMOON_SOURCES@@`. |
| `src/notebook.html` | The notebook page, served on port 9002. It becomes the string `NotebookPage.HTML`. |
| `tools/amalgamate.py` | Merges everything into `build/SecondMoon.java`. |
| `test/secondmoon/` | `LuaTest`, `GamepadTest`, `MotorTest`, `ServoTest`, `BatteryTest`, `ImuTest`, `PinpointTest`, `TelemetryTest`, `PublishTest`, `NotebookTest`, the `Sim*Test` classes, and `RobotSimulator`, a robot simulator for trying things by hand, with its web page `robot-simulator.html`. |
| `test/ftc-stubs/` | Stand-ins for the FTC SDK classes, so `src/ftc` can be tested off the robot. |
| `docs/` | The user manual, published as a static site with Zensical. |
| `zensical.toml` | Site settings: navigation, theme and Markdown extensions. |
| `overrides/` | Theme templates that put the Guides, Examples and Reference tabs in the header. |
| `pyproject.toml` | The one Python dependency (Zensical), used with `uv`. |
| `build.sh` | Amalgamates, compiles, checks that the runtime compiles without `src/lua/`, runs every test, then compile-checks the single file. CI runs it too. |

## Build and test

```sh
./build.sh
```

Run this after every change and make sure it passes before you report a task as
done. If there's no `javac` binary, the script uses
`java -m jdk.compiler/com.sun.tools.javac.Main` instead.

If you change the documentation, build it too (it needs `uv`):

```sh
uv run zensical build --clean
```

To preview it, run `uv run zensical serve` and open <http://127.0.0.1:8000>.

To try the REPL by hand without a robot:

```sh
java -cp build/classes secondmoon.RobotSimulator --stdin  # read from the terminal
java -cp build/classes secondmoon.RobotSimulator          # serve on port 9001, then: nc localhost 9001
```

## Hard constraints

- **Java 8 only.** The Control Hub runs Android 7.1. That rules out lambdas,
  method references, streams, `java.util.function`, `String.join`, `var`, and
  `List.of`/`Map.of`. Write anonymous inner classes and plain loops. `build.sh`
  compiles with `-source 8 -target 8`, but it doesn't catch every missing API,
  so check yourself.
- **Only the FTC SDK and the standard library.** No third-party dependencies.
- **The amalgamation has to keep working:**
  - Each file in `src/secondmoon/`, `src/lua/` and `src/ftc/` holds top-level
    types that become static nested classes of `SecondMoon`.
  - Don't use static imports, and don't use wildcard imports of `secondmoon.*`.
  - Avoid two classes with the same simple name.
  - If you add an FTC class to `src/ftc/`, add a matching stand-in under
    `test/ftc-stubs/` that has only the members you use.
- **Never edit `build/SecondMoon.java`.** It's generated (and git-ignored).
- **Safety first.** This code moves a real robot:
  - Stopping must be prompt. Every loop in `LuaNodes` calls
    `Interp.checkStop()`, and so does any loop in Java.
  - `pcall` never catches `Interrupted`, and neither does any Java `catch`.
  - `Future.cancel()` waits for the thread to end, so a cancelled task can't
    take one more step.
  - Don't weaken any of these guarantees. A failure in a background task has
    to be reported ("Task failed: ..."), not dropped silently.
- **Thread safety.** The REPL sessions, tasks and the OpMode thread all run at
  the same time. Globals (`Env`) and tables (`LuaTable`) lock, so a task sees a
  change from the REPL at once. FTC objects such as `Telemetry` aren't
  thread-safe, so let the OpMode thread call them (see how
  `TelemetryModule.render` works).

## Language design rules

- **All numbers are doubles.** They print as Lua 5.1 prints them (`%.14g`):
  `6`, `0.3`, `1e+20`, `inf`, `nan`.
- **Tables change in place,** as in Lua, and keep insertion order, so `pairs`
  visits keys in the order they were added. Don't optimize: lightweight beats
  fast here.
- **Printing:** the REPL shows the values of an expression, as the Lua 5.3 REPL
  does, and nothing for a statement. A string shows without quotes on its own
  and with quotes inside a table. Unlike Lua, `print` and `tostring` show a
  table's contents, such as `{x = 1, y = 2}`, not its address.
- **Errors follow Lua:** each one starts with where it happened, such as
  `stdin:1: attempt to call a nil value (global 'foo')`. A function written in
  Java names itself the Lua way: `motor.set_power expects a number, got: nil`.
  A helper in the prelude raises with `error(message, 2)`, so the error points
  at the caller's line, not the prelude.
- **Naming:**
  - Hardware and helper functions live in tables such as `motor`,
    `telemetry` and `task`, with snake_case names: `motor.set_power`,
    `telemetry.add_line`, `task.start`. `gamepad` and `version` are plain
    functions.
  - Options are strings with underscores, such as `"reverse"` and
    `"run_to_position"`; `Builtins.option` also accepts `-` for `_`.
  - A setup function whose arguments could be swapped without an error
    takes one table of named arguments, such as
    `imu.init{logo = "up", usb = "backward"}`; see `Builtins.namedArgs`.
  - A function that answers yes or no is named plainly, such as
    `task.running`, not with an `is_` or `?`.
- **Where new code goes:**
  - A hardware or runtime function written in Java goes in its module and
    uses `Builtins.define` with its Lua name, such as `"motor.set_power"`.
    `LuaLibrary.expose` puts it into the `motor` table.
  - A Lua library function written in Java, one that takes or gives tables or
    several values, is a `LuaBuiltin` in `LuaLibrary`.
  - A helper that can be written in Lua itself goes in `LuaPrelude`.
  - New syntax needs `LuaLexer`, `LuaParser` and a node in `LuaNodes`.
- **The runtime doesn't know Lua.** It sees `null`, `Boolean`, `Double`,
  `String`, `List`, `Map` (with string keys), `Fn` and `Future`.
  `LuaInterp.toLua` and `toRuntime` convert at the boundary. `build.sh`
  enforces this by compiling the runtime and modules without `src/lua/`.
- **Deliberately left out:** varargs (`...`), metatables, coroutines, `goto`,
  string patterns (`string.find` searches plain text only), integers, and the
  `io` and `os` libraries. Don't add them unless asked.
- **Keep it lightweight.** Before adding a feature, ask whether a robot
  programmer working at the REPL actually needs it.

## Tests

- **Every new feature or fix gets checks.** In `LuaTest`, a check pairs REPL
  input with its expected printed output, for example `t.check("3", "1 + 2")`,
  and error output is compared the same way:
  `t.check("stdin:1: attempt to call a nil value (global 'foo')", "foo()")`.
  FTC modules have their own test classes, which use the stand-ins.
- **Code examples in `docs/` and `README.md` must actually work.** If you change
  one, run it through `RobotSimulator` and paste the real output. For example, the
  REPL prints `20`, not `20.0`.

## Code style

- **Match the surrounding code:** small, `final` classes, and a short Javadoc
  that explains *why*.
- **Write comments sparingly**, in plain English. Explain behaviour that
  differs from Lua on purpose, for example how `tostring` shows a table.
- **Keep comments, commit messages and notes brief.** Explain _why_ the code is
  needed, not _what_ it does. Use clear, simple and natural English that is
  easy for non-native speakers to understand.
- **Keep the documentation in step with the language.** `docs/` is the user
  manual; `README.md` is a short landing page that links to it. Update the
  function tables and the page for a feature whenever you add or change a
  function, and keep `nav` in `zensical.toml` pointing at a real file.

## Git workflow

- Work directly on `main`. Don't create branches.
- **Commit or push only when the user asks.** They usually say "commit and git
  push" explicitly.
- **Keep commits small and focused,** each with a short imperative subject such
  as "Add task.running" or "Let telemetry.add_line take several values, like
  print". If the user asks for separate commits (for example code, then the
  README), make them separate.
