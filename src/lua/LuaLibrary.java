package secondmoon;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The Lua standard library, cut down to what a robot program needs: the
 * base functions, math, string (without patterns) and table.
 */
final class LuaLibrary {
    private static final Random RANDOM = new Random();

    private LuaLibrary() {
    }

    static void install(Env globals) {
        installBase(globals);
        globals.define("math", math());
        globals.define("string", string());
        globals.define("table", table());
        LuaTable task = new LuaTable();
        new LuaTasks().install(task);
        globals.define("task", task);
    }

    /**
     * Puts each module function, defined as a global such as
     * "motor.set_power", into its table, so motor.set_power finds it. Runs
     * again for every session, since the OpMode installs the hardware
     * modules after the globals are made. It never replaces a function that
     * is already there.
     */
    static void expose(Env globals) {
        synchronized (globals) {
            for (String name : globals.names()) {
                int dot = name.indexOf('.');
                if (dot <= 0 || dot == name.length() - 1) {
                    continue;
                }
                String module = name.substring(0, dot);
                Object table = globals.get(module);
                if (table == null) {
                    table = new LuaTable();
                    globals.define(module, table);
                }
                if (table instanceof LuaTable) {
                    String key = name.substring(dot + 1);
                    if (((LuaTable) table).get(key) == null) {
                        ((LuaTable) table).put(key, globals.get(name));
                    }
                }
            }
        }
    }

    private static void define(Env globals, LuaBuiltin fn) {
        globals.define(fn.name(), fn);
    }

    /** Puts fn into t under the last part of its name, such as floor for math.floor. */
    private static void put(LuaTable t, LuaBuiltin fn) {
        t.put(fn.name().substring(fn.name().indexOf('.') + 1), fn);
    }

