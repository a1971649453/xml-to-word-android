# Keep Apache POI POIFS / Ole10Native / HPSF classes used for OLE package creation
-keep class org.apache.poi.poifs.** { *; }
-keep class org.apache.poi.hpsf.** { *; }
-keep class org.apache.poi.util.** { *; }
-keep class org.apache.logging.log4j.** { *; }

# Suppress missing desktop/optional references inside POI & dependencies
-dontwarn org.apache.poi.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.apache.commons.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.xml.**
-dontwarn java.lang.management.**
-dontwarn java.naming.**
-dontwarn java.beans.**
-dontwarn com.zaxxer.sparsebits.**
