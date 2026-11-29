package secondmoon;

/** Helpers for the functions that modules write in Java. */
public final class Builtins {
    private Builtins() {
    }

    /** Makes fn a global under its name, such as motor.set_power; Lua then finds it in the motor table. */
    public static void define(Env env, Builtin fn) {
        env.define(fn.name(), fn);
    }

    static double toNumber(Object x, String fnName) {
        if (x instanceof Double) {
            return (Double) x;
        }
        throw new ScriptError(fnName + " expects a number, got: " + Printer.print(x));
    }

    /**
     * An option such as "run_to_position", or null for anything but a
     * string. A "-" counts as "_", so "4-bar" is "4_bar".
     */
    static String option(Object x) {
        return x instanceof String ? ((String) x).replace('-', '_') : null;
    }

    /**
     * The table of named arguments of a setup function, such as
     * imu.init{logo = "up", usb = "backward"}. With names, two arguments in the
     * wrong order cannot pass silently, and an unknown key is an error, so a
     * typo is not ignored.
     */
    static java.util.Map<?, ?> namedArgs(Object[] args, String fnName, String example, String... keys) {
        Object arg = args.length == 0 ? null : args[0];
        if (!(arg instanceof java.util.Map)) {
            throw new ScriptError(fnName + " expects a table such as " + example + ", got: " + Printer.print(arg));
        }
        if (args.length > 1) {
            throw new ScriptError(fnName + " expects 1 argument, got " + args.length);
        }
        java.util.Map<?, ?> given = (java.util.Map<?, ?>) arg;
        for (Object key : given.keySet()) {
            if (!java.util.Arrays.asList(keys).contains(key)) {
                StringBuilder names = new StringBuilder();
                for (int i = 0; i < keys.length; i++) {
                    names.append(i == 0 ? "" : i == keys.length - 1 ? " and " : ", ").append(keys[i]);
                }
                throw new ScriptError(fnName + " expects the keys " + names + ", got: " + Printer.print(key));
            }
        }
        return given;
    }
}
