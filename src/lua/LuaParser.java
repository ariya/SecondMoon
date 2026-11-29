package secondmoon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses Lua source into LuaNodes. Each name is resolved here to a local
 * variable or a global, so evaluation needs no name lookups for locals.
 */
final class LuaParser {
    /** The left and right priority of each binary operator, as in Lua 5.1. */
    private static final Map<String, int[]> BINARY = new HashMap<String, int[]>();
    private static final int UNARY_PRIORITY = 8;

    static {
        BINARY.put("or", new int[] {1, 1});
        BINARY.put("and", new int[] {2, 2});
        for (String op : new String[] {"<", ">", "<=", ">=", "~=", "=="}) {
            BINARY.put(op, new int[] {3, 3});
        }
        BINARY.put("..", new int[] {5, 4});
        BINARY.put("+", new int[] {6, 6});
        BINARY.put("-", new int[] {6, 6});
        BINARY.put("*", new int[] {7, 7});
        BINARY.put("/", new int[] {7, 7});
        BINARY.put("%", new int[] {7, 7});
        BINARY.put("^", new int[] {10, 9});
    }

    /** The locals in scope in one function, innermost block last. */
    private static final class FunctionState {
        final FunctionState parent;
        final List<Map<String, LuaNodes.LocalVar>> blocks = new ArrayList<Map<String, LuaNodes.LocalVar>>();
        int loops;

        FunctionState(FunctionState parent) {
            this.parent = parent;
        }
    }

    private final LuaLexer lexer;
    /** Names the chunk in error messages, such as "stdin" for the REPL. */
    private final String chunk;
    private LuaLexer.Token tok;
    private LuaLexer.Token ahead;
    private FunctionState fs = new FunctionState(null);

    private LuaParser(String src, String chunk) {
        this.chunk = chunk;
        lexer = new LuaLexer(src);
        tok = lexer.next();
    }

    /** A whole chunk. Throws LuaIncomplete when the source ends too early. */
    static LuaNodes.Block parse(String src, String chunk) {
        LuaParser p = new LuaParser(src, chunk);
        p.openBlock();
        LuaNodes.Block block = p.statements();
        p.closeBlock();
        if (!p.tok.kind.equals("<eof>")) {
            throw p.error("'<eof>' expected near " + p.near());
        }
        return block;
    }

    // ---- Tokens ----

    private void next() {
        if (ahead != null) {
            tok = ahead;
            ahead = null;
        } else {
            tok = lexer.next();
        }
    }

    private LuaLexer.Token peek() {
        if (ahead == null) {
            ahead = lexer.next();
        }
        return ahead;
    }

    private boolean check(String kind) {
        return tok.kind.equals(kind);
    }

    private boolean accept(String kind) {
        if (check(kind)) {
            next();
            return true;
        }
        return false;
    }

    private void expect(String kind) {
        if (!accept(kind)) {
            throw error("'" + kind + "' expected near " + near());
        }
    }

    /** Expects the token that closes what opened at line, such as the end of a function. */
    private void expectClosing(String kind, String opener, int line) {
        if (accept(kind)) {
            return;
        }
        if (line == tok.line) {
            throw error("'" + kind + "' expected near " + near());
        }
        throw error("'" + kind + "' expected (to close '" + opener + "' at line " + line + ") near " + near());
    }

    private String expectName() {
        if (!check("name")) {
            throw error("<name> expected near " + near());
        }
        String name = tok.text;
        next();
        return name;
    }

    private String near() {
        return tok.kind.equals("<eof>") ? "<eof>" : "'" + tok.text + "'";
    }

    /** At the end of the input, the REPL waits for more lines instead of reporting the error. */
    private SyntaxError error(String message) {
        String full = "stdin:" + tok.line + ": " + message;
        return tok.kind.equals("<eof>") ? new LuaIncomplete(full) : new SyntaxError(full);
    }

    // ---- Scopes ----

    private void openBlock() {
        fs.blocks.add(new HashMap<String, LuaNodes.LocalVar>());
    }

    private void closeBlock() {
        fs.blocks.remove(fs.blocks.size() - 1);
    }

    private LuaNodes.LocalVar declare(String name) {
        LuaNodes.LocalVar var = new LuaNodes.LocalVar(name);
        fs.blocks.get(fs.blocks.size() - 1).put(name, var);
        return var;
    }

