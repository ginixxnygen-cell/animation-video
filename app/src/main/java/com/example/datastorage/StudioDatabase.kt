package com.example.datastorage

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.CustomPreset
import com.example.core.EffectLayer
import com.example.core.ProjectState
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val payloadJson: String,
    val thumbnailPath: String?,
    val updatedAt: Long,
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val layersJson: String,
    val createdAt: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT payloadJson FROM projects")
    suspend fun getProjectPayloads(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM projects WHERE thumbnailPath = :path)")
    suspend fun hasThumbnailReference(path: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM projects")
    suspend fun clearAll()
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY createdAt DESC")
    fun observePresets(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [ProjectEntity::class, PresetEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun presetDao(): PresetDao

    companion object {
        @Volatile
        private var instance: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "animation_renderer_studio.db",
                ).build().also { instance = it }
            }
        }
    }
}

class StudioJsonSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val projectAdapter = moshi.adapter(ProjectState::class.java)
    private val layersType = Types.newParameterizedType(List::class.java, EffectLayer::class.java)
    private val layersAdapter = moshi.adapter<List<EffectLayer>>(layersType)

    fun encodeProject(project: ProjectState): String = projectAdapter.toJson(project)

    fun decodeProject(json: String): ProjectState? = runCatching {
        projectAdapter.fromJson(json)
    }.getOrNull()

    fun encodeLayers(layers: List<EffectLayer>): String = layersAdapter.toJson(layers)

    fun decodeLayers(json: String): List<EffectLayer> = runCatching {
        layersAdapter.fromJson(json)
    }.getOrNull().orEmpty()
}

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val presetDao: PresetDao,
    private val serializer: StudioJsonSerializer = StudioJsonSerializer(),
) {
    val projectsFlow: Flow<List<ProjectState>> = projectDao.observeProjects().map { entities ->
        entities.mapNotNull { entity ->
            serializer.decodeProject(entity.payloadJson)
        }
    }

    val presetsFlow: Flow<List<CustomPreset>> = presetDao.observePresets().map { entities ->
        entities.map { entity ->
            CustomPreset(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                layers = serializer.decodeLayers(entity.layersJson),
                createdAt = entity.createdAt,
            )
        }
    }

    suspend fun getProject(id: String): ProjectState? {
        return projectDao.getById(id)?.let { serializer.decodeProject(it.payloadJson) }
    }

    suspend fun hasThumbnailReference(path: String): Boolean {
        return projectDao.hasThumbnailReference(path)
    }

    suspend fun hasVideoReference(uri: String): Boolean {
        return projectDao.getProjectPayloads().any { json ->
            serializer.decodeProject(json)?.videoUri == uri
        }
    }

    suspend fun saveProject(project: ProjectState) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        projectDao.upsert(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                payloadJson = serializer.encodeProject(updated),
                thumbnailPath = updated.thumbnailPath,
                updatedAt = updated.updatedAt,
            ),
        )
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteById(id)
    }

    suspend fun savePreset(preset: CustomPreset) {
        presetDao.upsert(
            PresetEntity(
                id = preset.id,
                name = preset.name,
                description = preset.description,
                layersJson = serializer.encodeLayers(preset.layers),
                createdAt = preset.createdAt,
            ),
        )
    }

    suspend fun deletePreset(id: String) {
        presetDao.deleteById(id)
    }
}
