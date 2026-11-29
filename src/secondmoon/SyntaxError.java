package secondmoon;

/** Source that does not parse, such as "stdin:1: unexpected symbol near '='". */
public class SyntaxError extends ScriptError {
    public SyntaxError(String message) {
        super(message);
    }
}
