package ph.aniassist.scheduler
import android.app.*
import android.content.Context
import androidx.work.*
import ph.aniassist.ai.*
import ph.aniassist.data.*
import java.io.IOException
import java.time.*
import java.util.concurrent.TimeUnit

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val dao = AppDb.get(applicationContext).dao()
        val stock = dao.stock().filter { it.inStock }.joinToString { it.name }
        for (d in dao.pending()) try {
            val r = ask(applicationContext, Prompts.DIAGNOSE, "Farmer note: ${d.note}. In stock: $stock", compress(d.path))
            dao.save(d.copy(status = "DONE", result = r))
        } catch (e: IOException) { return Result.retry()
        } catch (e: Exception) { dao.save(d.copy(status = "ERROR", result = e.message ?: "Error")) }
        return Result.success()
    }
}
fun sync(c: Context) = WorkManager.getInstance(c).enqueueUniqueWork("sync", ExistingWorkPolicy.APPEND_OR_REPLACE,
    OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())

class ReminderWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val n = applicationContext.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel("farm", "Farm reminders", NotificationManager.IMPORTANCE_HIGH))
        n.notify(id.hashCode(), Notification.Builder(applicationContext, "farm").setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Abono reminder").setContentText(inputData.getString("t")).build())
        return Result.success()
    }
}
fun remind(c: Context, s: FertSchedule) {
    val at = LocalDate.ofEpochDay(s.epochDay).atTime(6, 0).atZone(ZoneId.systemDefault()).toInstant()
    val wait = Duration.between(Instant.now(), at).toMillis()
    if (wait > 0) WorkManager.getInstance(c).enqueue(OneTimeWorkRequestBuilder<ReminderWorker>()
        .setInitialDelay(wait, TimeUnit.MILLISECONDS).setInputData(workDataOf("t" to "${s.product}: ${"%.1f".format(s.kg)} kg")).build())
}
