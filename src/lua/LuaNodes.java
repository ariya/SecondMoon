package secondmoon;

import java.util.List;

/** The syntax tree of a Lua chunk, which evaluates itself. */
final class LuaNodes {
    private LuaNodes() {
    }

    /** What a statement gives back when a loop is to end. */
    static final Object BREAK = new Object();
    /** What a repeat body gives back when its until test holds. */
    static final Object UNTIL_DONE = new Object();

    /** What a statement gives back when the function is to return. */
    static final class Returned {
        final Object[] values;

        Returned(Object[] values) {
            this.values = values;
        }
    }

    /** A local variable. The parser makes one for each declaration, so `local x` twice gives two variables. */
    static final class LocalVar {
        final String name;

        LocalVar(String name) {
            this.name = name;
        }
    }

    /**
     * The value of one local, linked to the locals declared before it. A
     * closure keeps the chain, so it shares the variables with the code
     * around it, as in Lua. Volatile, since a task may run that closure.
     */
    static final class Scope {
        final LocalVar var;
        volatile Object value;
        final Scope parent;

        Scope(LocalVar var, Object value, Scope parent) {
            this.var = var;
            this.value = value;
            this.parent = parent;
        }

        static Scope find(Scope scope, LocalVar var) {
            for (Scope s = scope; s != null; s = s.parent) {
                if (s.var == var) {
                    return s;
                }
            }
            throw new IllegalStateException("local " + var.name + " is not bound");
        }
    }

    // ---- Expressions ----

    abstract static class Expr {
        abstract Object eval(LuaInterp in, Scope s);

        /** All the values of a function call; one value for anything else. */
        Object[] evalMulti(LuaInterp in, Scope s) {
            return new Object[] {eval(in, s)};
        }

        boolean multi() {
            return false;
        }

        /** How an error names this, such as "global 'x'", or null. */
        String what() {
            return null;
        }
    }

    static final class Const extends Expr {
        final Object value;

        Const(Object value) {
            this.value = value;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return value;
        }
    }

    static final class Name extends Expr {
        final String name;
        /** Null for a global. */
        final LocalVar local;
        final boolean global;

        Name(String name, LocalVar local) {
            this.name = name;
            this.local = local;
            this.global = local == null;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return local != null ? Scope.find(s, local).value : in.globals.get(name);
        }

        void assign(LuaInterp in, Scope s, Object value) {
            if (local != null) {
                Scope.find(s, local).value = value;
            } else {
                in.globals.define(name, value);
            }
        }

        @Override
        String what() {
            return (local != null ? "local '" : "global '") + name + "'";
        }
    }

    static final class Index extends Expr {
        final Expr obj;
        final Expr key;

        Index(Expr obj, Expr key) {
            this.obj = obj;
            this.key = key;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            Object o = obj.eval(in, s);
            return in.index(o, key.eval(in, s), obj.what());
        }

        @Override
        String what() {
            if (key instanceof Const && ((Const) key).value instanceof String) {
                return "field '" + ((Const) key).value + "'";
            }
            return null;
        }
    }

    static final class Call extends Expr {
        final Expr fn;
        final Expr[] args;

        Call(Expr fn, Expr[] args) {
            this.fn = fn;
            this.args = args;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return first(evalMulti(in, s));
        }

        @Override
        Object[] evalMulti(LuaInterp in, Scope s) {
            Object f = fn.eval(in, s);
            return in.call(f, evalList(in, s, args, null, false), fn.what());
        }

        @Override
        boolean multi() {
            return true;
        }
    }

    /** obj:name(args), which passes obj as the first argument. */
    static final class MethodCall extends Expr {
        final Expr obj;
        final String name;
        final Expr[] args;

        MethodCall(Expr obj, String name, Expr[] args) {
            this.obj = obj;
            this.name = name;
            this.args = args;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return first(evalMulti(in, s));
        }

        @Override
        Object[] evalMulti(LuaInterp in, Scope s) {
            Object o = obj.eval(in, s);
            Object f = in.index(o, name, obj.what());
            return in.call(f, evalList(in, s, args, o, true), "method '" + name + "'");
        }

        @Override
        boolean multi() {
            return true;
        }
    }

    static final class Function extends Expr {
        final FuncBody body;

