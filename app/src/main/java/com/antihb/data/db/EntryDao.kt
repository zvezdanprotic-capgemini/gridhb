package com.antihb.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT * FROM consumption") fun observeConsumption(): Flow<List<ConsumptionEntity>>
    @Query("SELECT * FROM heartburn") fun observeHeartburn(): Flow<List<HeartburnEntity>>
    @Query("SELECT * FROM consumption") suspend fun consumption(): List<ConsumptionEntity>
    @Query("SELECT * FROM heartburn") suspend fun heartburn(): List<HeartburnEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(entry: ConsumptionEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(entry: HeartburnEntity)
    @Query("DELETE FROM consumption WHERE id = :id") suspend fun deleteConsumption(id: Long)
    @Query("DELETE FROM heartburn WHERE id = :id") suspend fun deleteHeartburn(id: Long)
    @Query("DELETE FROM consumption") suspend fun clearConsumption()
    @Query("DELETE FROM heartburn") suspend fun clearHeartburn()
}
