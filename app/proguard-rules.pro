# Akış R8 kuralları
# Ayarlar enum adlarıyla saklanıyor: adlar değişmesin
-keep enum com.lexi.akis.** { *; }
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*
-renamesourcefileattribute SourceFile
