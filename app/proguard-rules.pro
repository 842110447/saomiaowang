# OpenCV JNI 层符号不可混淆
-keep class org.opencv.** { *; }
-keepclassmembers class org.opencv.** { native <methods>; }

# PaddleOCR / Paddle Lite（含 JNI 与反射）
-keep class com.baidu.paddle.** { *; }
-keep class com.baidu.paddle.lite.** { *; }
-keep class com.baidu.ocr.** { *; }
-keep class com.baidu.paddle.lite.**$* { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# Kotlin 协程
-dontwarn kotlinx.coroutines.**