    private LuaNodes.Name resolve(String name) {
        for (FunctionState f = fs; f != null; f = f.parent) {
            for (int i = f.blocks.size() - 1; i >= 0; i--) {
                LuaNodes.LocalVar var = f.blocks.get(i).get(name);
                if (var != null) {
                    return new LuaNodes.Name(name, var);
                }
            }
        }
        return new LuaNodes.Name(name, null);
    }

    // ---- Statements ----

    private boolean blockFollows() {
        return check("else") || check("elseif") || check("end") || check("until") || check("<eof>");
    }

    /** The statements of the current block, up to a closing keyword. */
    private LuaNodes.Block statements() {
        List<LuaNodes.Stat> stats = new ArrayList<LuaNodes.Stat>();
        while (!blockFollows()) {
            String where = chunk + ":" + tok.line + ": ";
            if (check("return")) {
                next();
                LuaNodes.Expr[] exprs = blockFollows() || check(";") ? new LuaNodes.Expr[0] : exprList();
                accept(";");
                LuaNodes.Stat ret = new LuaNodes.Return(exprs);
                ret.where = where;
                stats.add(ret);
                if (!blockFollows()) {
                    throw error("'end' expected near " + near());
                }
                break;
            }
            LuaNodes.Stat stat = statement();
            if (stat != null) {
                stat.where = where;
                stats.add(stat);
            }
        }
        return new LuaNodes.Block(stats);
    }

    private LuaNodes.Block block() {
        openBlock();
        LuaNodes.Block block = statements();
        closeBlock();
        return block;
    }

    private LuaNodes.Stat statement() {
        int line = tok.line;
        switch (tok.kind) {
            case ";":
                next();
                return null;
            case "if":
                return ifStatement(line);
            case "while": {
                next();
                LuaNodes.Expr cond = expr();
                expect("do");
                LuaNodes.Block body = loopBody();
                expectClosing("end", "while", line);
                return new LuaNodes.While(cond, body);
            }
            case "do": {
                next();
                LuaNodes.Block body = block();
                expectClosing("end", "do", line);
                return new LuaNodes.Do(body);
            }
            case "for":
                return forStatement(line);
            case "repeat": {
                next();
                fs.loops++;
                openBlock();
                LuaNodes.Block body = statements();
                expectClosing("until", "repeat", line);
                LuaNodes.Expr cond = expr(); // sees the body's locals
                closeBlock();
                fs.loops--;
                return new LuaNodes.Repeat(body, cond);
            }
            case "function":
                return functionStatement(line);
            case "local":
                next();
                if (accept("function")) {
                    String name = expectName();
                    LuaNodes.LocalVar var = declare(name);
                    return new LuaNodes.LocalFunction(var, functionBody(name, false, line));
                }
                return localStatement();
            case "break":
                if (fs.loops == 0) {
                    throw error("no loop to break near " + near());
                }
                next();
                return new LuaNodes.Break();
            default:
                return expressionStatement();
        }
    }

    private LuaNodes.Block loopBody() {
        fs.loops++;
        LuaNodes.Block body = block();
        fs.loops--;
        return body;
    }

    private LuaNodes.Stat ifStatement(int line) {
        List<LuaNodes.Expr> conds = new ArrayList<LuaNodes.Expr>();
        List<LuaNodes.Block> blocks = new ArrayList<LuaNodes.Block>();
        next();
        conds.add(expr());
        expect("then");
        blocks.add(block());
        LuaNodes.Block orElse = null;
        while (true) {
            if (accept("elseif")) {
                conds.add(expr());
                expect("then");
                blocks.add(block());
            } else if (accept("else")) {
                orElse = block();
                expectClosing("end", "if", line);
                break;
            } else {
                expectClosing("end", "if", line);
                break;
            }
        }
        return new LuaNodes.If(conds, blocks, orElse);
    }

