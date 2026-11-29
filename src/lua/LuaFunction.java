package secondmoon;

/** A function written in Lua, with the locals it closes over. */
public final class LuaFunction implements Fn {
    private final LuaNodes.FuncBody body;
    private final LuaNodes.Scope closure;

    LuaFunction(LuaNodes.FuncBody body, LuaNodes.Scope closure) {
        this.body = body;
        this.closure = closure;
    }

    @Override
    public String name() {
        return body.name != null ? body.name : "anonymous";
    }

    /** False for function() ... end, so task.start counts all of those as one task. */
    @Override
    public boolean named() {
        return body.name != null;
    }

    /** Called from Lua: missing arguments are nil and extra ones are dropped. */
    Object[] call(LuaInterp in, Object[] args) {
        LuaNodes.Scope scope = closure;
        for (int i = 0; i < body.params.length; i++) {
            scope = new LuaNodes.Scope(body.params[i], i < args.length ? args[i] : null, scope);
        }
        Object signal;
        try {
            signal = body.block.exec(in, scope);
        } catch (LuaError e) {
            throw e.leaveFunction();
        }
        return signal instanceof LuaNodes.Returned ? ((LuaNodes.Returned) signal).values : LuaInterp.NONE;
    }

    /** Called from the runtime, such as a task or publish: the values cross over both ways. */
    @Override
    public Object invoke(Interp interp, Object[] args) {
        // A build has one language, so the runtime always calls back with Lua's interpreter.
        Object[] values = call((LuaInterp) interp, LuaInterp.toLua(args));
        return LuaInterp.toRuntime(LuaNodes.first(values));
    }
}
