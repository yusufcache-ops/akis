# Akış R8 kuralları
# Ayarlar enum adlarıyla saklanıyor: adlar değişmesin
-keep enum com.lexi.akis.** { *; }
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*
-renamesourcefileattribute SourceFile

# WebRTC: yerel kod (JNI) sınıflara adlarıyla erişir
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**
-keep class org.jni_zero.** { *; }
-dontwarn org.jni_zero.**
