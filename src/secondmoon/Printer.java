package secondmoon;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Turns runtime values into text as Lua shows them, so a module's message
 * reads like the rest of the REPL: "expects a power from -1 to 1, got: 2".
 */
public final class Printer {
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private Printer() {
    }

    /** With strings quoted, as in an error message. */
    public static String print(Object x) {
        StringBuilder sb = new StringBuilder();
        write(sb, x, true);
        return sb.toString();
    }

    /** As print in Lua shows it: a string is itself. */
    public static String display(Object x) {
        StringBuilder sb = new StringBuilder();
        write(sb, x, false);
        return sb.toString();
    }

    /** Lists as {1, 2}, maps as {x = 1}, and quoted strings inside both. */
    static void write(StringBuilder sb, Object x, boolean quoted) {
        if (x == null) {
            sb.append("nil");
        } else if (x instanceof Double) {
            sb.append(formatNumber((Double) x));
        } else if (x instanceof String) {
            if (quoted) {
                writeQuoted(sb, (String) x);
            } else {
                sb.append((String) x);
            }
        } else if (x instanceof List) {
            sb.append('{');
            boolean first = true;
            for (Object item : (List<?>) x) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                write(sb, item, true);
            }
            sb.append('}');
        } else if (x instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) x).entrySet()) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                writeKey(sb, e.getKey());
                write(sb, e.getValue(), true);
            }
            sb.append('}');
        } else if (x instanceof Fn) {
            Fn f = (Fn) x;
            sb.append("function: ").append(f.named() ? f.name() : String.format("0x%08x", System.identityHashCode(f)));
        } else if (x instanceof Future) {
            String status = ((Future) x).status();
            sb.append("future: ").append(status == null ? "done" : status);
        } else {
            sb.append(x);
        }
    }

    /** "x = " for a name, or "[k] = " for any other key. */
    static void writeKey(StringBuilder sb, Object key) {
        if (key instanceof String && IDENTIFIER.matcher((String) key).matches()) {
            sb.append((String) key);
        } else {
            sb.append('[');
            write(sb, key, true);
            sb.append(']');
        }
        sb.append(" = ");
    }

    static void writeQuoted(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\t': sb.append("\\t"); break;
                case '\r': sb.append("\\r"); break;
                default: sb.append(c);
            }
        }
        sb.append('"');
    }

    /** As Lua 5.1 prints numbers (%.14g): 6 rather than 6.0, and 0.1 + 0.2 as 0.3. */
    public static String formatNumber(double d) {
        if (Double.isNaN(d)) {
            return "nan";
        }
        if (Double.isInfinite(d)) {
            return d > 0 ? "inf" : "-inf";
        }
        if (d == Math.rint(d) && Math.abs(d) < 1e14) {
            return (d == 0 && 1 / d < 0) ? "-0" : Long.toString((long) d);
        }
        BigDecimal b = new BigDecimal(d).round(new MathContext(14)).stripTrailingZeros();
        int exponent = b.precision() - b.scale() - 1;
        if (exponent < -4 || exponent >= 14) {
            String digits = b.unscaledValue().abs().toString();
            StringBuilder sb = new StringBuilder();
            if (b.signum() < 0) {
                sb.append('-');
            }
            sb.append(digits.charAt(0));
            if (digits.length() > 1) {
                sb.append('.').append(digits, 1, digits.length());
            }
            sb.append(exponent < 0 ? "e-" : "e+");
            if (Math.abs(exponent) < 10) {
                sb.append('0');
            }
            return sb.append(Math.abs(exponent)).toString();
        }
        return b.toPlainString();
    }
}
