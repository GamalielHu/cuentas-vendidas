package com.gamalielhu.cuentasvendidas.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM cuentas")
    fun observar(): Flow<List<AccountRecord>>

    @Query("SELECT * FROM cuentas")
    suspend fun todas(): List<AccountRecord>

    /** Devuelve el id nuevo al insertar, o -1 si actualizó. */
    @Upsert
    suspend fun guardar(r: AccountRecord): Long

    @Delete
    suspend fun borrar(r: AccountRecord)
}

@Database(entities = [AccountRecord::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AccountDao

    companion object {
        @Volatile private var instancia: AppDatabase? = null

        /** Hojas de REGISTRO DE CLIENTES.xlsx: v1.2 guardó "sheetN" en vez del nombre. */
        private val HOJAS = mapOf(
            "sheet2" to "SPOTIFY", "sheet3" to "NETFLIX", "sheet4" to "COMBO PLUS", "sheet5" to "WASENDER",
            "sheet6" to "DISNEY +", "sheet7" to "PRIME VID.", "sheet8" to "HBO MAX", "sheet9" to "PARAMOUNT",
            "sheet10" to "CRUNCHY", "sheet11" to "APPLE TV", "sheet12" to "CLARO VID", "sheet13" to "DIRECTV GO",
            "sheet15" to "IPTV",
        )

        private val MIGRACION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cuentas ADD COLUMN notifiedSupplierToday INTEGER")
                db.execSQL("ALTER TABLE cuentas ADD COLUMN notifiedClientToday INTEGER")
                for ((hoja, nombre) in HOJAS) {
                    db.execSQL("UPDATE cuentas SET serviceName = ? WHERE lower(trim(serviceName)) = ?", arrayOf<Any>(nombre, hoja))
                }
            }
        }

        fun get(ctx: Context): AppDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "cuentas.db")
                .addMigrations(MIGRACION_1_2)
                .build().also { instancia = it }
        }
    }
}
