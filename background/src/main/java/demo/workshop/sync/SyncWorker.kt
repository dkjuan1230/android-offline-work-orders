package demo.workshop.sync

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

private class RoomStore(private val queue: WorkshopDb.Queue) : DeliveryStore {
    override fun shouldLoseReply(id: String) = queue.pending(id)?.dropFirst

    override fun recordOnce(id: String): Boolean {
        queue.countAttempt(id)
        return queue.record(WorkshopDb.Receipt(id)) != -1L
    }

    override fun acknowledge(id: String) = queue.acknowledge(id)
}

class SyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val id = inputData.getString(KEY) ?: return Result.failure()
        return when (deliver(id, RoomStore(WorkshopDb.open(applicationContext)))) {
            Outcome.DONE -> Result.success()
            Outcome.RETRY -> Result.retry()
        }
    }

    companion object {
        private const val KEY = "orderId"

        fun schedule(context: Context, id: String) {
            val request = OneTimeWorkRequest.Builder(SyncWorker::class.java)
                .setInputData(Data.Builder().putString(KEY, id).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "completion-$id", ExistingWorkPolicy.KEEP, request
            )
        }
    }
}