    private LuaNodes.Stat forStatement(int line) {
        next();
        String first = expectName();
        if (accept("=")) {
            LuaNodes.Expr start = expr();
            expect(",");
            LuaNodes.Expr limit = expr();
            LuaNodes.Expr step = accept(",") ? expr() : null;
            expect("do");
            openBlock();
            LuaNodes.LocalVar var = declare(first);
            LuaNodes.Block body = loopBody();
            closeBlock();
            expectClosing("end", "for", line);
            return new LuaNodes.NumericFor(var, start, limit, step, body);
        }
        List<String> names = new ArrayList<String>();
        names.add(first);
        while (accept(",")) {
            names.add(expectName());
        }
        expect("in");
        LuaNodes.Expr[] exprs = exprList();
        expect("do");
        openBlock();
        List<LuaNodes.LocalVar> vars = new ArrayList<LuaNodes.LocalVar>();
        for (String name : names) {
            vars.add(declare(name));
        }
        LuaNodes.Block body = loopBody();
        closeBlock();
        expectClosing("end", "for", line);
        return new LuaNodes.GenericFor(vars, exprs, body);
    }

    /** function a.b.c:m(...) is an assignment of a function to a.b.c.m, with self as the first parameter of a method. */
    private LuaNodes.Stat functionStatement(int line) {
        next();
        String first = expectName();
        StringBuilder fullName = new StringBuilder(first);
        LuaNodes.Expr target = resolve(first);
        boolean method = false;
        while (check(".") || check(":")) {
            method = check(":");
            next();
            String key = expectName();
            fullName.append(method ? ':' : '.').append(key);
            target = new LuaNodes.Index(target, new LuaNodes.Const(key));
            if (method) {
                break;
            }
        }
        LuaNodes.FuncBody body = functionBody(fullName.toString(), method, line);
        return new LuaNodes.Assign(new LuaNodes.Expr[] {target}, new LuaNodes.Expr[] {new LuaNodes.Function(body)});
    }

    private LuaNodes.Stat localStatement() {
        List<String> names = new ArrayList<String>();
        do {
            names.add(expectName());
        } while (accept(","));
        LuaNodes.Expr[] exprs = accept("=") ? exprList() : new LuaNodes.Expr[0];
        // Declared after the values, so `local x = x` reads the outer x.
        List<LuaNodes.LocalVar> vars = new ArrayList<LuaNodes.LocalVar>();
        for (String name : names) {
            vars.add(declare(name));
        }
        return new LuaNodes.Local(vars, exprs);
    }

    private LuaNodes.Stat expressionStatement() {
        LuaNodes.Expr e = suffixedExpr();
        if (check("=") || check(",")) {
            List<LuaNodes.Expr> targets = new ArrayList<LuaNodes.Expr>();
            targets.add(assignable(e));
            while (accept(",")) {
                targets.add(assignable(suffixedExpr()));
            }
            expect("=");
            return new LuaNodes.Assign(targets.toArray(new LuaNodes.Expr[0]), exprList());
        }
        if (!(e instanceof LuaNodes.Call || e instanceof LuaNodes.MethodCall)) {
            throw error("syntax error near " + near());
        }
        return new LuaNodes.CallStat(e);
    }

    private LuaNodes.Expr assignable(LuaNodes.Expr e) {
        if (!(e instanceof LuaNodes.Name || e instanceof LuaNodes.Index)) {
            throw error("syntax error near " + near());
        }
        return e;
    }

    // ---- Expressions ----

    private LuaNodes.Expr[] exprList() {
        List<LuaNodes.Expr> exprs = new ArrayList<LuaNodes.Expr>();
        exprs.add(expr());
        while (accept(",")) {
            exprs.add(expr());
        }
        return exprs.toArray(new LuaNodes.Expr[0]);
    }

    private LuaNodes.Expr expr() {
        return subexpr(0);
    }

    private LuaNodes.Expr subexpr(int limit) {
        LuaNodes.Expr left;
        if (check("not") || check("-") || check("#")) {
            String op = tok.kind;
            next();
            LuaNodes.Expr operand = subexpr(UNARY_PRIORITY);
            if (op.equals("-") && operand instanceof LuaNodes.Const && ((LuaNodes.Const) operand).value instanceof Double) {
                left = new LuaNodes.Const(-(Double) ((LuaNodes.Const) operand).value);
            } else {
                left = new LuaNodes.Unary(op, operand);
            }
        } else {
            left = simpleExpr();
        }
        while (true) {
            int[] priority = BINARY.get(tok.kind);
            if (priority == null || priority[0] <= limit) {
                return left;
            }
            String op = tok.kind;
            next();
            LuaNodes.Expr right = subexpr(priority[1]);
            if (op.equals("and")) {
                left = new LuaNodes.And(left, right);
            } else if (op.equals("or")) {
                left = new LuaNodes.Or(left, right);
            } else {
                left = new LuaNodes.Binary(op, left, right);
            }
        }
    }

