package cu.chavito

import android.app.Application
import androidx.room.Room
import cu.chavito.data.*
import cu.chavito.security.DatabaseKey
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class ChavitoApp : Application() {
    val database: ChavitoDatabase by lazy {
        System.loadLibrary("sqlcipher")
        Room.databaseBuilder(this, ChavitoDatabase::class.java, "chavito.db")
            .openHelperFactory(SupportOpenHelperFactory(DatabaseKey(this).load()))
            .addMigrations(ChavitoDatabase.MIGRATION_1_2, ChavitoDatabase.MIGRATION_2_3).build()
    }
    val cards by lazy { CardRepository(database.cards()) }
}
