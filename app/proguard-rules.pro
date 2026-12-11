# Preservar anotações e assinaturas genéricas usadas pelo Jackson (youtubedl-android)
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Manter classes do yt-dlp / FFmpeg e dependências internas (Jackson + Commons)
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-keep class org.apache.commons.** { *; }
-dontwarn org.apache.commons.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Manter modelos do app
-keep class com.sam.baixaki.model.** { *; }
