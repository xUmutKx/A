-keep class dev.xumutkx.a.RootMain { public static void main(java.lang.String[]); }

-keep class dev.xumutkx.a.hook.Hook { *; }
-keep class dev.xumutkx.a.HookState { *; }
-dontwarn de.robv.android.xposed.**

-keep class org.luckypray.dexkit.** { *; }
-dontwarn org.luckypray.dexkit.**
