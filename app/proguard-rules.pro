# ============================================================
# 浮屿 R8 混淆规则（release 构建）
# ============================================================

# --- Xposed 入口：java_init.list 按全限定类名反射实例化，类名不可混淆 ---
-keep class com.vivo.islandlyric.HookEntry { *; }

# --- libxposed API 实现链（框架侧反射回调） ---
-keep class * extends io.github.libxposed.api.XposedModule { *; }

# --- 保留行号映射的压缩形式，崩溃栈仍可经 mapping.txt 还原 ---
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- 注解/签名/内部类信息（Compose 与 libxposed 依赖） ---
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# --- 混淆字典：类/方法名替换为无意义字符，增强阅读干扰 ---
-obfuscationdictionary proguard-dict.txt
-classobfuscationdictionary proguard-dict.txt
-packageobfuscationdictionary proguard-dict.txt

# --- 移除全部日志调用（防泄漏运行细节） ---
-assumenosideeffects class com.highcapable.yukihookapi.hook.log.YLog {
    public <methods>;
}
-dontwarn com.highcapable.yukihookapi.**

# --- libxposed compileOnly，运行期由宿主提供 ---
-dontwarn io.github.libxposed.**
