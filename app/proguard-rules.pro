# WorkManager instantiates workers reflectively; keep their constructors.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