        Function(FuncBody body) {
            this.body = body;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return new LuaFunction(body, s);
        }
    }

    /** {1, 2, x = 3, [k] = v}. keys[i] is null for a positional item. */
    static final class Table extends Expr {
        final Expr[] keys;
        final Expr[] values;

        Table(Expr[] keys, Expr[] values) {
            this.keys = keys;
            this.values = values;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            LuaTable t = new LuaTable();
            double next = 1;
            for (int i = 0; i < values.length; i++) {
                if (keys[i] != null) {
                    Object k = keys[i].eval(in, s);
                    t.put(k, values[i].eval(in, s));
                } else if (i == values.length - 1 && values[i].multi()) {
                    for (Object v : values[i].evalMulti(in, s)) {
                        t.put(next++, v);
                    }
                } else {
                    t.put(next++, values[i].eval(in, s));
                }
            }
            return t;
        }
    }

    static final class Binary extends Expr {
        final String op;
        final Expr a;
        final Expr b;

        Binary(String op, Expr a, Expr b) {
            this.op = op;
            this.a = a;
            this.b = b;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            Object x = a.eval(in, s);
            Object y = b.eval(in, s);
            switch (op) {
                case "..":
                    return LuaInterp.concat(x, y, a, b);
                case "==":
                    return LuaInterp.rawEquals(x, y);
                case "~=":
                    return !LuaInterp.rawEquals(x, y);
                case "<":
                    return LuaInterp.less(x, y);
                case "<=":
                    return LuaInterp.lessOrEqual(x, y);
                case ">":
                    return LuaInterp.less(y, x);
                case ">=":
                    return LuaInterp.lessOrEqual(y, x);
                default:
                    return LuaInterp.arith(op, x, y, a, b);
            }
        }
    }

    static final class And extends Expr {
        final Expr a;
        final Expr b;

        And(Expr a, Expr b) {
            this.a = a;
            this.b = b;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            Object x = a.eval(in, s);
            return Interp.isTruthy(x) ? b.eval(in, s) : x;
        }
    }

    static final class Or extends Expr {
        final Expr a;
        final Expr b;

        Or(Expr a, Expr b) {
            this.a = a;
            this.b = b;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            Object x = a.eval(in, s);
            return Interp.isTruthy(x) ? x : b.eval(in, s);
        }
    }

    static final class Unary extends Expr {
        final String op;
        final Expr a;

        Unary(String op, Expr a) {
            this.op = op;
            this.a = a;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            Object x = a.eval(in, s);
            switch (op) {
                case "not":
                    return !Interp.isTruthy(x);
                case "#":
                    return LuaInterp.length(x, a.what());
                default:
                    return LuaInterp.arith("-", 0.0, x, null, a);
            }
        }
    }

    /** (f()) gives only the first value. */
    static final class Paren extends Expr {
        final Expr e;

        Paren(Expr e) {
            this.e = e;
        }

        @Override
        Object eval(LuaInterp in, Scope s) {
            return e.eval(in, s);
        }
    }

    static Object first(Object[] values) {
        return values.length > 0 ? values[0] : null;
    }

    /** The values of exprs; the last one gives all its values. With hasSelf, self comes first. */
    static Object[] evalList(LuaInterp in, Scope s, Expr[] exprs, Object self, boolean hasSelf) {
        int offset = hasSelf ? 1 : 0;
        if (exprs.length > 0 && exprs[exprs.length - 1].multi()) {
            Object[] head = new Object[offset + exprs.length - 1];
            if (hasSelf) {
                head[0] = self;
            }
            for (int i = 0; i < exprs.length - 1; i++) {
                head[offset + i] = exprs[i].eval(in, s);
            }
            Object[] tail = exprs[exprs.length - 1].evalMulti(in, s);
            Object[] all = new Object[head.length + tail.length];
            System.arraycopy(head, 0, all, 0, head.length);
            System.arraycopy(tail, 0, all, head.length, tail.length);
            return all;
        }
        Object[] values = new Object[offset + exprs.length];
        if (hasSelf) {
            values[0] = self;
        }
        for (int i = 0; i < exprs.length; i++) {
            values[offset + i] = exprs[i].eval(in, s);
        }
        return values;
    }

