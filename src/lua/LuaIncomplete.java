package secondmoon;

/** The input ended in the middle of a statement; the REPL waits for more lines. */
public final class LuaIncomplete extends SyntaxError {
    public LuaIncomplete(String message) {
        super(message);
    }
}
