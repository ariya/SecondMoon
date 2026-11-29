package secondmoon;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Splits Lua source into tokens. */
final class LuaLexer {
    static final class Token {
        /** "name", "number", "string", "<eof>", or the keyword or symbol itself, such as "end" or "==". */
        final String kind;
        final String text;
        final Object value;
        final int line;

        Token(String kind, String text, Object value, int line) {
            this.kind = kind;
            this.text = text;
            this.value = value;
            this.line = line;
        }
    }

    private static final Set<String> KEYWORDS = new HashSet<String>(Arrays.asList(
            "and", "break", "do", "else", "elseif", "end", "false", "for", "function", "if", "in",
            "local", "nil", "not", "or", "repeat", "return", "then", "true", "until", "while"));

    private static final String[] SYMBOLS = {
        "...", "..", "==", "~=", "<=", ">=",
        "+", "-", "*", "/", "%", "^", "#", "<", ">", "=", "(", ")", "{", "}", "[", "]", ";", ":", ",", "."
    };

    private final String src;
    private int pos;
    private int line = 1;

    LuaLexer(String src) {
        this.src = src;
    }

    Token next() {
        skipSpaceAndComments();
        if (pos >= src.length()) {
            return new Token("<eof>", "<eof>", null, line);
        }
        char c = src.charAt(pos);
        if (Character.isLetter(c) || c == '_') {
            int start = pos;
            while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
                pos++;
            }
            String word = src.substring(start, pos);
            return new Token(KEYWORDS.contains(word) ? word : "name", word, word, line);
        }
        if (isDigit(c) || (c == '.' && pos + 1 < src.length() && isDigit(src.charAt(pos + 1)))) {
            return number();
        }
        if (c == '"' || c == '\'') {
            return shortString(c);
        }
        if (c == '[') {
            int level = longBracketLevel();
            if (level >= 0) {
                int startLine = line;
                String text = longString(level, "string");
                return new Token("string", text, text, startLine);
            }
        }
        for (String symbol : SYMBOLS) {
            if (src.startsWith(symbol, pos)) {
                pos += symbol.length();
                return new Token(symbol, symbol, null, line);
            }
        }
        throw error("unexpected symbol near '" + c + "'");
    }

    private SyntaxError error(String message) {
        return new SyntaxError("stdin:" + line + ": " + message);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private void skipSpaceAndComments() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '\n') {
                line++;
                pos++;
            } else if (Character.isWhitespace(c)) {
                pos++;
            } else if (src.startsWith("--", pos)) {
                pos += 2;
                int level = pos < src.length() && src.charAt(pos) == '[' ? longBracketLevel() : -1;
                if (level >= 0) {
                    longString(level, "comment");
                } else {
                    while (pos < src.length() && src.charAt(pos) != '\n') {
                        pos++;
                    }
                }
            } else {
                return;
            }
        }
    }

    /** At "[", "[=", "[==" ...: the number of "=" when a long bracket opens here, or -1. */
    private int longBracketLevel() {
        int p = pos + 1;
        while (p < src.length() && src.charAt(p) == '=') {
            p++;
        }
        return p < src.length() && src.charAt(p) == '[' ? p - pos - 1 : -1;
    }

    /** [[...]] or [==[...]==]. Running out of input means more lines are coming. */
    private String longString(int level, String what) {
        pos += level + 2;
        if (pos < src.length() && src.charAt(pos) == '\r') {
            pos++;
        }
        if (pos < src.length() && src.charAt(pos) == '\n') {
            line++;
            pos++;
        }
        StringBuilder close = new StringBuilder("]");
        for (int i = 0; i < level; i++) {
            close.append('=');
        }
        close.append(']');
        int end = src.indexOf(close.toString(), pos);
        if (end < 0) {
            throw new LuaIncomplete("stdin:" + line + ": unfinished long " + what + " near <eof>");
        }
        String text = src.substring(pos, end);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        pos = end + close.length();
        return text;
    }

    private Token number() {
        int start = pos;
        double value;
        if (src.startsWith("0x", pos) || src.startsWith("0X", pos)) {
            pos += 2;
            int digits = pos;
            while (pos < src.length() && Character.digit(src.charAt(pos), 16) >= 0) {
                pos++;
            }
            if (pos == digits) {
                throw error("malformed number near '" + src.substring(start, pos) + "'");
            }
            value = (double) Long.parseLong(src.substring(digits, pos), 16);
        } else {
            while (pos < src.length() && (isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                pos++;
            }
            if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                pos++;
                if (pos < src.length() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                while (pos < src.length() && isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            try {
                value = Double.parseDouble(src.substring(start, pos));
            } catch (NumberFormatException e) {
                throw error("malformed number near '" + src.substring(start, pos) + "'");
            }
        }
        if (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
            while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
                pos++;
            }
            throw error("malformed number near '" + src.substring(start, pos) + "'");
        }
        return new Token("number", src.substring(start, pos), value, line);
    }

    private Token shortString(char quote) {
        int start = pos;
        pos++;
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= src.length() || src.charAt(pos) == '\n') {
                throw error("unfinished string near '" + src.substring(start, pos) + "'");
            }
            char c = src.charAt(pos++);
            if (c == quote) {
                break;
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= src.length()) {
                throw error("unfinished string near '" + src.substring(start, pos) + "'");
            }
            char e = src.charAt(pos++);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 't': sb.append('\t'); break;
                case 'r': sb.append('\r'); break;
                case 'a': sb.append('\u0007'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'v': sb.append('\u000b'); break;
                case '\\': sb.append('\\'); break;
                case '"': sb.append('"'); break;
                case '\'': sb.append('\''); break;
                case '\n': sb.append('\n'); line++; break;
                case 'x': {
                    int end = Math.min(pos + 2, src.length());
                    try {
                        sb.append((char) Integer.parseInt(src.substring(pos, end), 16));
                    } catch (NumberFormatException ex) {
                        throw error("hexadecimal digit expected near '" + src.substring(start, end) + "'");
                    }
                    pos = end;
                    break;
                }
                default:
                    if (isDigit(e)) {
                        int value = e - '0';
                        for (int i = 0; i < 2 && pos < src.length() && isDigit(src.charAt(pos)); i++) {
                            value = value * 10 + (src.charAt(pos++) - '0');
                        }
                        if (value > 255) {
                            throw error("decimal escape too large near '" + src.substring(start, pos) + "'");
                        }
                        sb.append((char) value);
                    } else {
                        throw error("invalid escape sequence '\\" + e + "'");
                    }
            }
        }
        String text = sb.toString();
        return new Token("string", src.substring(start, pos), text, line);
    }
}
