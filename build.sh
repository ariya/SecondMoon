#!/usr/bin/env bash
# Builds build/SecondMoon.java, runs the tests, and checks that the
# single file compiles (against stand-ins for the FTC SDK classes).
set -euo pipefail
cd "$(dirname "$0")"

if command -v javac >/dev/null 2>&1; then
    JAVAC=(javac)
else
    JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
# Java 8 language level, the most OnBot Java can be assumed to accept.
JAVAC+=(-source 8 -target 8 -Xlint:-options -encoding UTF-8)

python3 tools/amalgamate.py build/SecondMoon.java

rm -rf build/classes build/check build/runtime-check
# The FTC stand-ins let src/ftc modules compile and be tested off the robot.
STUBS=$(find test/ftc-stubs -name '*.java')
"${JAVAC[@]}" -d build/classes $STUBS src/secondmoon/*.java src/lua/*.java src/ftc/*.java build/gen/*.java test/secondmoon/*.java
# The runtime and the modules must not depend on a language, so each language can reuse them.
"${JAVAC[@]}" -d build/runtime-check $STUBS src/secondmoon/*.java src/ftc/*.java build/gen/*.java
cp test/secondmoon/robot-simulator.html build/classes/secondmoon/ # the web UI of RobotSimulator
java -cp build/classes secondmoon.LuaTest
java -cp build/classes secondmoon.GamepadTest
java -cp build/classes secondmoon.TelemetryTest
java -cp build/classes secondmoon.SimTelemetryTest
java -cp build/classes secondmoon.MotorTest
java -cp build/classes secondmoon.SimMotorTest
java -cp build/classes secondmoon.SimDrivetrainTest
java -cp build/classes secondmoon.ServoTest
java -cp build/classes secondmoon.BatteryTest
java -cp build/classes secondmoon.SimBatteryTest
java -cp build/classes secondmoon.ImuTest
java -cp build/classes secondmoon.SimImuTest
java -cp build/classes secondmoon.PinpointTest
java -cp build/classes secondmoon.SimPinpointTest
java -cp build/classes secondmoon.SimWebUiTest
java -cp build/classes secondmoon.PublishTest
java -cp build/classes secondmoon.NotebookTest

"${JAVAC[@]}" -d build/check $STUBS build/SecondMoon.java
echo "build/SecondMoon.java compiles."
