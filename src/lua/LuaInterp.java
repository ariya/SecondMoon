package secondmoon;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The Lua evaluator's helpers: calls, indexing, arithmetic, comparison and
 * printing. LuaNodes does the walking.
 *
 * Values cross into the runtime (hardware modules, tasks) through toRuntime
 * and come back through toLua: a table becomes a Java list or map, which
 * the runtime can read without knowing Lua.
 */
public final class LuaInterp extends Interp {
    static final Object[] NONE = new Object[0];
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?");
    private static final Pattern HEX = Pattern.compile("[+-]?0[xX][0-9a-fA-F]+");

    public LuaInterp(Env globals, PrintWriter out) {
        super(globals, out);
    }

    /** As the Lua REPL shows errors: just the message. */
    @Override
    public String describe(Throwable e) {
        if (e instanceof ScriptError) {
            return e.getMessage();
        }
        if (e instanceof StackOverflowError) {
            return "stack overflow";
        }
        return e.getMessage() != null ? e.getClass().getSimpleName() + ": " + e.getMessage() : e.getClass().getSimpleName();
    }

    /** Runs a chunk, giving the values of its return statement, if any. chunk names it in errors. */
    public Object[] run(String src, String chunk) {
        Object signal = LuaParser.parse(src, chunk).exec(this, null);
        return signal instanceof LuaNodes.Returned ? ((LuaNodes.Returned) signal).values : NONE;
    }

    // ---- Calls and tables ----

    /** what names the function in an error, such as "global 'drive'". */
    Object[] call(Object f, Object[] args, String what) {
        if (f instanceof LuaFunction) {
            return ((LuaFunction) f).call(this, args);
        }
        if (f instanceof LuaBuiltin) {
            return ((LuaBuiltin) f).call(this, args);
        }
        if (f instanceof Fn) {
            Object[] converted = new Object[args.length];
            for (int i = 0; i < args.length; i++) {
                converted[i] = toRuntime(args[i]);
            }
            Object result = ((Fn) f).invoke(this, converted);
            // A Java function that gives nil gives no value, as a Lua function with no return.
            return result == null ? NONE : new Object[] {toLua(result)};
        }
        throw new ScriptError("attempt to call " + valueName(f, what));
    }

    Object index(Object obj, Object key, String what) {
        if (obj instanceof LuaTable) {
            return ((LuaTable) obj).get(key);
        }
        if (obj instanceof String) {
            // s:upper() finds upper in the string table.
            Object lib = globals.get("string");
            if (lib instanceof LuaTable) {
                return ((LuaTable) lib).get(key);
            }
        }
        throw new ScriptError("attempt to index " + valueName(obj, what));
    }

    void setIndex(Object obj, Object key, Object value, String what) {
        if (!(obj instanceof LuaTable)) {
            throw new ScriptError("attempt to index " + valueName(obj, what));
        }
        ((LuaTable) obj).put(key, value);
    }

    /** "a nil value (global 'x')", for error messages. */
    static String valueName(Object x, String what) {
        return "a " + type(x) + " value" + (what != null ? " (" + what + ")" : "");
    }

    // ---- Operators ----

    static Object arith(String op, Object a, Object b, LuaNodes.Expr ea, LuaNodes.Expr eb) {
        Double x = toNumber(a);
        Double y = toNumber(b);
        if (x == null || y == null) {
            boolean first = x == null;
            LuaNodes.Expr e = first ? ea : eb;
            throw new ScriptError("attempt to perform arithmetic on " + valueName(first ? a : b, e == null ? null : e.what()));
        }
        switch (op) {
            case "+":
                return x + y;
            case "-":
                return x - y;
            case "*":
                return x * y;
            case "/":
                return x / y;
            case "%":
                return x - Math.floor(x / y) * y;
            default:
                return Math.pow(x, y);
        }
    }

    static Object concat(Object a, Object b, LuaNodes.Expr ea, LuaNodes.Expr eb) {
        if (!(a instanceof String || a instanceof Double)) {
            throw new ScriptError("attempt to concatenate " + valueName(a, ea.what()));
        }
        if (!(b instanceof String || b instanceof Double)) {
            throw new ScriptError("attempt to concatenate " + valueName(b, eb.what()));
        }
        return tostring(a) + tostring(b);
    }

    static boolean rawEquals(Object a, Object b) {
        if (a == b) {
            return true;
        }
        if (a instanceof Double && b instanceof Double) {
            return ((Double) a).doubleValue() == ((Double) b).doubleValue();
        }
        if (a instanceof String || a instanceof Boolean) {
            return a.equals(b);
        }
        return false;
    }

    static boolean less(Object a, Object b) {
        if (a instanceof Double && b instanceof Double) {
            return (Double) a < (Double) b;
        }
        if (a instanceof String && b instanceof String) {
            return ((String) a).compareTo((String) b) < 0;
        }
        throw compareError(a, b);
    }

