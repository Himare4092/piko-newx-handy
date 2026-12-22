-dontobfuscate
-dontoptimize
-keepattributes *
-keep class app.pikoja.extension.** {
  *;
}
-dontwarn kotlin.jvm.functions.**