    private static void installBase(Env globals) {
        define(globals, new LuaBuiltin("print") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < args.length; i++) {
                    if (i > 0) {
                        sb.append('\t');
                    }
                    sb.append(LuaInterp.tostring(args[i]));
                }
                in.out.println(sb);
                in.out.flush();
                return LuaInterp.NONE;
            }
        });
        define(globals, new LuaBuiltin("tostring") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(LuaInterp.tostring(arg(args, 0)));
            }
        });
        define(globals, new LuaBuiltin("tonumber") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (arg(args, 1) == null) {
                    return one(LuaInterp.toNumber(arg(args, 0)));
                }
                int base = (int) number(args, 1);
                try {
                    return one((double) Long.parseLong(string(args, 0).trim(), base));
                } catch (NumberFormatException e) {
                    return one(null);
                }
            }
        });
        define(globals, new LuaBuiltin("type") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (args.length == 0) {
                    throw badArgument(args, 0, "value");
                }
                return one(LuaInterp.type(args[0]));
            }
        });
        final LuaBuiltin ipairsStep = new LuaBuiltin("ipairs") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                double i = number(args, 1) + 1;
                Object v = table(args, 0).get(i);
                return v == null ? one(null) : new Object[] {i, v};
            }
        };
        define(globals, new LuaBuiltin("ipairs") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return new Object[] {ipairsStep, table(args, 0), 0.0};
            }
        });
        define(globals, new LuaBuiltin("pairs") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                // Over a copy, so a change to the table during the loop cannot break it.
                final List<Map.Entry<Object, Object>> entries = table(args, 0).entries();
                LuaBuiltin step = new LuaBuiltin("pairs") {
                    private int next;

                    @Override
                    Object[] call(LuaInterp in, Object[] args) {
                        if (next >= entries.size()) {
                            return one(null);
                        }
                        Map.Entry<Object, Object> e = entries.get(next++);
                        return new Object[] {e.getKey(), e.getValue()};
                    }
                };
                return new Object[] {step, args[0], null};
            }
        });
        define(globals, new LuaBuiltin("next") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                List<Map.Entry<Object, Object>> entries = table(args, 0).entries();
                Object key = arg(args, 1);
                int i = 0;
                if (key != null) {
                    while (i < entries.size() && !LuaInterp.rawEquals(entries.get(i).getKey(), key)) {
                        i++;
                    }
                    if (i == entries.size()) {
                        throw new ScriptError("invalid key to 'next'");
                    }
                    i++;
                }
                if (i >= entries.size()) {
                    return one(null);
                }
                return new Object[] {entries.get(i).getKey(), entries.get(i).getValue()};
            }
        });
        define(globals, new LuaBuiltin("error") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                throw LuaError.withLevel(arg(args, 0), (int) number(args, 1, 1));
            }
        });
        define(globals, new LuaBuiltin("assert") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (!Interp.isTruthy(arg(args, 0))) {
                    throw new LuaError(args.length > 1 ? args[1] : "assertion failed!");
                }
                return args;
            }
        });
        define(globals, new LuaBuiltin("pcall") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (args.length == 0) {
                    throw badArgument(args, 0, "value");
                }
                Object[] rest = Arrays.copyOfRange(args, 1, args.length);
                Object failure;
                try {
                    Object[] values = in.call(args[0], rest, null);
                    Object[] result = new Object[values.length + 1];
                    result[0] = Boolean.TRUE;
                    System.arraycopy(values, 0, result, 1, values.length);
                    return result;
                } catch (Interrupted e) {
                    throw e; // a stopped task must stop, even inside pcall
                } catch (LuaError e) {
                    failure = e.value;
                } catch (RuntimeException e) {
                    failure = in.describe(e);
                } catch (StackOverflowError e) {
                    failure = "stack overflow";
                }
                return new Object[] {Boolean.FALSE, failure};
            }
        });
    }

    private static LuaTable math() {
        LuaTable t = new LuaTable();
        t.put("pi", Math.PI);
        t.put("huge", Double.POSITIVE_INFINITY);
        put(t, new LuaBuiltin("math.abs") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.abs(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.floor") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.floor(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.ceil") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.ceil(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.sqrt") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.sqrt(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.sin") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.sin(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.cos") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.cos(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.tan") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.tan(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.asin") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.asin(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.acos") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.acos(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.atan") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.atan2(number(args, 0), number(args, 1, 1)));
            }
        });
        put(t, new LuaBuiltin("math.exp") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.exp(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.log") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                double x = Math.log(number(args, 0));
                return one(arg(args, 1) == null ? x : x / Math.log(number(args, 1)));
            }
        });
        put(t, new LuaBuiltin("math.pow") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.pow(number(args, 0), number(args, 1)));
            }
        });
        put(t, new LuaBuiltin("math.fmod") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(number(args, 0) % number(args, 1));
            }
        });
        put(t, new LuaBuiltin("math.deg") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.toDegrees(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.rad") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(Math.toRadians(number(args, 0)));
            }
        });
        put(t, new LuaBuiltin("math.min") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                double result = number(args, 0);
                for (int i = 1; i < args.length; i++) {
                    result = Math.min(result, number(args, i));
                }
                return one(result);
            }
        });
        put(t, new LuaBuiltin("math.max") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                double result = number(args, 0);
                for (int i = 1; i < args.length; i++) {
                    result = Math.max(result, number(args, i));
                }
                return one(result);
            }
        });
        put(t, new LuaBuiltin("math.random") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (args.length == 0) {
                    return one(RANDOM.nextDouble());
                }
                long low = args.length > 1 ? (long) number(args, 0) : 1;
                long high = (long) number(args, args.length > 1 ? 1 : 0);
                if (low > high) {
                    throw new ScriptError("bad argument to 'math.random' (interval is empty)");
                }
                return one((double) (low + (long) (RANDOM.nextDouble() * (high - low + 1))));
            }
        });
        put(t, new LuaBuiltin("math.randomseed") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                RANDOM.setSeed((long) number(args, 0));
                return LuaInterp.NONE;
            }
        });
        return t;
    }

    private static LuaTable string() {
        LuaTable t = new LuaTable();
        put(t, new LuaBuiltin("string.len") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one((double) string(args, 0).length());
            }
        });
        put(t, new LuaBuiltin("string.upper") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(string(args, 0).toUpperCase(Locale.ROOT));
            }
        });
        put(t, new LuaBuiltin("string.lower") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(string(args, 0).toLowerCase(Locale.ROOT));
            }
        });
        put(t, new LuaBuiltin("string.reverse") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(new StringBuilder(string(args, 0)).reverse().toString());
            }
        });
        put(t, new LuaBuiltin("string.rep") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                String s = string(args, 0);
                int n = (int) number(args, 1);
                String sep = arg(args, 2) == null ? "" : string(args, 2);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < n; i++) {
                    if (i > 0) {
                        sb.append(sep);
                    }
                    sb.append(s);
                }
                return one(sb.toString());
            }
        });
        put(t, new LuaBuiltin("string.sub") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                String s = string(args, 0);
                int len = s.length();
                int i = (int) number(args, 1, 1);
                int j = (int) number(args, 2, -1);
                if (i < 0) {
                    i = Math.max(len + i + 1, 1);
                } else if (i == 0) {
                    i = 1;
                }
                if (j < 0) {
                    j = len + j + 1;
                } else if (j > len) {
                    j = len;
                }
                return one(i > j ? "" : s.substring(i - 1, j));
            }
        });
        put(t, new LuaBuiltin("string.find") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                String s = string(args, 0);
                String text = string(args, 1);
                int init = (int) number(args, 2, 1);
                if (!Interp.isTruthy(arg(args, 3))) {
                    for (char c : "^$*+?.([%-".toCharArray()) {
                        if (text.indexOf(c) >= 0) {
                            throw new ScriptError("string.find: patterns are not supported, so pass true as"
                                    + " the 4th argument to search for plain text, e.g. string.find(s, \"-\", 1, true)");
                        }
                    }
                }
                if (init < 0) {
                    init = Math.max(s.length() + init + 1, 1);
                } else if (init == 0) {
                    init = 1;
                }
                if (init > s.length() + 1) {
                    return one(null);
                }
                int at = s.indexOf(text, init - 1);
                return at < 0 ? one(null) : new Object[] {(double) (at + 1), (double) (at + text.length())};
            }
        });
        put(t, new LuaBuiltin("string.format") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                return one(format(this, args));
            }
        });
        return t;
    }

    /** string.format with %d %i %f %e %g %x %X %o %s %q and %%, through Java's formatter. */
    static String format(LuaBuiltin fn, Object[] args) {
        String fmt = fn.string(args, 0);
        StringBuilder out = new StringBuilder();
        int next = 1;
        for (int i = 0; i < fmt.length(); i++) {
            char c = fmt.charAt(i);
            if (c != '%') {
                out.append(c);
                continue;
            }
            int start = i++;
            while (i < fmt.length() && "-+ #0".indexOf(fmt.charAt(i)) >= 0) {
                i++;
            }
            while (i < fmt.length() && Character.isDigit(fmt.charAt(i))) {
                i++;
            }
            if (i < fmt.length() && fmt.charAt(i) == '.') {
                i++;
                while (i < fmt.length() && Character.isDigit(fmt.charAt(i))) {
                    i++;
                }
            }
            if (i >= fmt.length()) {
                throw new ScriptError("invalid conversion '" + fmt.substring(start) + "' to 'format'");
            }
            char conversion = fmt.charAt(i);
            String spec = fmt.substring(start, i);
            switch (conversion) {
                case '%':
                    out.append('%');
                    break;
                case 'd':
                case 'i': {
                    // Java takes no precision for integers.
                    int dot = spec.indexOf('.');
                    String flags = dot >= 0 ? spec.substring(0, dot) : spec;
                    out.append(String.format(Locale.ROOT, flags + "d", (long) fn.number(args, next++)));
                    break;
                }
                case 'x':
                case 'X':
                case 'o':
                    out.append(String.format(Locale.ROOT, spec + conversion, (long) fn.number(args, next++)));
                    break;
                case 'f':
                case 'e':
                case 'E':
                case 'g':
                case 'G':
                    out.append(String.format(Locale.ROOT, spec + conversion, fn.number(args, next++)));
                    break;
                case 's': {
                    Object x = LuaBuiltin.arg(args, next);
                    if (next++ >= args.length) {
                        throw fn.badArgument(args, next - 1, "value");
                    }
                    out.append(String.format(Locale.ROOT, spec + "s", LuaInterp.tostring(x)));
                    break;
                }
                case 'q': {
                    StringBuilder sb = new StringBuilder();
                    Printer.writeQuoted(sb, fn.string(args, next++));
                    out.append(sb);
                    break;
                }
                default:
                    throw new ScriptError("invalid conversion '" + spec + conversion + "' to 'format'");
            }
        }
        return out.toString();
    }

    private static LuaTable table() {
        LuaTable t = new LuaTable();
        put(t, new LuaBuiltin("table.insert") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                LuaTable list = table(args, 0);
                if (args.length == 2) {
                    list.insert(list.length() + 1, args[1]);
                } else if (args.length == 3) {
                    list.insert((int) number(args, 1), args[2]);
                } else {
                    throw new ScriptError("wrong number of arguments to 'insert'");
                }
                return LuaInterp.NONE;
            }
        });
        put(t, new LuaBuiltin("table.remove") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                LuaTable list = table(args, 0);
                return one(list.remove((int) number(args, 1, list.length())));
            }
        });
        put(t, new LuaBuiltin("table.concat") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                LuaTable list = table(args, 0);
                String sep = arg(args, 1) == null ? "" : string(args, 1);
                int i = (int) number(args, 2, 1);
                int j = (int) number(args, 3, list.length());
                StringBuilder sb = new StringBuilder();
                for (int k = i; k <= j; k++) {
                    Object v = list.get((double) k);
                    if (!(v instanceof String || v instanceof Double)) {
                        throw new ScriptError("invalid value (at index " + k + ") in table for 'concat'");
                    }
                    if (k > i) {
                        sb.append(sep);
                    }
                    sb.append(LuaInterp.tostring(v));
                }
                return one(sb.toString());
            }
        });
        put(t, new LuaBuiltin("table.unpack") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                LuaTable list = table(args, 0);
                int i = (int) number(args, 1, 1);
                int j = (int) number(args, 2, list.length());
                Object[] values = new Object[Math.max(j - i + 1, 0)];
                for (int k = i; k <= j; k++) {
                    values[k - i] = list.get((double) k);
                }
                return values;
            }
        });
        put(t, new LuaBuiltin("table.sort") {
            @Override
            Object[] call(final LuaInterp in, Object[] args) {
                LuaTable list = table(args, 0);
                final Object comp = arg(args, 1);
                int n = list.length();
                Object[] items = new Object[n];
                for (int i = 0; i < n; i++) {
                    items[i] = list.get((double) (i + 1));
                }
                try {
                    Arrays.sort(items, new Comparator<Object>() {
                        @Override
                        public int compare(Object a, Object b) {
                            if (comp == null) {
                                return LuaInterp.less(a, b) ? -1 : LuaInterp.less(b, a) ? 1 : 0;
                            }
                            if (Interp.isTruthy(LuaNodes.first(in.call(comp, new Object[] {a, b}, null)))) {
                                return -1;
                            }
                            return Interp.isTruthy(LuaNodes.first(in.call(comp, new Object[] {b, a}, null))) ? 1 : 0;
                        }
                    });
                } catch (IllegalArgumentException e) {
                    throw new ScriptError("invalid order function for sorting");
                }
                for (int i = 0; i < n; i++) {
                    list.put((double) (i + 1), items[i]);
                }
                return LuaInterp.NONE;
            }
        });
        return t;
    }
}
