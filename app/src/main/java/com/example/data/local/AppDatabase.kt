package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TransactionEntity::class,
        SourceAppEntity::class,
        DeviceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun sourceAppDao(): SourceAppDao
    abstract fun deviceDao(): DeviceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase {
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                "payment_tracker.db",
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            INSTANCE?.sourceAppDao()?.upsertAll(defaultSourceApps())
                        }
                    }
                })
                .build()
        }

        fun defaultSourceApps(): List<SourceAppEntity> = listOf(
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111101",
                packageName = "com.vodafone.vodafonecash",
                displayName = "Vodafone Cash",
                displayNameAr = "فودافون كاش",
                type = "wallet",
                parserStrategy = "vodafone_cash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111102",
                packageName = "com.emeint.android.myservices",
                displayName = "Ana Vodafone (Cash)",
                displayNameAr = "فودافون كاش",
                type = "wallet",
                parserStrategy = "vodafone_cash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111103",
                packageName = "com.egyptianbanks.instapay",
                displayName = "InstaPay",
                displayNameAr = "إنستاباي",
                type = "instapay",
                parserStrategy = "instapay",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111104",
                packageName = "com.nbe.alahlionline",
                displayName = "NBE AlAhly Mobile",
                displayNameAr = "البنك الأهلي المصري",
                type = "bank",
                parserStrategy = "nbe_phonecash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111111",
                packageName = "com.nbe.alahlymobile",
                displayName = "NBE Mobile",
                displayNameAr = "البنك الأهلي المصري",
                type = "bank",
                parserStrategy = "nbe_phonecash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111105",
                packageName = "com.nbe.phonecash",
                displayName = "NBE PhoneCash",
                displayNameAr = "فون كاش الأهلي",
                type = "wallet",
                parserStrategy = "nbe_phonecash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111106",
                packageName = "com.alahly.phonecash",
                displayName = "AlAhly PhoneCash",
                displayNameAr = "فون كاش الأهلي",
                type = "wallet",
                parserStrategy = "nbe_phonecash",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111107",
                packageName = "com.cibeg.cibmobile",
                displayName = "CIB Mobile",
                displayNameAr = "البنك التجاري الدولي CIB",
                type = "bank",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111112",
                packageName = "com.cib.smartwallet",
                displayName = "CIB Smart Wallet",
                displayNameAr = "محفظة CIB الذكية",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111108",
                packageName = "com.banquemisr.bmOnline",
                displayName = "BM Online",
                displayNameAr = "بنك مصر",
                type = "bank",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111113",
                packageName = "com.banquemisr.bmwallet",
                displayName = "BM Wallet",
                displayNameAr = "محفظة بنك مصر",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111109",
                packageName = "com.etisalat.etisalatcash",
                displayName = "Etisalat Cash",
                displayNameAr = "اتصالات كاش",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111114",
                packageName = "com.etisalat.myetisalat",
                displayName = "e& Egypt",
                displayNameAr = "اتصالات كاش",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111110",
                packageName = "com.orange.orangecash",
                displayName = "Orange Cash",
                displayNameAr = "أورانج كاش",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111115",
                packageName = "com.orange.myorange.egypt",
                displayName = "My Orange Egypt",
                displayNameAr = "أورانج كاش",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111116",
                packageName = "com.te.we.wePay",
                displayName = "WE Pay",
                displayNameAr = "وي باي",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111117",
                packageName = "com.qnb.alahly",
                displayName = "QNB Egypt",
                displayNameAr = "بنك QNB",
                type = "bank",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111118",
                packageName = "com.fawry.myfawry",
                displayName = "myFawry",
                displayNameAr = "فوري",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
            SourceAppEntity(
                id = "11111111-1111-1111-1111-111111111119",
                packageName = "com.telda.app",
                displayName = "Telda",
                displayNameAr = "تيلدا",
                type = "wallet",
                parserStrategy = "generic",
                isActive = true,
            ),
        )
    }
}
