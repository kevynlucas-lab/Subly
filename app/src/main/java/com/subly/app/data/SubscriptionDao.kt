package com.subly.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY nextBillingDate ASC")
    fun observeAll(): Flow<List<Subscription>>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getById(id: Long): Subscription?

    @Insert
    suspend fun insert(item: Subscription): Long

    @Update
    suspend fun update(item: Subscription)

    @Delete
    suspend fun delete(item: Subscription)

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    fun observePayments(): Flow<List<Payment>>

    @Insert
    suspend fun insertPayment(payment: Payment)

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Query("DELETE FROM subscriptions")
    suspend fun clearSubscriptions()

    @Insert
    suspend fun insertAll(items: List<Subscription>)

    @Insert
    suspend fun insertPayments(items: List<Payment>)
}
