package edu.kmu.campustaxi
import android.app.Application
import android.os.Build
import androidx.room.Room
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
private const val AUTH_EMULATOR_PORT = 9099
private const val DATABASE_EMULATOR_PORT = 9000

class TaxiApp : Application() {
    var configError: String? = null
    lateinit var auth: FirebaseAuth
    lateinit var cloud: Cloud
    lateinit var db: TaxiDatabase
    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, TaxiDatabase::class.java, "campus-taxi.db")
            .addMigrations(PENDING_TRIP_MIGRATION)
            .build()
        if (!BuildConfig.FIREBASE_EMULATOR && listOf(BuildConfig.API_KEY, BuildConfig.APP_ID, BuildConfig.PROJECT_ID,
                BuildConfig.DATABASE_URL).any { it.isBlank() || it.contains("replace-with") }) {
            configError = getString(R.string.firebase_setup)
            return
        }
        try {
            val emulator = BuildConfig.FIREBASE_EMULATOR
            val project = if (emulator) "demo-campustaxi" else BuildConfig.PROJECT_ID
            val namespace = if (emulator) "$project-default-rtdb" else null
            val url = if (emulator) "https://$namespace.firebaseio.com/" else BuildConfig.DATABASE_URL
            val app = FirebaseApp.initializeApp(this, FirebaseOptions.Builder()
                .setApiKey(if (emulator) "demo-api-key" else BuildConfig.API_KEY)
                .setApplicationId(if (emulator) "1:123456789012:android:0123456789abcdef" else BuildConfig.APP_ID)
                .setProjectId(project).setDatabaseUrl(url)
                .build())
            auth = FirebaseAuth.getInstance(app)
            val database = FirebaseDatabase.getInstance(app)
            val restUrl = if (emulator) {
                val host = when (Build.HARDWARE) {
                    "ranchu", "goldfish" -> "10.0.2.2"
                    else -> "127.0.0.1"
                }
                auth.useEmulator(host, AUTH_EMULATOR_PORT)
                database.useEmulator(host, DATABASE_EMULATOR_PORT)
                "http://$host:$DATABASE_EMULATOR_PORT/"
            } else url
            cloud = Cloud(auth, database, restUrl, namespace)
        } catch (e: Exception) {
            configError = getString(R.string.firebase_invalid)
        }
    }
}
