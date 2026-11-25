package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TitanDao {
    @Query("SELECT * FROM pilot_profile WHERE id = 1")
    fun observePilotProfile(): Flow<PilotProfileEntity?>

    @Query("SELECT * FROM pilot_profile WHERE id = 1")
    suspend fun getPilotProfileOnce(): PilotProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPilotProfile(profile: PilotProfileEntity)

    @Query("SELECT * FROM mech_instances")
    fun observeMechs(): Flow<List<MechInstanceEntity>>

    @Query("SELECT * FROM mech_instances WHERE id = :id")
    suspend fun getMechById(id: String): MechInstanceEntity?

    @Query("SELECT * FROM mech_instances")
    suspend fun getMechsOnce(): List<MechInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMech(mech: MechInstanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMechs(mechs: List<MechInstanceEntity>)

    @Query("SELECT * FROM owned_modules")
    fun observeOwnedModules(): Flow<List<OwnedModuleEntity>>

    @Query("SELECT * FROM owned_modules")
    suspend fun getOwnedModulesOnce(): List<OwnedModuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnedModule(module: OwnedModuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnedModules(modules: List<OwnedModuleEntity>)

    @Query("SELECT * FROM mission_progress ORDER BY orderIndex ASC")
    fun observeMissionProgress(): Flow<List<MissionProgressEntity>>

    @Query("SELECT * FROM mission_progress ORDER BY orderIndex ASC")
    suspend fun getMissionProgressOnce(): List<MissionProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissionProgress(progress: MissionProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissionProgressList(list: List<MissionProgressEntity>)

    @Query("SELECT * FROM game_settings WHERE id = 1")
    fun observeSettings(): Flow<GameSettingsEntity?>

    @Query("SELECT * FROM game_settings WHERE id = 1")
    suspend fun getSettingsOnce(): GameSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: GameSettingsEntity)
}
