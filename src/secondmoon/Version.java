package secondmoon;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * (version) tells which Second Moon is on the robot, since the file is copied
 * by hand through OnBot Java and it is easy to lose track. COMMIT is "main" in
 * development; a release build puts the short commit hash here.
 */
public final class Version {
    public static final int MAJOR = 1;
    public static final int MINOR = 1;
    public static final int PATCH = 30;
    public static final String COMMIT = "main";

    private Version() {
    }

    public static String number() {
        return MAJOR + "." + MINOR + "." + PATCH;
    }

    /** The first line a client sees, such as "Second Moon version 1.1.30 (commit ab123)". */
    public static String greeting(String commit) {
        String line = "Second Moon version " + number();
        return "main".equals(commit) ? line : line + " (commit " + commit + ")";
    }

    /** Short, for the Driver Hub's one status line, such as "Second Moon 1.1.30 (ab123)". */
    public static String title(String commit) {
        String line = "Second Moon " + number();
        return "main".equals(commit) ? line : line + " (" + commit + ")";
    }

    public static void install(Env env) {
        Builtins.define(env, new Builtin("version") {
            @Override
            public Object invoke(Interp interp, Object[] args) {
                checkArity(args, 0, 0);
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("version", number());
                m.put("major", (double) MAJOR);
                m.put("minor", (double) MINOR);
                m.put("patch", (double) PATCH);
                m.put("commit", COMMIT);
                return m;
            }
        });
    }
}
