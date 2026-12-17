# AGP 9.x repackages classes into the unnamed package by default.
-dontrepackage
-keep class com.example.wear.WearBankingApp { *; }
-keep class com.example.wear.widget.BankWearWidgetService { *; }
-keep class com.example.wear.widget.BankWearWidget { *; }
-keep class com.example.wear.widget.BankWearWidgetEntryPoint { *; }
