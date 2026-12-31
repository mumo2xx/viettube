package vn.viettube.browser.data.auth

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface AuthDao {
    @Query("SELECT * FROM auth_users WHERE google_sub = :sub LIMIT 1")
    suspend fun findBySubject(sub: String): AuthUserEntity?

    @Query("SELECT * FROM auth_users WHERE email = :email")
    suspend fun findByEmail(email: String): List<AuthUserEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: AuthUserEntity): Long

    @Update
    suspend fun update(user: AuthUserEntity): Int
}
