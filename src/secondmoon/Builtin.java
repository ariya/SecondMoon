package secondmoon;

/** A function implemented in Java, such as motor.set_power. */
public abstract class Builtin implements Fn {
    private final String name;

    protected Builtin(String name) {
        this.name = name;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public boolean named() {
        return true;
    }

    protected void checkArity(Object[] args, int min, int max) {
        if (args.length < min || (max >= 0 && args.length > max)) {
            String expected = min == max ? String.valueOf(min) : max < 0 ? "at least " + min : min + " to " + max;
            throw new ScriptError(name + " expects " + expected + (expected.equals("1") ? " argument" : " arguments")
                    + ", got " + args.length);
        }
    }
}