    /** values cut or padded with nil to n. */
    static Object[] adjust(Object[] values, int n) {
        if (values.length == n) {
            return values;
        }
        Object[] result = new Object[n];
        System.arraycopy(values, 0, result, 0, Math.min(n, values.length));
        return result;
    }

    // ---- Statements ----

    /** exec gives back null to go on, BREAK, or a Returned. */
    abstract static class Stat {
        /** Where it starts, such as "stdin:2: ", for error messages. */
        String where = "";

        abstract Object exec(LuaInterp in, Scope s);
    }

    /** A statement that adds locals for the rest of its block. */
    abstract static class Declaration extends Stat {
        abstract Scope declare(LuaInterp in, Scope s);

        @Override
        Object exec(LuaInterp in, Scope s) {
            declare(in, s);
            return null;
        }
    }

    static final class Block {
        final Stat[] stats;

        Block(List<Stat> stats) {
            this.stats = stats.toArray(new Stat[0]);
        }

        Object exec(LuaInterp in, Scope s) {
            return run(in, s, null);
        }

        /** With until (from repeat ... until), tests it with the block's locals still in scope. */
        Object run(LuaInterp in, Scope s, Expr until) {
            for (Stat stat : stats) {
                try {
                    if (stat instanceof Declaration) {
                        s = ((Declaration) stat).declare(in, s);
                        continue;
                    }
                    Object signal = stat.exec(in, s);
                    if (signal != null) {
                        return signal;
                    }
                } catch (ScriptError e) {
                    throw LuaError.at(stat.where, e);
                }
            }
            if (until != null && Interp.isTruthy(until.eval(in, s))) {
                return UNTIL_DONE;
            }
            return null;
        }
    }

    static final class FuncBody {
        final String name;
        final LocalVar[] params;
        final Block block;

        FuncBody(String name, List<LocalVar> params, Block block) {
            this.name = name;
            this.params = params.toArray(new LocalVar[0]);
            this.block = block;
        }
    }

    static final class Local extends Declaration {
        final LocalVar[] vars;
        final Expr[] exprs;

        Local(List<LocalVar> vars, Expr[] exprs) {
            this.vars = vars.toArray(new LocalVar[0]);
            this.exprs = exprs;
        }

        @Override
        Scope declare(LuaInterp in, Scope s) {
            Object[] values = adjust(evalList(in, s, exprs, null, false), vars.length);
            for (int i = 0; i < vars.length; i++) {
                s = new Scope(vars[i], values[i], s);
            }
            return s;
        }
    }

    /** local function f: f is in scope inside its own body, so it can call itself. */
    static final class LocalFunction extends Declaration {
        final LocalVar var;
        final FuncBody body;

        LocalFunction(LocalVar var, FuncBody body) {
            this.var = var;
            this.body = body;
        }

        @Override
        Scope declare(LuaInterp in, Scope s) {
            Scope scope = new Scope(var, null, s);
            scope.value = new LuaFunction(body, scope);
            return scope;
        }
    }

    static final class Assign extends Stat {
        final Expr[] targets;
        final Expr[] exprs;

        Assign(Expr[] targets, Expr[] exprs) {
            this.targets = targets;
            this.exprs = exprs;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            // The tables and keys are found first, then every value, then the assignments.
            Object[] objs = new Object[targets.length];
            Object[] keys = new Object[targets.length];
            for (int i = 0; i < targets.length; i++) {
                if (targets[i] instanceof Index) {
                    Index target = (Index) targets[i];
                    objs[i] = target.obj.eval(in, s);
                    keys[i] = target.key.eval(in, s);
                }
            }
            Object[] values = adjust(evalList(in, s, exprs, null, false), targets.length);
            for (int i = 0; i < targets.length; i++) {
                if (targets[i] instanceof Index) {
                    in.setIndex(objs[i], keys[i], values[i], ((Index) targets[i]).obj.what());
                } else {
                    ((Name) targets[i]).assign(in, s, values[i]);
                }
            }
            return null;
        }
    }

    static final class CallStat extends Stat {
        final Expr call;

        CallStat(Expr call) {
            this.call = call;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            call.evalMulti(in, s);
            return null;
        }
    }

    static final class Do extends Stat {
        final Block block;

