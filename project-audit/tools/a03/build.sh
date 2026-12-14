#!/bin/sh
# A03: compile :core main + tests with the Kotlin 2.1.0 compiler found in the local Gradle cache
# (no network), then run the repo's own tests through a reflection runner. Output -> out/.
set -e
R=/home/claude/audit-run
C=$HOME/.gradle/caches/modules-2/files-2.1
j() { find "$C/$1" -name "$2" | head -1; }
STD=$(j org.jetbrains.kotlin/kotlin-stdlib/2.1.0 'kotlin-stdlib-2.1.0.jar')
COMP=$(j org.jetbrains.kotlin/kotlin-compiler-embeddable/2.1.0 '*.jar')
SCR=$(j org.jetbrains.kotlin/kotlin-script-runtime/2.1.0 '*.jar')
REF=$(j org.jetbrains.kotlin/kotlin-reflect/1.6.10 '*.jar')
TRV=$(j org.jetbrains.intellij.deps/trove4j '*.jar')
DMN=$(j org.jetbrains.kotlin/kotlin-daemon-embeddable/2.1.0 '*.jar')
COR=$(j org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm '*.jar')
ANN=$(j org.jetbrains/annotations/13.0 '*.jar')
PLG=$(j org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/2.1.0 '*.jar')
SJ=$(j org.jetbrains.kotlinx/kotlinx-serialization-json-jvm/1.7.3 '*.jar')
SC=$(j org.jetbrains.kotlinx/kotlinx-serialization-core-jvm/1.7.3 '*.jar')
D=$(dirname "$0"); OUT=$D/out; mkdir -p $OUT
KC="java -Xmx1g -cp $COMP:$STD:$SCR:$REF:$TRV:$DMN:$COR:$ANN org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17"
$KC -module-name core -Xplugin=$PLG -cp $STD:$SJ:$SC -d $OUT/main $R/core/src/main/kotlin/com/vibestocks/core/*.kt
$KC -cp $STD:$SJ:$SC:$OUT/main -Xallow-kotlin-package -module-name core -Xfriend-paths=$OUT/main -d $OUT/test $D/KotlinTestShim.kt $D/TestRunner.kt $R/core/src/test/kotlin/com/vibestocks/core/*.kt
echo "CP=$STD:$SJ:$SC:$OUT/main:$OUT/test" > $OUT/cp.env
. $OUT/cp.env
java -cp $CP audit.TestRunnerKt com.vibestocks.core.MetricsTest com.vibestocks.core.CrashTestTest com.vibestocks.core.SavingsPlanTest com.vibestocks.core.YahooParserTest
