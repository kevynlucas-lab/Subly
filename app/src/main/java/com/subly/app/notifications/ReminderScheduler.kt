package com.subly.app.notifications

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    fun schedule(context: Context, id: Long, name: String, billingDate: Long) {
        val delay = (billingDate - System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("title" to "$name vence em breve", "body" to "Sua cobrança está prevista para os próximos dias."))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("subly-reminder-$id", ExistingWorkPolicy.REPLACE, request)
    }
}
