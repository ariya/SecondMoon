package secondmoon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * The global variables. Every REPL session and task shares them, so access
 * is synchronized: a task sees a new value as soon as the REPL sets it.
 */
public final class Env {
    private final HashMap<String, Object> bindings = new HashMap<String, Object>();

    /** Setting nil removes the name, as in Lua. */
    public synchronized void define(String name, Object value) {
        if (value == null) {
            bindings.remove(name);
        } else {
            bindings.put(name, value);
        }
    }

    /** nil for a name that is not defined. */
    public synchronized Object get(String name) {
        return bindings.get(name);
    }

    public synchronized List<String> names() {
        return new ArrayList<String>(bindings.keySet());
    }
}
