# Speak Alert Proguard Rules

# --- Room ---
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.Entity
-keep class * extends androidx.room.Dao
-keep class * extends androidx.room.TypeConverter

# --- Gson ---
# Keep model classes used for JSON serialization to prevent field obfuscation
-keep class com.ghostgramlabs.speakalert.data.model.** { *; }
-keep class com.ghostgramlabs.speakalert.domain.models.** { *; }
# Backup JSON: without this R8 renames the keys and drops List<BackupReminder>'s generic
# signature, so Gson reads reminders as maps and every restore fails in release builds.
-keep class com.ghostgramlabs.speakalert.data.backup.ReminderBackupManager$BackupFile { *; }
-keep class com.ghostgramlabs.speakalert.data.backup.ReminderBackupManager$BackupReminder { *; }
-keepattributes Signature
-keepattributes *Annotation*
# Gson's own recommended rules (it bundles them only from 2.11). Keeping all of com.google.gson
# instead stopped R8 from shrinking it at all.
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken

# Compose and Media3 ship their own R8 rules. Keeping whole packages of them here (as earlier
# versions did) left R8 unable to shrink or optimise the app's largest libraries, which Play
# flagged as costing memory and startup time, and kept Media3's unused network artwork loader.

# --- General Android ---
-keepattributes SourceFile,LineNumberTable
-keep public class * extends android.app.Service
-keep public class * extends android.app.Application
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
