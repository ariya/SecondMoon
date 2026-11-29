package secondmoon;

/** Anything that can be called: a builtin or a function written in Lua. */
public interface Fn {
    String name();

    /** False for a function with no name of its own, such as function() ... end. */
    boolean named();

    Object invoke(Interp interp, Object[] args);
}
