package secondmoon;

import org.firstinspires.ftc.robotcore.external.Telemetry;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/** Checks the telemetry functions against a recording Telemetry. Run: java -cp build/classes secondmoon.TelemetryTest */
public final class TelemetryTest {
    private static int failures;
    private static int count;

    /** Records what render() adds, like one Driver Hub frame. */
    static final class RecordingTelemetry implements Telemetry {
        final List<String> lines = new ArrayList<String>();

        @Override
        public Item addData(String caption, Object value) {
            lines.add(caption + ": " + value);
            return null;
        }

        @Override
        public Line addLine(String lineCaption) {
            lines.add(lineCaption);
            return null;
        }

        @Override
        public boolean update() {
            return true;
        }
    }

    private final TelemetryModule module = new TelemetryModule();
    private final StringWriter buffer = new StringWriter();
    private final Repl repl;

    private TelemetryTest() {
        Env globals = new Lua().createGlobals();
        module.install(globals);
        repl = new Lua().newRepl(globals, new PrintWriter(buffer));
    }

    private void feed(String expectedResult, String line) {
        buffer.getBuffer().setLength(0);
        repl.feed(line);
        check(expectedResult, buffer.toString().trim(), line);
    }

    /** The lines one redraw of the Driver Hub would show. */
    private void shows(String expected, String label) {
        RecordingTelemetry frame = new RecordingTelemetry();
        module.render(frame);
        StringBuilder sb = new StringBuilder();
        for (String line : frame.lines) {
            sb.append(line).append('|');
        }
        check(expected, sb.toString(), label);
    }

    private static void check(String expected, String actual, String label) {
        count++;
        if (!actual.equals(expected)) {
            failures++;
            System.out.println("FAIL: " + label);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    public static void main(String[] args) {
        TelemetryTest t = new TelemetryTest();
        t.shows("", "nothing added yet");
        t.feed("", "telemetry.add_line(\"Hello\")");
        t.feed("", "telemetry.add_line(string.format(\"power %.2f\", 0.5))");
        t.shows("Hello|power 0.50|", "two lines");
        t.feed("", "telemetry.add_line(3)");
        t.feed("", "telemetry.add_line({mode = \"fast\"})");
        t.shows("Hello|power 0.50|3|{mode = \"fast\"}|", "values shown as print shows them");
        t.feed("", "telemetry.clear()");
        t.feed("", "telemetry.add_line(\"power\", 0.54, \"heading\", 12.3)");
        t.feed("", "telemetry.add_line(\"mode\", \"fast\", {\"a\", \"b\"})");
        t.feed("", "telemetry.add_line()");
        t.feed("", "telemetry.add_line(nil)");
        t.shows("power 0.54 heading 12.3|mode fast {\"a\", \"b\"}||nil|", "several values joined with spaces");
        t.feed("", "telemetry.clear()");
        t.shows("", "after clear");
        t.module.setHeader("status");
        t.shows("", "no status once cleared");
        TelemetryTest fresh = new TelemetryTest();
        fresh.module.setHeader("Second Moon 1.1.22 at http://192.168.43.1:9002 (0 clients)");
        fresh.feed("", "telemetry.add_line(\"Hello\")");
        fresh.shows("Second Moon 1.1.22 at http://192.168.43.1:9002 (0 clients)|Hello|", "the status line first");
        fresh.feed("", "telemetry.clear()");
        fresh.shows("", "clear removes the status line too");
        t.feed("", "for i = 0, 59 do telemetry.add_line(\"line \" .. i) end");
        RecordingTelemetry frame = new RecordingTelemetry();
        t.module.render(frame);
        check("50 line 10 line 59", frame.lines.size() + " " + frame.lines.get(0) + " " + frame.lines.get(49), "keeps the newest 50 lines");
        t.feed("stdin:1: telemetry.clear expects 0 arguments, got 1", "telemetry.clear(1)");

        System.out.println((count - failures) + "/" + count + " passed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
