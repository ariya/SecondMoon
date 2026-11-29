package secondmoon;

import java.io.PrintWriter;

/**
 * The Lua REPL. As in Lua 5.3, input that reads as an expression has its
 * values printed, so `1 + 1` shows 2; anything else runs as statements.
 * Locals end with their input, also as in Lua.
 */
public final class LuaRepl extends Repl {
    public static final String PROMPT = "> ";

    private final LuaInterp interp;
    private final StringBuilder pending = new StringBuilder();

    public LuaRepl(Env globals, PrintWriter out) {
        super(out);
        this.interp = new LuaInterp(globals, out);
    }

    @Override
    public String prompt() {
        return PROMPT;
    }

    @Override
    public boolean feed(String line) {
        pending.append(line).append('\n');
        String src = pending.toString();
        LuaNodes.Block chunk;
        try {
            chunk = parse(src);
        } catch (LuaIncomplete e) {
            return false;
        } catch (SyntaxError e) {
            pending.setLength(0);
            report(e);
            return true;
        }
        pending.setLength(0);
        try {
            Object signal = chunk.exec(interp, null);
            if (signal instanceof LuaNodes.Returned) {
                Object[] values = ((LuaNodes.Returned) signal).values;
                if (values.length > 0) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < values.length; i++) {
                        if (i > 0) {
                            sb.append('\t');
                        }
                        sb.append(LuaInterp.tostring(values[i]));
                    }
                    out.println(sb);
                }
            }
        } catch (RuntimeException | StackOverflowError e) {
            report(e);
        }
        out.flush();
        return true;
    }

    /**
     * First as `return src`, so an expression shows its value; otherwise as
     * statements. Input that cannot start a statement, such as `6 // 1`, gets
     * the error from reading it as an expression, which points at the real
     * mistake rather than at the first token.
     */
    private static LuaNodes.Block parse(String src) {
        try {
            return LuaParser.parse("return " + src, "stdin");
        } catch (SyntaxError e) {
            if (!(e instanceof LuaIncomplete) && !startsStatement(src)) {
                throw e;
            }
            return LuaParser.parse(src, "stdin");
        }
    }

    private static boolean startsStatement(String src) {
        String kind;
        try {
            kind = new LuaLexer(src).next().kind;
        } catch (SyntaxError e) {
            return true;
        }
        switch (kind) {
            case "name": case "(": case ";": case "if": case "while": case "do": case "for":
            case "repeat": case "function": case "local": case "return": case "break": case "<eof>":
                return true;
            default:
                return false;
        }
    }

    private void report(Throwable e) {
        out.println(interp.describe(e));
        out.flush();
    }
}
