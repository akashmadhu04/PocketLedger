# Keep readable class/method names for exact crash traces in CrashReportActivity
-dontobfuscate

# Keep Room database, generated _Impl, entities & DAOs
-keep class com.pocketledger.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep ViewModels & explicit Application constructors against R8 class-merging
-keep public class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keep class com.pocketledger.app.ui.viewmodel.PocketLedgerViewModel {
    public <init>(android.app.Application);
}

# Keep WorkManager workers & notification receiver
-keep class com.pocketledger.app.workers.** { *; }
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Widget provider & DataStore
-keep class com.pocketledger.app.widget.** { *; }
-keep class com.pocketledger.app.PocketLedgerApp { *; }
-keep class com.pocketledger.app.MainActivity { *; }
-keep class com.pocketledger.app.CrashReportActivity { *; }

# Fix for lifecycle-runtime-compose:2.8.2 consumer ProGuard typo (ProvidableCompositionLocal[])
-keep public class androidx.compose.ui.platform.AndroidCompositionLocals_androidKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalLifecycleOwner();
}
-keep class androidx.lifecycle.compose.LocalLifecycleOwnerKt { *; }
