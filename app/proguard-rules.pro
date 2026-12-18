# AGP 9.x repackages classes into the unnamed package by default.
# This can cause ClassNotFoundException for the Application class.
-dontrepackage
-keep class com.example.BankingApp { *; }

# Keep Glance ActionCallback zero-arg constructors for reflection instantiation
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep LiteRT-LM ToolSet implementations and @Tool methods invoked reflectively
-keep class * implements com.google.ai.edge.litertlm.ToolSet {
    *;
}
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,Signature

# Keep Hilt EntryPoints referenced by Glance widget
-keep class com.example.receiver.BankWidgetEntryPoint { *; }
