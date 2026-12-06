package app.socialpost.android.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_posts")
data class CachedPostEntity(
    @PrimaryKey val id: String,
    val feedTab: String,
    val authorId: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorAvatarPath: String?,
    val authorIsVerified: Boolean,
    val postType: String,
    val title: String?,
    val content: String,
    val hashtagsCsv: String,
    val likeCount: Int,
    val dislikeCount: Int,
    val commentCount: Int,
    val viewCount: Int,
    val publishedAt: String?,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_categories")
data class CachedCategoryEntity(
    @PrimaryKey val id: String,
    val slug: String,
    val name: String,
    val description: String,
    val iconName: String,
    val sortOrder: Int
)

@Dao
interface SocialPostCacheDao {
    @Query("SELECT * FROM cached_posts WHERE feedTab = :tab ORDER BY cachedAtMs ASC")
    fun observeFeedPosts(tab: String): Flow<List<CachedPostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosts(posts: List<CachedPostEntity>)

    @Query("DELETE FROM cached_posts WHERE feedTab = :tab")
    suspend fun clearFeedTab(tab: String)

    @Query("SELECT * FROM cached_categories ORDER BY sortOrder ASC")
    fun observeCategories(): Flow<List<CachedCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CachedCategoryEntity>)

    @Query("DELETE FROM cached_posts")
    suspend fun clearAllPosts()
}

@Database(
    entities = [CachedPostEntity::class, CachedCategoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SocialPostCacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): SocialPostCacheDao
}
