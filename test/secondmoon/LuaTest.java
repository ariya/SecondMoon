package secondmoon;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Feeds lines into a Lua REPL session and checks what it prints. Run: java -cp build/classes secondmoon.LuaTest */
public final class LuaTest {
    private static int failures;
    private static int count;

    private final Map<String, Object> devices = new HashMap<String, Object>();
    private final OpMode opMode = new OpMode() {
    };
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private LuaTest() {
        opMode.hardwareMap = new HardwareMap() {
            @Override
            public <T> T tryGet(Class<? extends T> type, String name) {
                Object device = devices.get(name);
                return type.isInstance(device) ? type.cast(device) : null;
            }
        };
        Language lua = new Lua();
        Env globals = lua.createGlobals();
        MotorModule.install(globals, opMode);
        GamepadModule.install(globals, opMode);
        new PublishModule().install(globals);
        repl = lua.newRepl(globals, new PrintWriter(buffer));
    }

    /** Feeds each line and expects the output of the last one. */
    private void check(String expected, String... lines) {
        for (String line : lines) {
            buffer.getBuffer().setLength(0);
            repl.feed(line);
        }
        verify(expected, buffer.toString().trim(), lines[lines.length - 1]);
    }

    private static void verify(String expected, String actual, String label) {
        count++;
        if (!actual.equals(expected)) {
            failures++;
            System.out.println("FAIL: " + label);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    /** Starts src on its own thread, interrupts it as ReplServer.stop() does, and expects it to end. */
    private static void checkInterrupted(final String src) {
        final LuaTest t = new LuaTest();
        Thread session = new Thread(new Runnable() {
            @Override
            public void run() {
                t.repl.feed(src);
            }
        });
        session.start();
        try {
            Thread.sleep(100);
            session.interrupt();
            session.join(2000);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        verify("false Interrupted", session.isAlive() + " " + t.buffer.toString().trim(), "interrupt: " + src);
    }

    private static void language() {
        LuaTest t = new LuaTest();

        // Numbers print as in Lua 5.1.
        t.check("3", "1 + 2");
        t.check("2.5", "10 / 4");
        t.check("1", "7 % 3");
        t.check("2", "-7 % 3");
        t.check("1024", "2 ^ 10");
        t.check("-4", "-2 ^ 2");
        t.check("0.3", "0.1 + 0.2");
        t.check("0.33333333333333", "1 / 3");
        t.check("inf", "1 / 0");
        t.check("-inf", "-1 / 0");
        t.check("nan", "0 / 0");
        t.check("1e+20", "1e20");
        t.check("1e+14", "1e14");
        t.check("255", "0xff");
        t.check("11", "\"10\" + 1");
        t.check("7", "1 + 2 * 3");
        t.check("9", "(1 + 2) * 3");

        // Strings, booleans and nil
        t.check("hi", "\"hi\"");
        t.check("ab", "'a' .. \"b\"");
        t.check("x=5", "\"x=\" .. 5");
        t.check("5", "#\"hello\"");
        t.check("a\tb", "\"a\\tb\"");
        t.check("nil", "nil");
        t.check("1", "true and 1 or 2");
        t.check("nil", "false or nil");
        t.check("true", "not nil");
        t.check("false", "not 0");
        t.check("true", "1 == 1.0");
        t.check("false", "\"1\" == 1");
        t.check("true", "\"a\" < \"b\"");
        t.check("true", "1 ~= 2");
        t.check("hi\nthere", "[[hi\nthere]]");

        // Errors name the variable, as Lua does.
        t.check("stdin:1: attempt to compare number with string", "1 < \"2\"");
        t.check("stdin:1: attempt to perform arithmetic on a nil value (global 'x')", "x + 1");
        t.check("stdin:1: attempt to call a nil value (global 'foo')", "foo()");
        t.check("stdin:1: attempt to index a nil value (global 'motorz')", "motorz.set_power(1)");
        t.check("stdin:1: attempt to index a nil value (field 'b')", "a = {} return a.b.c");
        t.check("stdin:1: attempt to concatenate a table value", "{} .. \"x\"");
        t.check("stdin:1: attempt to get length of a number value", "#5");
        t.check("stdin:1: attempt to call a nil value (method 'nope')", "a:nope()");
        t.check("stdin:1: table index is nil", "a[nil] = 1");

        // Globals stay; locals end with their input, as in the Lua REPL.
        t.check("", "x = 5");
        t.check("5", "x");
        t.check("", "local y = 1");
        t.check("nil", "y");
        t.check("2", "local y = 1 return y + 1");
        t.check("1\t2", "a, b = 1, 2 return a, b");
        t.check("2\t1", "a, b = b, a return a, b");

        // Functions over several lines
        t.check("", "function square(n)", "  return n * n", "end");
        t.check("49", "square(7)");
        t.check("6765", "function fib(n) if n < 2 then return n end return fib(n - 1) + fib(n - 2) end return fib(20)");
        t.check("0", "local function down(n) if n == 0 then return 0 end return down(n - 1) end return down(50)");
        t.check("nil", "(function(a, b) return b end)(1)");
        t.check("3", "(function(a) return a end)(3, 4)");
        t.check("function: square", "square");
        t.check("function: print", "print");

        // Closures share their variables, and each loop round has its own.
        t.check("", "function counter() local n = 0 return function() n = n + 1 return n end end");
        t.check("", "c = counter()");
        t.check("1", "c()");
        t.check("2", "c()");
        t.check("4", "fs = {} for i = 1, 3 do fs[i] = function() return i end end return fs[1]() + fs[3]()");
        t.check("2", "local x = 1 local function get() return x end x = 2 return get()");

        // Several values
        t.check("", "function two() return 1, 2 end");
        t.check("1\t2", "two()");
        t.check("2", "local a, b = two() return b");
        t.check("{1, 1, 2}", "{two(), two()}");
        t.check("1", "(two())");
        t.check("1\t2\t3", "table.unpack({1, 2, 3})");

        // Tables
        t.check("", "t = {1, 2, 3, x = 4}");
        t.check("3", "#t");
        t.check("{1, 2, 3, x = 4}", "t");
        t.check("4", "t.x");
        t.check("2", "t[2]");
        t.check("nil", "t.y");
        t.check("{1, 2, 3}", "t.x = nil return t");
        t.check("{a = {1, 2}, [\"two words\"] = true}", "{a = {1, 2}, [\"two words\"] = true}");
        t.check("{\"hi\", [10] = 1}", "{\"hi\", [10] = 1}");
        t.check("{{...}}", "loop = {} loop[1] = loop return loop");
        t.check("{}", "{}");

        // Control flow
        t.check("55", "s = 0 for i = 1, 10 do s = s + i end return s");
        t.check("321", "s = '' for i = 3, 1, -1 do s = s .. i end return s");
        t.check("stdin:1: 'for' step is zero", "for i = 1, 2, 0 do end");
        t.check("5", "i = 0 while true do i = i + 1 if i == 5 then break end end return i");
        t.check("4", "i = 0 repeat local j = i i = i + 1 until j >= 3 return i");
        t.check("a1b2", "t = {a = 1, b = 2} s = '' for k, v in pairs(t) do s = s .. k .. v end return s");
        t.check("38", "s = 0 for i, v in ipairs({5, 6, 7}) do s = s + i * v end return s");
        t.check("", "function grade(n) if n > 90 then return 'A' elseif n > 80 then return 'B' else return 'C' end end");
        t.check("A\tB\tC", "grade(95), grade(85), grade(10)");
        t.check("3", "for i = 1, 10 do if i == 3 then return i end end");

        // Methods, and string methods
        t.check("", "obj = {n = 2}", "function obj:double() return self.n * 2 end");
        t.check("4", "obj:double()");
        t.check("HI", "(\"hi\"):upper()");
        t.check("3", "s = \"abc\" return s:len()");

        // Syntax errors, and input that is not finished yet
        t.check("stdin:1: unexpected symbol near '='", "x = = 1");
        t.check("stdin:1: unexpected symbol near '/'", "6 // 1");
        t.check("stdin:1: unexpected symbol near ')'", "1 + )");
        t.check("stdin:1: no loop to break near 'break'", "break");
        t.check("stdin:1: varargs (...) are not supported", "f = function(...) end");
        t.check("stdin:1: unfinished string near '\"abc'", "x = \"abc");
        t.check("stdin:1: 'end' expected near 'x'", "if true then return 1 x = 2 end");
        t.check("", "for i = 1, 2 do");
        t.check("12", "  io = (io or '') .. i", "end return io");
        t.check("", "-- just a comment");
        t.check("3", "--[[ a long", "comment ]] y = 3", "y");
        t.check("6", "math.max(1,", "6)");

        // The library
        t.check("nil\t16\tnil\t255", "tostring(nil), tonumber(\"0x10\"), tonumber(\"abc\"), tonumber(\"ff\", 16)");
        t.check("function\ttable\tnumber\tuserdata", "type(print), type({}), type(1), type(task.start(function() end))");
        t.check("3\t5\t4", "math.floor(3.7), math.max(1, 5, 3), math.sqrt(16)");
        t.check("3.1415926535898", "math.pi");
        t.check("stdin:1: bad argument #1 to 'math.floor' (number expected, got no value)", "math.floor()");
        t.check("1\t0\t-170\t5", "math.clamp(1.3, -1, 1), math.deadband(0.02, 0.05), math.wrap_degrees(190), math.lerp(0, 10, 0.5)");
        t.check("[ 3.14]|42|ok|ff|1.0", "string.format(\"[%5.2f]|%d|%s|%x|%.1f\", 3.14159, 42, \"ok\", 255, 1)");
        t.check("\"a\\\"b\"", "string.format(\"%q\", 'a\"b')");
        t.check("el\tllo\tab,ab,ab", "string.sub(\"hello\", 2, 3), string.sub(\"hello\", -3), string.rep(\"ab\", 3, \",\")");
        t.check("2\t2", "string.find(\"a-b\", \"-\", 1, true)");
        t.check("stdin:1: string.find: patterns are not supported, so pass true as the 4th argument to search for plain text,"
                + " e.g. string.find(s, \"-\", 1, true)", "string.find(\"a-b\", \"-\")");
        t.check("1,2,3", "t = {3, 1, 2} table.sort(t) return table.concat(t, \",\")");
        t.check("3,2,1", "table.sort(t, function(a, b) return a > b end) return table.concat(t, \",\")");
        t.check("{0, 3, 2, 1}", "table.insert(t, 1, 0) return t");
        t.check("1\t{0, 3, 2}", "table.remove(t), t");
        t.check("{0, 3, 2, 9}", "table.insert(t, 9) return t");
        t.check("a\tnil", "next({a = 1}), next({})");
        t.check("a\t1", "next({a = 1})");

        // Errors and pcall
        t.check("stdin:1: boom", "error(\"boom\")");
        t.check("false\tboom", "pcall(error, \"boom\")");
        t.check("true\t1\t2", "pcall(function() return 1, 2 end)");
        t.check("false\t{code = 1}", "pcall(error, {code = 1})");
        t.check("false\tattempt to call a nil value", "pcall(nil)");
        t.check("stdin:1: nope", "assert(false, \"nope\")");
        t.check("true", "assert(1 == 1)");
        t.check("stack overflow", "function deep() return 1 + deep() end return deep()");

        // Errors say where they happened, as in Lua; level 2 blames the caller, level 0 says nothing.
        t.check("", "function check(x)", "  if not x then error(\"need x\", 2) end", "  return 1 + x", "end");
        t.check("stdin:2: need x", "local a = 1\ncheck(nil)");
        t.check("stdin:3: attempt to perform arithmetic on a string value (local 'x')", "check(\"x\")");
        t.check("plain", "error(\"plain\", 0)");
        t.check("false\tstdin:1: boom", "pcall(function() error(\"boom\") end)");

        t.check("1", "version().major");
    }

    private static void tasks() throws Exception {
        LuaTest t = new LuaTest();
        t.check("", "function spin() while true do time.sleep(0.01) end end");
        t.check("false", "task.running()");
        t.check("future: pending", "task.start(spin)");
        t.check("true\ttrue\tfalse", "task.running(spin), task.running(\"spin\"), task.running(\"other\")");
        t.check("true", "task.stop(spin)");
        t.check("false\tfalse", "task.running(), task.stop(spin)");
        t.check("future: pending", "task.start(\"named\", function() while true do time.sleep(0.01) end end)");
        t.check("future: pending", "task.start(spin)");
        t.check("true", "task.stop()");
        t.check("false", "task.running()");
        t.check("stdin:1: bad argument #1 to 'task.start' (function expected, got number)", "task.start(5)");

        // A failing task reports at once: a control loop that died silently is dangerous.
        // The task waits for `jam`, so the REPL prints "pending" before the failure, not after.
        t.check("", "jam = false");
        t.buffer.getBuffer().setLength(0);
        t.repl.feed("task.start(function() while not jam do time.sleep(0.01) end error(\"wheel jammed\") end)");
        t.repl.feed("jam = true");
        for (int i = 0; i < 200 && !t.buffer.toString().contains("Task failed"); i++) {
            Thread.sleep(10);
        }
        verify("future: pending\n\nTask failed: stdin:1: wheel jammed", t.buffer.toString().trim(), "a failed task is reported");

        // A finished task keeps its value.
        t.check("", "f = task.start(\"quick\", function() return 42 end)");
        Thread.sleep(100);
        t.check("future: done\tfalse", "f, task.running(\"quick\")");
        Future.cancelAll();
    }

    /** The mecanum drive example, through the bridge to the motor and gamepad modules. */
    private static void hardware() {
        LuaTest t = new LuaTest();
        MotorTest.FakeMotor lf = new MotorTest.FakeMotor();
        MotorTest.FakeMotor rf = new MotorTest.FakeMotor();
        MotorTest.FakeMotor lb = new MotorTest.FakeMotor();
        MotorTest.FakeMotor rb = new MotorTest.FakeMotor();
        t.devices.put("front_left_drive", lf);
        t.devices.put("front_right_drive", rf);
        t.devices.put("back_left_drive", lb);
        t.devices.put("back_right_drive", rb);
        t.check("",
                "function mecanum_drive(forward, strafe, rotate)",
                "  local d = math.max(math.abs(forward) + math.abs(strafe) + math.abs(rotate), 1)",
                "  local front_left  = (forward + strafe + rotate) / d",
                "  local front_right = (forward - strafe - rotate) / d",
                "  local back_left   = (forward - strafe + rotate) / d",
                "  local back_right  = (forward + strafe - rotate) / d",
                "  motor.set_power(\"front_left_drive\", front_left)",
                "  motor.set_power(\"front_right_drive\", front_right)",
                "  motor.set_power(\"back_left_drive\", back_left)",
                "  motor.set_power(\"back_right_drive\", back_right)",
                "  return {front_left, front_right, back_left, back_right}",
                "end");
        t.check("reverse", "motor.set_direction(\"front_left_drive\", \"reverse\")");
        t.check("reverse", "motor.set_direction(\"back_left_drive\", \"reverse\")");
        t.check("brake", "motor.set_zero_power_behavior(\"front_left_drive\", \"brake\")");
        t.check("reverse\tforward\tbrake", "motor.direction(\"front_left_drive\"), motor.direction(\"front_right_drive\"),"
                + " motor.zero_power_behavior(\"front_left_drive\")");
        verify("REVERSE FORWARD BRAKE", lf.direction + " " + rf.direction + " " + lf.zeroPowerBehavior, "options as strings");
        t.check("{0.3, 0.3, 0.3, 0.3}", "mecanum_drive(0.3, 0, 0)");
        t.check("{0.3, -0.3, -0.3, 0.3}", "mecanum_drive(0, 0.3, 0)");
        verify("0.3 -0.3 -0.3 0.3", lf.power + " " + rf.power + " " + lb.power + " " + rb.power, "strafe right");
        t.check("{1, 0.33333333333333, 1, 0.33333333333333}", "mecanum_drive(0.75, 0, 0.375)");
        t.check("run_using_encoder", "motor.set_run_mode(\"front_left_drive\", \"run_using_encoder\")");
        t.check("run_using_encoder", "motor.run_mode(\"front_left_drive\")");
        verify("RUN_USING_ENCODER", String.valueOf(lf.mode), "run mode as a string");
        t.check("{p = 10, i = 0, d = 0, f = 0}", "motor.set_pidf(\"front_left_drive\", {p = 10, i = 0, d = 0, f = 0})"
                + " return motor.pidf(\"front_left_drive\")");

        Gamepad pad = new Gamepad();
        t.opMode.gamepad1 = pad;
        pad.left_stick_y = -0.5f;
        pad.a = true;
        t.check("-0.5\ttrue\tfalse", "gamepad(1).left_stick_y, gamepad(1).a, gamepad(1).right_bumper");
        t.check("{-0.5, -0.5, -0.5, -0.5}", "local pad = gamepad(1) return mecanum_drive(pad.left_stick_y, pad.left_stick_x, pad.right_stick_x)");

        t.check("function\tfunction", "type(publish.setup), type(publish.start)");
        t.check("stdin:1: publish.setup expects a table of field names to functions, such as {battery = battery.voltage}, got: {}",
                "publish.setup({})");
        t.check("stdin:1: publish.setup expects a function for speed, got: number", "publish.setup({speed = 1})");
    }

    /** The runtime around the language: the clock, stopping every task, and the Driver Hub status line. */
    private static void runtime() {
        LuaTest t = new LuaTest();
        Env globals = new Lua().createGlobals();
        StringWriter out = new StringWriter();
        Repl repl = new Lua().newRepl(globals, new PrintWriter(out));
        repl.feed("time.sleep(0.1)");
        TimeModule.restart(globals);
        out.getBuffer().setLength(0);
        repl.feed("time.elapsed() < 0.05");
        verify("true", out.toString().trim(), "TimeModule.restart (START on the robot) brings time.elapsed back to zero");

        // Stopping the OpMode cancels every running task, even one whose connection is gone.
        t.check("", "bg = task.start(function() while true do time.sleep(0.001) end end)");
        Future.cancelAll();
        t.check("future: cancelled\tfalse", "bg, task.running()");

        String[][] cases = {
            {"Second Moon 1.1.22 at http://192.168.43.1:9002 (0 clients)", ReplServer.status("192.168.43.1", 9002, 0)},
            {"Second Moon 1.1.22 at http://192.168.43.1:9002 (1 client)", ReplServer.status("192.168.43.1", 9002, 1)},
            {"Second Moon 1.1.22 at http://192.168.49.1:9002 (2 clients)", ReplServer.status("192.168.49.1", 9002, 2)},
            {"Second Moon 1.1.22 on port 9002 (0 clients)", ReplServer.status(null, 9002, 0)},
            {"Second Moon 1.1.22", Version.title("main")},
            {"Second Moon 1.1.22 (ab123)", Version.title("ab123")},
            {"192.168.43.1", ReplServer.preferredAddress(java.util.Arrays.asList("10.0.0.5", "192.168.43.1"))},
            {"192.168.49.1", ReplServer.preferredAddress(java.util.Arrays.asList("172.17.0.1", "192.168.49.1"))},
            {"10.0.0.5", ReplServer.preferredAddress(java.util.Arrays.asList("10.0.0.5", "172.17.0.1"))},
            {"null", String.valueOf(ReplServer.preferredAddress(new java.util.ArrayList<String>()))},
            {"Second Moon version 1.1.22", Version.greeting("main")},
            {"Second Moon version 1.1.22 (commit ab123)", Version.greeting("ab123")},
        };
        for (String[] c : cases) {
            verify(c[0], c[1], "status");
        }
    }

    public static void main(String[] args) throws Exception {
        language();
        runtime();
        tasks();
        hardware();
        checkInterrupted("while true do end");
        checkInterrupted("repeat until false");
        checkInterrupted("for i = 1, 1e12 do end");
        checkInterrupted("for k in function() return 1 end do end");
        checkInterrupted("time.sleep(60)");
        checkInterrupted("pcall(function() while true do end end)");
        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
