package secondmoon;

/** An error while running, which the REPL reports with its message alone, as Lua does. */
public class ScriptError extends RuntimeException {
    public ScriptError(String message) {
        super(message);
    }
}
