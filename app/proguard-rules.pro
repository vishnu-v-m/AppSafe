# Suppress Google Tink / EncryptedSharedPreferences annotation warnings
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy

# Keep SQLCipher Native Methods & Classes
-keep class net.sqlcipher.** { *; }
-keep class net.zetetic.** { *; }

# Keep Room Database Classes, Entities & DAOs
-keep class androidx.room.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep Hilt & Dagger Generated Injectors
-keep class **_GeneratedInjector { *; }
-keep class **_HiltComponents** { *; }
-keepclassmembers class * {
    @javax.inject.Inject <init>(...);
}

# Keep Kotlin Coroutines Internal Names
-keepclassmembers class * extends kotlinx.coroutines.internal.MainDispatcherFactory {
    public <init>();
}
