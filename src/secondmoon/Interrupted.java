package secondmoon;

/**
 * Raised in a loop or time.sleep when its thread is stopped: by task.stop,
 * or STOP on the Driver Hub. pcall never catches it, so a stopped loop
 * cannot carry on.
 */
public final class Interrupted extends ScriptError {
    public Interrupted() {
        super("Interrupted");
    }
}
