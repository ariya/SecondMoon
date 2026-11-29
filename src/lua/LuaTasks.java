package secondmoon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * task.start, task.stop and task.running: background loops, each kept under
 * a name, so starting a task again replaces the old one instead of running
 * both. Every connection shares them. Unnamed functions share the name nil.
 */
final class LuaTasks {
    private final Map<String, Future> tasks = new HashMap<String, Future>();

    void install(LuaTable task) {
        task.put("start", new LuaBuiltin("task.start") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                Object f = args.length > 1 ? args[1] : arg(args, 0);
                if (!(f instanceof Fn)) {
                    throw badArgument(args, args.length > 1 ? 1 : 0, "function");
                }
                String name = args.length > 1 ? nameOf(args[0]) : nameOf(f);
                stop(name);
                Future future = new Future(in, (Fn) f, LuaInterp.NONE);
                Future replaced;
                synchronized (LuaTasks.this) {
                    replaced = tasks.put(name, future);
                }
                future.start();
                // Another connection started the same name in the meantime.
                if (replaced != null) {
                    replaced.cancel();
                }
                return one(future);
            }
        });
        task.put("stop", new LuaBuiltin("task.stop") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                if (args.length == 0) {
                    List<Future> all;
                    synchronized (LuaTasks.this) {
                        all = new ArrayList<Future>(tasks.values());
                        tasks.clear();
                    }
                    boolean any = false;
                    for (Future future : all) {
                        any |= future.cancel();
                    }
                    return one(any);
                }
                return one(stop(nameOf(args[0])));
            }
        });
        task.put("running", new LuaBuiltin("task.running") {
            @Override
            Object[] call(LuaInterp in, Object[] args) {
                synchronized (LuaTasks.this) {
                    if (args.length == 0) {
                        for (Future future : tasks.values()) {
                            if (!future.isDone()) {
                                return one(true);
                            }
                        }
                        return one(false);
                    }
                    Future future = tasks.get(nameOf(args[0]));
                    return one(future != null && !future.isDone());
                }
            }
        });
    }

    /** Cancels outside the lock, since cancel waits for the task's thread to end. */
    private boolean stop(String name) {
        Future future;
        synchronized (this) {
            future = tasks.remove(name);
        }
        return future != null && future.cancel();
    }

    /** A task is named by a string, or after the function it runs. */
    private static String nameOf(Object x) {
        if (x == null || x instanceof String) {
            return (String) x;
        }
        if (x instanceof Fn) {
            return ((Fn) x).named() ? ((Fn) x).name() : null;
        }
        throw new ScriptError("task names are strings or functions, got: " + LuaInterp.type(x));
    }
}