    private LuaNodes.Expr simpleExpr() {
        int line = tok.line;
        switch (tok.kind) {
            case "number":
            case "string": {
                Object value = tok.value;
                next();
                return new LuaNodes.Const(value);
            }
            case "nil":
                next();
                return new LuaNodes.Const(null);
            case "true":
                next();
                return new LuaNodes.Const(Boolean.TRUE);
            case "false":
                next();
                return new LuaNodes.Const(Boolean.FALSE);
            case "...":
                throw error("varargs (...) are not supported");
            case "{":
                return table();
            case "function":
                next();
                return new LuaNodes.Function(functionBody(null, false, line));
            default:
                return suffixedExpr();
        }
    }

    private LuaNodes.Expr primaryExpr() {
        if (check("name")) {
            String name = tok.text;
            next();
            return resolve(name);
        }
        if (check("(")) {
            int line = tok.line;
            next();
            LuaNodes.Expr e = expr();
            expectClosing(")", "(", line);
            return new LuaNodes.Paren(e);
        }
        throw error("unexpected symbol near " + near());
    }

    private LuaNodes.Expr suffixedExpr() {
        LuaNodes.Expr e = primaryExpr();
        while (true) {
            if (accept(".")) {
                e = new LuaNodes.Index(e, new LuaNodes.Const(expectName()));
            } else if (check("[")) {
                int line = tok.line;
                next();
                LuaNodes.Expr key = expr();
                expectClosing("]", "[", line);
                e = new LuaNodes.Index(e, key);
            } else if (accept(":")) {
                String name = expectName();
                e = new LuaNodes.MethodCall(e, name, args());
            } else if (check("(") || check("string") || check("{")) {
                e = new LuaNodes.Call(e, args());
            } else {
                return e;
            }
        }
    }

    /** f(a, b), f"text" or f{table}. */
    private LuaNodes.Expr[] args() {
        if (check("string")) {
            Object value = tok.value;
            next();
            return new LuaNodes.Expr[] {new LuaNodes.Const(value)};
        }
        if (check("{")) {
            return new LuaNodes.Expr[] {table()};
        }
        int line = tok.line;
        expect("(");
        if (accept(")")) {
            return new LuaNodes.Expr[0];
        }
        LuaNodes.Expr[] exprs = exprList();
        expectClosing(")", "(", line);
        return exprs;
    }

    private LuaNodes.Expr table() {
        int line = tok.line;
        expect("{");
        List<LuaNodes.Expr> keys = new ArrayList<LuaNodes.Expr>();
        List<LuaNodes.Expr> values = new ArrayList<LuaNodes.Expr>();
        while (!check("}")) {
            if (check("[")) {
                next();
                keys.add(expr());
                expect("]");
                expect("=");
                values.add(expr());
            } else if (check("name") && peek().kind.equals("=")) {
                keys.add(new LuaNodes.Const(tok.text));
                next();
                next();
                values.add(expr());
            } else {
                keys.add(null);
                values.add(expr());
            }
            if (!accept(",") && !accept(";")) {
                break;
            }
        }
        expectClosing("}", "{", line);
        return new LuaNodes.Table(keys.toArray(new LuaNodes.Expr[0]), values.toArray(new LuaNodes.Expr[0]));
    }

    private LuaNodes.FuncBody functionBody(String name, boolean method, int line) {
        FunctionState outer = fs;
        fs = new FunctionState(outer);
        openBlock();
        List<LuaNodes.LocalVar> params = new ArrayList<LuaNodes.LocalVar>();
        if (method) {
            params.add(declare("self"));
        }
        expect("(");
        if (!check(")")) {
            do {
                if (check("...")) {
                    throw error("varargs (...) are not supported");
                }
                params.add(declare(expectName()));
            } while (accept(","));
        }
        expect(")");
        LuaNodes.Block body = statements();
        expectClosing("end", "function", line);
        closeBlock();
        fs = outer;
        return new LuaNodes.FuncBody(name, params, body);
    }
}
