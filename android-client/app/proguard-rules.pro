# Gson читает DTO через reflection; сохраняются только имена транспортных моделей.
-keep class org.example.delivery.android.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn javax.annotation.**
