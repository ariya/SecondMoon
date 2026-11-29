package secondmoon;

import java.io.PrintWriter;

/**
 * The Lua language. Its globals hold only Lua's own library, and the
 * hardware modules appear as tables, such as motor.set_power.
 */
public final class Lua implements Language {
    @Override
    public Env createGlobals() {
        Env globals = new Env();
        TimeModule.install(globals);
        Version.install(globals);
        LuaLibrary.install(globals);
        LuaLibrary.expose(globals);
        LuaPrelude.load(globals);
        return globals;
    }

    @Override
    public Repl newRepl(Env globals, PrintWriter out) {
        LuaLibrary.expose(globals);
        return new LuaRepl(globals, out);
    }
}
