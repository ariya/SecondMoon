package secondmoon;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Lua table. It changes in place, and a task and the REPL may use the
 * same table at once, so every method locks.
 * Keys keep insertion order, so pairs visits them in a predictable order.
 */
public final class LuaTable {
    private final LinkedHashMap<Object, Object> map = new LinkedHashMap<Object, Object>();

    public synchronized Object get(Object key) {
        if (key == null) {
            return null;
        }
        return map.get(normalize(key));
    }

    /** Setting a key to nil removes it, as in Lua. */
    public synchronized void put(Object key, Object value) {
        if (key == null) {
            throw new ScriptError("table index is nil");
        }
        if (key instanceof Double && ((Double) key).isNaN()) {
            throw new ScriptError("table index is NaN");
        }
        key = normalize(key);
        if (value == null) {
            map.remove(key);
        } else {
            map.put(key, value);
        }
    }

    /** -0.0 and 0.0 are the same key, as in Lua. */
    private static Object normalize(Object key) {
        if (key instanceof Double && (Double) key == 0) {
            return 0.0;
        }
        return key;
    }

    /** #t: how many of t[1], t[2], ... are present before the first nil. */
    public synchronized int length() {
        int n = 0;
        while (map.containsKey((double) (n + 1))) {
            n++;
        }
        return n;
    }

    /** A copy of the entries, so a loop over them never sees a change half done. */
    public synchronized List<Map.Entry<Object, Object>> entries() {
        List<Map.Entry<Object, Object>> copy = new ArrayList<Map.Entry<Object, Object>>(map.size());
        for (Map.Entry<Object, Object> e : map.entrySet()) {
            copy.add(new AbstractMap.SimpleImmutableEntry<Object, Object>(e.getKey(), e.getValue()));
        }
        return copy;
    }

    /** table.insert: puts value at pos and moves the items from pos on up by one. */
    public synchronized void insert(int pos, Object value) {
        int n = length();
        if (pos < 1 || pos > n + 1) {
            throw new ScriptError("bad argument #2 to 'insert' (position out of bounds)");
        }
        for (int i = n; i >= pos; i--) {
            map.put((double) (i + 1), map.get((double) i));
        }
        put((double) pos, value);
    }

    /** table.remove: takes the item at pos out and moves the later items down by one. */
    public synchronized Object remove(int pos) {
        int n = length();
        if (n == 0 && pos == 0) {
            return null;
        }
        if (pos == n + 1) {
            return map.remove((double) pos);
        }
        if (pos < 1 || pos > n) {
            throw new ScriptError("bad argument #2 to 'remove' (position out of bounds)");
        }
        Object removed = map.get((double) pos);
        for (int i = pos; i < n; i++) {
            map.put((double) i, map.get((double) (i + 1)));
        }
        map.remove((double) n);
        return removed;
    }
}
