package edu.kmu.campustaxi
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.kmu.campustaxi.databinding.ActivityMainBinding
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private var listener: FirebaseAuth.AuthStateListener? = null
    private val services get() = application as TaxiApp
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (services.configError != null || services.auth.currentUser == null) {
            signOutScreen()
            return
        }
        val owner = services.auth.currentUser!!.uid
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.mainContent.systemPadding()
        binding.drawerMenu.systemPadding()
        binding.toolbar.title = "Campus Taxi"
        binding.toolbar.setNavigationIcon(android.R.drawable.ic_menu_sort_by_size)
        binding.toolbar.navigationContentDescription = "Open menu"
        binding.toolbar.setNavigationOnClickListener { binding.drawer.openDrawer(Gravity.START) }
        binding.drawerMenu.getHeaderView(0).findViewById<TextView>(R.id.drawerEmail).text =
            services.auth.currentUser?.email
        binding.nav.setOnItemSelectedListener {
            show(when (it.itemId) { R.id.nav_history -> HistoryFragment(); R.id.nav_account -> AccountFragment(); else -> BookFragment() })
            true
        }
        binding.drawerMenu.setNavigationItemSelectedListener {
            binding.drawer.closeDrawers()
            when (it.itemId) {
                R.id.drawer_book -> openBook()
                R.id.drawer_activity -> binding.nav.selectedItemId = R.id.nav_history
                R.id.drawer_settings -> binding.nav.selectedItemId = R.id.nav_account
                R.id.drawer_sign_out -> services.auth.signOut()
                R.id.drawer_help -> MaterialAlertDialogBuilder(this).setTitle("Campus Taxi")
                    .setMessage("Keimyung University classroom demo. Choose two campus stops manually. Routes, dispatch and payment are simulated. Map data © OpenStreetMap contributors.")
                    .setPositiveButton("OK", null).show()
            }
            true
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.drawer.isDrawerOpen(Gravity.START)) binding.drawer.closeDrawers()
                else if (binding.nav.selectedItemId != R.id.nav_book) binding.nav.selectedItemId = R.id.nav_book
                else finish()
            }
        })
        if (savedInstanceState == null) show(BookFragment())
        listener = FirebaseAuth.AuthStateListener {
            if (it.currentUser?.uid != owner) signOutScreen()
        }.also { services.auth.addAuthStateListener(it) }
    }
    fun openBook() {
        binding.nav.selectedItemId = R.id.nav_book
    }
    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.content, fragment).commit()
    }
    private fun signOutScreen() {
        startActivity(Intent(this, AuthActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
    override fun onDestroy() {
        listener?.let { services.auth.removeAuthStateListener(it) }
        super.onDestroy()
    }
}
