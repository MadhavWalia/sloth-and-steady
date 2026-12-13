# kotlinx.serialization: keep generated serializers for @Serializable classes.
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Glance creates widget tap handlers by reflection (Class.newInstance). Its own rule keeps the class but, in R8 full
# mode, not the constructor, so the widget's Done did nothing in release builds (D61). Keep the no-arg constructor.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
