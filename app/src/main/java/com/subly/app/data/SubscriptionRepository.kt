package com.subly.app.data

class SubscriptionRepository(private val dao: SubscriptionDao) {
    val subscriptions = dao.observeAll()
    val payments = dao.observePayments()
    suspend fun save(item: Subscription) {
        if (item.id == 0L) dao.insert(item) else dao.update(item)
    }
    suspend fun delete(item: Subscription) = dao.delete(item)
    suspend fun markPaid(item: Subscription, nextDate: Long) {
        dao.insertPayment(Payment(
            subscriptionId = item.id,
            subscriptionName = item.name,
            amount = item.amount,
            currency = item.currency,
            paidAt = System.currentTimeMillis()
        ))
        dao.update(item.copy(nextBillingDate = nextDate))
    }
    suspend fun replaceAll(subscriptions: List<Subscription>, payments: List<Payment>) {
        dao.clearPayments()
        dao.clearSubscriptions()
        dao.insertAll(subscriptions.map { it.copy(id = 0) })
        dao.insertPayments(payments.map { it.copy(id = 0) })
    }
}
