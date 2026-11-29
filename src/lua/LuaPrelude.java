package secondmoon;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Helpers written in Lua itself, run into the globals at startup. Anything
 * defined here can be redefined from the REPL.
 */
final class LuaPrelude {
    static final String SOURCE = ""
            + "-- Limits x to the range lo..hi, e.g. math.clamp(power, -1, 1).\n"
            + "function math.clamp(x, lo, hi)\n"
            + "  return math.max(lo, math.min(hi, x))\n"
            + "end\n"
            + "\n"
            + "-- 0 when x is within width of zero, e.g. to ignore joystick drift.\n"
            + "function math.deadband(x, width)\n"
            + "  if math.abs(x) < width then return 0 end\n"
            + "  return x\n"
            + "end\n"
            + "\n"
            + "-- a when t is 0, b when t is 1, and in between for 0 < t < 1.\n"
            + "function math.lerp(a, b, t)\n"
            + "  return a + t * (b - a)\n"
            + "end\n"
            + "\n"
            + "-- The same angle within -180..180 (exclusive of 180), e.g. for heading error.\n"
            + "function math.wrap_degrees(deg)\n"
            + "  return (deg + 180) % 360 - 180\n"
            + "end\n"
            + "\n"
            + "-- The same angle within -pi..pi (exclusive of pi).\n"
            + "function math.wrap_radians(rad)\n"
            + "  return (rad + math.pi) % (2 * math.pi) - math.pi\n"
            + "end\n"
            + "\n"
            + "publish = publish or {}\n"
            + "\n"
            + "-- Publishes values to subscribers on port 5599, e.g.\n"
            + "-- publish.setup({battery = battery.voltage}), or on another port, e.g.\n"
            + "-- publish.setup(6789, {battery = battery.voltage}). Each value is a function\n"
            + "-- of no arguments. Each subscriber gets its own loop in the background,\n"
            + "-- reading them at the rate it asked for, until the next publish.setup.\n"
            + "function publish.setup(port, fields)\n"
            + "  local function show(x)\n"
            + "    if type(x) == \"string\" then return string.format(\"%q\", x) end\n"
            + "    return tostring(x)\n"
            + "  end\n"
            + "  if fields == nil then\n"
            + "    port, fields = nil, port\n"
            + "  end\n"
            + "  if port ~= nil and (type(port) ~= \"number\" or port ~= math.floor(port) or port < 1 or port > 65535) then\n"
            + "    error(\"publish.setup expects a port from 1 to 65535, got: \" .. show(port), 2)\n"
            + "  end\n"
            + "  if type(fields) ~= \"table\" or next(fields) == nil then\n"
            + "    error(\"publish.setup expects a table of field names to functions,\"\n"
            + "      .. \" such as {battery = battery.voltage}, got: \" .. show(fields), 2)\n"
            + "  end\n"
            + "  local names = {}\n"
            + "  for name, f in pairs(fields) do\n"
            + "    if type(name) ~= \"string\" then\n"
            + "      error(\"publish.setup expects string field names, got: \" .. show(name), 2)\n"
            + "    end\n"
            + "    -- The protocol separates fields with \",\" and \";\", and commands with spaces.\n"
            + "    if name == \"\" or string.find(name, \",\", 1, true) or string.find(name, \";\", 1, true)\n"
            + "        or string.find(name, \"=\", 1, true) or string.find(name, \" \", 1, true) then\n"
            + "      error(\"publish.setup cannot use the field name: \" .. show(name), 2)\n"
            + "    end\n"
            + "    if type(f) ~= \"function\" then\n"
            + "      error(\"publish.setup expects a function for \" .. name .. \", got: \" .. type(f), 2)\n"
            + "    end\n"
            + "    names[#names + 1] = name\n"
            + "  end\n"
            + "  -- Sorted, so SUB ALL gives the same columns whatever order the table has.\n"
            + "  table.sort(names)\n"
            + "  return publish.start(port, names, function()\n"
            + "    local values = {}\n"
            + "    for _, name in ipairs(names) do\n"
            + "      values[name] = fields[name]()\n"
            + "    end\n"
            + "    return values\n"
            + "  end)\n"
            + "end\n";

    private LuaPrelude() {
    }

    static void load(Env globals) {
        new LuaInterp(globals, new PrintWriter(new StringWriter())).run(SOURCE, "prelude");
    }
}
