// AUDIT RUNNER (A03): runs every @kotlin.test.Test method in the given classes via reflection.
package audit

fun main(args: Array<String>) {
    var pass = 0; var fail = 0
    for (cn in args) {
        val cls = Class.forName(cn)
        for (m in cls.declaredMethods.sortedBy { it.name }) {
            if (m.getAnnotation(kotlin.test.Test::class.java) == null) continue
            val inst = cls.getDeclaredConstructor().newInstance()
            try { m.invoke(inst); pass++; println("PASS $cn.${m.name}") }
            catch (e: java.lang.reflect.InvocationTargetException) { fail++; println("FAIL $cn.${m.name}: ${e.targetException}") }
        }
    }
    println("TOTAL pass=$pass fail=$fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
