package edu.kmu.campustaxi
import android.app.Application
import androidx.room.Room
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
class TaxiApp : Application() {
    var configError: String? = null
    lateinit var auth: FirebaseAuth
    lateinit var cloud: Cloud
    lateinit var db: TaxiDatabase
    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, TaxiDatabase::class.java, "campus-taxi.db").build()
        if (!BuildConfig.FIREBASE_EMULATOR && listOf(BuildConfig.API_KEY, BuildConfig.APP_ID, BuildConfig.PROJECT_ID,
                BuildConfig.DATABASE_URL).any { it.isBlank() || it.contains("replace-with") }) {
            configError = "Complete firebase.properties, then Sync and rebuild."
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
            if (emulator) {
                auth.useEmulator("127.0.0.1", 9099)
                database.useEmulator("127.0.0.1", 9000)
            }
            val restUrl = if (emulator) "http://127.0.0.1:9000/" else url
            cloud = Cloud(auth, database, restUrl, namespace)
        } catch (e: Exception) {
            configError = "Firebase configuration is invalid. Check the four properties and rebuild."
        }
    }
}
