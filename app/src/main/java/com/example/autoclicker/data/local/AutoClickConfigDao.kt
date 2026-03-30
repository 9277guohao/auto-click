package com.example.autoclicker.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AutoClickConfigDao {

    @Query("SELECT * FROM auto_click_config WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): AutoClickConfigEntity?

    @Query("SELECT * FROM auto_click_config WHERE id = 1 LIMIT 1")
    fun observeSingleConfig(): Flow<AutoClickConfigEntity?>

    @Upsert
    suspend fun upsert(entity: AutoClickConfigEntity)
}

