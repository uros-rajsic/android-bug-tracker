package com.example.bugtracker

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Entity(tableName = "issues")
data class Issue(
 @PrimaryKey val id: String = UUID.randomUUID().toString(),
 val title: String = "", val description: String = "",
 val priority: String = "Medium", val status: String = "Open",
 val createdAt: Long = System.currentTimeMillis(),
 val version: Int = 0, val deleted: Boolean = false,
 val syncState: String = "Pending", val error: String? = null,
 val mutationId: String = UUID.randomUUID().toString(), val revision: Long = 0
)
@Dao
interface IssueDao {
 @Query("SELECT * FROM issues ORDER BY createdAt DESC") fun observe(): Flow<List<Issue>>
 @Query("SELECT * FROM issues WHERE id = :id") suspend fun get(id: String): Issue?
 @Query("SELECT * FROM issues WHERE syncState = 'Pending'") suspend fun pending(): List<Issue>
 @Upsert suspend fun put(issue: Issue)
 @Query("DELETE FROM issues WHERE id = :id") suspend fun remove(id: String)
}
@Database(entities = [Issue::class], version = 1, exportSchema = false)
abstract class TrackerDatabase : RoomDatabase() {
 abstract fun issues(): IssueDao
 companion object {
 @Volatile private var instance: TrackerDatabase? = null
 fun get(context: Context): TrackerDatabase = instance ?: synchronized(this) {
 instance ?: Room.databaseBuilder(context.applicationContext, TrackerDatabase::class.java, "tracker.db").build().also { instance = it }
 }
 }
}
class IssueRepository(val db: TrackerDatabase) {
 val issues = db.issues().observe()
 suspend fun save(issue: Issue) = db.withTransaction {
 val old = db.issues().get(issue.id)
 db.issues().put(issue.copy(mutationId = UUID.randomUUID().toString(), version = old?.version ?: 0, revision = (old?.revision ?: 0) + 1, syncState = "Pending", error = null))
 }
 suspend fun delete(issue: Issue) = save(issue.copy(deleted = true))
}