    static boolean lessOrEqual(Object a, Object b) {
        if (a instanceof Double && b instanceof Double) {
            return (Double) a <= (Double) b;
        }
        if (a instanceof String && b instanceof String) {
            return ((String) a).compareTo((String) b) <= 0;
        }
        throw compareError(a, b);
    }

    private static ScriptError compareError(Object a, Object b) {
        String x = type(a);
        String y = type(b);
        return new ScriptError(x.equals(y) ? "attempt to compare two " + x + " values" : "attempt to compare " + x + " with " + y);
    }

    static Object length(Object x, String what) {
        if (x instanceof String) {
            return (double) ((String) x).length();
        }
        if (x instanceof LuaTable) {
            return (double) ((LuaTable) x).length();
        }
        throw new ScriptError("attempt to get length of " + valueName(x, what));
    }

    // ---- Conversions ----

    /** A number, or a string that reads as one (Lua converts those for arithmetic); null otherwise. */
    static Double toNumber(Object x) {
        if (x instanceof Double) {
            return (Double) x;
        }
        if (x instanceof String) {
            String s = ((String) x).trim();
            if (DECIMAL.matcher(s).matches()) {
                return Double.parseDouble(s);
            }
            if (HEX.matcher(s).matches()) {
                boolean negative = s.startsWith("-");
                String digits = s.substring(s.indexOf('x') >= 0 ? s.indexOf('x') + 1 : s.indexOf('X') + 1);
                double value = (double) Long.parseLong(digits, 16);
                return negative ? -value : value;
            }
        }
        return null;
    }

    static String type(Object x) {
        if (x == null) {
            return "nil";
        }
        if (x instanceof Boolean) {
            return "boolean";
        }
        if (x instanceof Double) {
            return "number";
        }
        if (x instanceof String) {
            return "string";
        }
        if (x instanceof LuaTable) {
            return "table";
        }
        if (x instanceof Fn) {
            return "function";
        }
        return "userdata";
    }

    /**
     * As print shows a value. Unlike Lua, a table shows its contents, such
     * as {1, 2, x = 3}, rather than its address: more use on a robot.
     */
    static String tostring(Object x) {
        StringBuilder sb = new StringBuilder();
        write(sb, x, false, new IdentityHashMap<Object, Boolean>());
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object x, boolean quoted, Map<Object, Boolean> seen) {
        if (x instanceof LuaTable) {
            writeTable(sb, (LuaTable) x, seen);
        } else {
            Printer.write(sb, x, quoted);
        }
    }

    private static void writeTable(StringBuilder sb, LuaTable t, Map<Object, Boolean> seen) {
        if (seen.containsKey(t)) {
            sb.append("{...}");
            return;
        }
        seen.put(t, Boolean.TRUE);
        int n = t.length();
        List<Map.Entry<Object, Object>> entries = t.entries();
        sb.append('{');
        boolean first = true;
        for (int i = 1; i <= n; i++) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            write(sb, t.get((double) i), true, seen);
        }
        for (Map.Entry<Object, Object> e : entries) {
            Object k = e.getKey();
            if (k instanceof Double && (Double) k >= 1 && (Double) k <= n && (Double) k == Math.floor((Double) k)) {
                continue;
            }
            if (!first) {
                sb.append(", ");
            }
            first = false;
            Printer.writeKey(sb, k);
            write(sb, e.getValue(), true, seen);
        }
        sb.append('}');
        seen.remove(t);
    }

    /** A value from the shared runtime as Lua sees it. */
    static Object toLua(Object x) {
        if (x instanceof Map) {
            LuaTable t = new LuaTable();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) x).entrySet()) {
                t.put(toLua(e.getKey()), toLua(e.getValue()));
            }
            return t;
        }
        if (x instanceof List) {
            LuaTable t = new LuaTable();
            List<?> items = (List<?>) x;
            for (int i = 0; i < items.size(); i++) {
                t.put((double) (i + 1), toLua(items.get(i)));
            }
            return t;
        }
        return x;
    }

    static Object[] toLua(Object[] values) {
        Object[] result = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = toLua(values[i]);
        }
        return result;
    }

    /**
     * A Lua value as the shared runtime expects it: a table of 1..n becomes a
     * list, and any other table a map.
     */
    static Object toRuntime(Object x) {
        if (!(x instanceof LuaTable)) {
            return x;
        }
        LuaTable t = (LuaTable) x;
        List<Map.Entry<Object, Object>> entries = t.entries();
        int n = t.length();
        if (n > 0 && n == entries.size()) {
            List<Object> v = new ArrayList<Object>();
            for (int i = 1; i <= n; i++) {
                v.add(toRuntime(t.get((double) i)));
            }
            return v;
        }
        Map<Object, Object> m = new LinkedHashMap<Object, Object>();
        for (Map.Entry<Object, Object> e : entries) {
            m.put(e.getKey(), toRuntime(e.getValue()));
        }
        return m;
    }
}
