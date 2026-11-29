package secondmoon;

/**
 * An error raised by error(value), or any runtime error once it has its
 * position. The value can be anything, and pcall gives it back.
 */
public final class LuaError extends ScriptError {
    public final Object value;
    /** True once the line where it happened is known, so it gets only one. */
    private final boolean positioned;
    /** As for error(message, level): 2 blames the line that called the function. */
    private final int level;

    public LuaError(Object value) {
        this(value, false, 1);
    }

    /** Level 0 adds no position at all. */
    static LuaError withLevel(Object value, int level) {
        return new LuaError(value, level <= 0, level);
    }

    private LuaError(Object value, boolean positioned, int level) {
        super(value instanceof String || value instanceof Double
                ? LuaInterp.tostring(value)
                : "(error object is a " + LuaInterp.type(value) + " value)");
        this.value = value;
        this.positioned = positioned;
        this.level = level;
    }

    /** Leaving a function: an error for the caller's line is now one level closer. */
    LuaError leaveFunction() {
        return level > 1 ? new LuaError(value, positioned, level - 1) : this;
    }

    /**
     * e with the place it happened in front, such as "stdin:2: ", as Lua
     * reports it. A stop and a syntax error stay as they are.
     */
    static ScriptError at(String where, ScriptError e) {
        if (e instanceof Interrupted || e instanceof SyntaxError) {
            return e;
        }
        if (e instanceof LuaError) {
            LuaError error = (LuaError) e;
            if (error.positioned || error.level > 1) {
                return error;
            }
            Object value = error.value instanceof String || error.value instanceof Double
                    ? where + LuaInterp.tostring(error.value) : error.value;
            return new LuaError(value, true, 1);
        }
        return new LuaError(where + e.getMessage(), true, 1);
    }
}
