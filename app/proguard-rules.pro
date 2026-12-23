# Ktor looks up fields by name, and refers to JVM classes that Android lacks.
-keep class io.ktor.** { *; }
-dontwarn java.lang.management.**
-dontwarn org.slf4j.impl.**
-dontwarn com.typesafe.config.**
-dontwarn org.fusesource.jansi.**
