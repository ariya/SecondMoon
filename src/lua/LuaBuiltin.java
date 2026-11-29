package secondmoon;

/**
 * A Lua library function written in Java. Unlike the runtime's builtins, it
 * takes and gives Lua values, and can give several values, as pairs does.
 */
abstract class LuaBuiltin extends Builtin {
    LuaBuiltin(String name) {
        super(name);
    }

    abstract Object[] call(LuaInterp in, Object[] args);

    @Override
    public final Object invoke(Interp interp, Object[] args) {
        Object[] values = call((LuaInterp) interp, LuaInterp.toLua(args));
        return LuaInterp.toRuntime(LuaNodes.first(values));
    }

    static Object[] one(Object value) {
        return new Object[] {value};
    }

    static Object arg(Object[] args, int i) {
        return i < args.length ? args[i] : null;
    }

    double number(Object[] args, int i) {
        Double d = LuaInterp.toNumber(arg(args, i));
        if (d == null) {
            throw badArgument(args, i, "number");
        }
        return d;
    }

    /** A number, or def when the argument is nil or missing. */
    double number(Object[] args, int i, double def) {
        return arg(args, i) == null ? def : number(args, i);
    }

    String string(Object[] args, int i) {
        Object x = arg(args, i);
        if (x instanceof String) {
            return (String) x;
        }
        if (x instanceof Double) {
            return LuaInterp.tostring(x);
        }
        throw badArgument(args, i, "string");
    }

    LuaTable table(Object[] args, int i) {
        Object x = arg(args, i);
        if (x instanceof LuaTable) {
            return (LuaTable) x;
        }
        throw badArgument(args, i, "table");
    }

    /** As Lua words it: bad argument #1 to 'math.floor' (number expected, got nil). */
    ScriptError badArgument(Object[] args, int i, String expected) {
        String got = i < args.length ? LuaInterp.type(args[i]) : "no value";
        return new ScriptError("bad argument #" + (i + 1) + " to '" + name() + "' (" + expected + " expected, got " + got + ")");
    }
}
