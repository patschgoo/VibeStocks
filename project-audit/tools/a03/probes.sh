#!/bin/sh
# A03: compile Probes.kt against the core classes built by build.sh and run it.
set -e
D=$(dirname "$0"); . $D/out/cp.env
C=$HOME/.gradle/caches/modules-2/files-2.1
j() { find "$C/$1" -name "$2" | head -1; }
STD=$(j org.jetbrains.kotlin/kotlin-stdlib/2.1.0 'kotlin-stdlib-2.1.0.jar')
COMP=$(j org.jetbrains.kotlin/kotlin-compiler-embeddable/2.1.0 '*.jar')
EXTRA=$(j org.jetbrains.kotlin/kotlin-script-runtime/2.1.0 '*.jar'):$(j org.jetbrains.kotlin/kotlin-reflect/1.6.10 '*.jar'):$(j org.jetbrains.intellij.deps/trove4j '*.jar'):$(j org.jetbrains.kotlin/kotlin-daemon-embeddable/2.1.0 '*.jar'):$(j org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm '*.jar'):$(j org.jetbrains/annotations/13.0 '*.jar')
java -Xmx1g -cp $COMP:$STD:$EXTRA org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -module-name core -Xfriend-paths=$D/out/main -cp $CP -d $D/out/probes $D/Probes.kt
java -cp $CP:$D/out/probes audit.ProbesKt