        Do(Block block) {
            this.block = block;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            return block.exec(in, s);
        }
    }

    static final class While extends Stat {
        final Expr cond;
        final Block block;

        While(Expr cond, Block block) {
            this.cond = cond;
            this.block = block;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            while (Interp.isTruthy(cond.eval(in, s))) {
                Interp.checkStop();
                Object signal = block.exec(in, s);
                if (signal == BREAK) {
                    break;
                }
                if (signal != null) {
                    return signal;
                }
            }
            return null;
        }
    }

    static final class Repeat extends Stat {
        final Block block;
        final Expr cond;

        Repeat(Block block, Expr cond) {
            this.block = block;
            this.cond = cond;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            while (true) {
                Interp.checkStop();
                Object signal = block.run(in, s, cond);
                if (signal == UNTIL_DONE || signal == BREAK) {
                    return null;
                }
                if (signal != null) {
                    return signal;
                }
            }
        }
    }

    static final class If extends Stat {
        final Expr[] conds;
        final Block[] blocks;
        /** Null when there is no else. */
        final Block orElse;

        If(List<Expr> conds, List<Block> blocks, Block orElse) {
            this.conds = conds.toArray(new Expr[0]);
            this.blocks = blocks.toArray(new Block[0]);
            this.orElse = orElse;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            for (int i = 0; i < conds.length; i++) {
                if (Interp.isTruthy(conds[i].eval(in, s))) {
                    return blocks[i].exec(in, s);
                }
            }
            return orElse != null ? orElse.exec(in, s) : null;
        }
    }

    /** for i = start, limit, step do ... end */
    static final class NumericFor extends Stat {
        final LocalVar var;
        final Expr start;
        final Expr limit;
        /** Null means 1. */
        final Expr step;
        final Block block;

        NumericFor(LocalVar var, Expr start, Expr limit, Expr step, Block block) {
            this.var = var;
            this.start = start;
            this.limit = limit;
            this.step = step;
            this.block = block;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            double i = forNumber(start.eval(in, s), "initial");
            double end = forNumber(limit.eval(in, s), "limit");
            double by = step == null ? 1 : forNumber(step.eval(in, s), "step");
            if (by == 0) {
                throw new ScriptError("'for' step is zero");
            }
            for (; by > 0 ? i <= end : i >= end; i += by) {
                Interp.checkStop();
                Object signal = block.exec(in, new Scope(var, i, s));
                if (signal == BREAK) {
                    break;
                }
                if (signal != null) {
                    return signal;
                }
            }
            return null;
        }

        private static double forNumber(Object x, String what) {
            Double d = LuaInterp.toNumber(x);
            if (d == null) {
                throw new ScriptError("'for' " + what + " value must be a number");
            }
            return d;
        }
    }

    /** for k, v in pairs(t) do ... end: calls the iterator until its first value is nil. */
    static final class GenericFor extends Stat {
        final LocalVar[] vars;
        final Expr[] exprs;
        final Block block;

        GenericFor(List<LocalVar> vars, Expr[] exprs, Block block) {
            this.vars = vars.toArray(new LocalVar[0]);
            this.exprs = exprs;
            this.block = block;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            Object[] init = adjust(evalList(in, s, exprs, null, false), 3);
            Object f = init[0];
            Object state = init[1];
            Object control = init[2];
            while (true) {
                Interp.checkStop();
                Object[] values = adjust(in.call(f, new Object[] {state, control}, "for iterator"), vars.length);
                if (values[0] == null) {
                    return null;
                }
                control = values[0];
                Scope inner = s;
                for (int i = 0; i < vars.length; i++) {
                    inner = new Scope(vars[i], values[i], inner);
                }
                Object signal = block.exec(in, inner);
                if (signal == BREAK) {
                    return null;
                }
                if (signal != null) {
                    return signal;
                }
            }
        }
    }

    static final class Return extends Stat {
        final Expr[] exprs;

        Return(Expr[] exprs) {
            this.exprs = exprs;
        }

        @Override
        Object exec(LuaInterp in, Scope s) {
            return new Returned(evalList(in, s, exprs, null, false));
        }
    }

    static final class Break extends Stat {
        @Override
        Object exec(LuaInterp in, Scope s) {
            return BREAK;
        }
    }
}
