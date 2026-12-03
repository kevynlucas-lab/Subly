package com.subly.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Double,
    val currency: String = "BRL",
    val cadence: String = "MONTHLY",
    val customDays: Int = 30,
    val nextBillingDate: Long,
    val category: String = "Outros",
    val notes: String = "",
    val logoUri: String? = null,
    val active: Boolean = true
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriptionId: Long,
    val subscriptionName: String,
    val amount: Double,
    val currency: String,
    val paidAt: Long
)
