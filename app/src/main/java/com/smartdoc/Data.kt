package com.smartdoc
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Doc(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val body: String = "", val updated: Long = System.currentTimeMillis())
@Dao interface DocDao {
 @Query("SELECT * FROM Doc ORDER BY updated DESC") fun all(): Flow<List<Doc>>
 @Insert suspend fun insert(d: Doc): Long
 @Update suspend fun update(d: Doc)
 @Delete suspend fun delete(d: Doc)
}
@Database(entities = [Doc::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
 abstract fun docs(): DocDao
 companion object {
  @Volatile private var i: Db? = null
  fun get(c: Context) = i ?: synchronized(this) { i ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "docs.db").build().also { i = it } }
 }
}
