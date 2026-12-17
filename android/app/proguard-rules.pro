# kotlinx.serialization keeps its generated serializers via its own consumer rules.
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
