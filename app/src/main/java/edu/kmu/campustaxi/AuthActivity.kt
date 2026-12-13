package edu.kmu.campustaxi

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import edu.kmu.campustaxi.databinding.ActivityAuthBinding
import edu.kmu.campustaxi.databinding.ActivityWelcomeBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AuthActivity : AppCompatActivity() {
    private enum class Form { SIGN_IN, REGISTER, RECOVERY }

    private val services get() = application as TaxiApp
    private val emailPreference by lazy { getPreferences(MODE_PRIVATE) }
    private var onBack: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val action = onBack
                if (action == null) finish() else action()
            }
        })
        if (services.configError == null && services.auth.currentUser != null) enter() else welcome()
    }

    private fun enter() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun systemBars(dark: Boolean) {
        val color = ContextCompat.getColor(this, if (dark) R.color.campus_ink else R.color.campus_paper)
        @Suppress("DEPRECATION")
        window.statusBarColor = color
        @Suppress("DEPRECATION")
        window.navigationBarColor = color
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    private fun welcome() {
        val binding = ActivityWelcomeBinding.inflate(layoutInflater)
        onBack = null
        binding.signIn.setOnClickListener { form(Form.SIGN_IN) }
        binding.register.setOnClickListener { form(Form.REGISTER) }
        binding.configError.text = services.configError.orEmpty()
        binding.configError.isVisible = services.configError != null
        setContentView(binding.root)
        systemBars(dark = true)
        binding.root.systemPadding()
    }

    private fun form(mode: Form, emailText: String? = null) {
        val binding = ActivityAuthBinding.inflate(layoutInflater)
        val register = mode == Form.REGISTER
        val recovery = mode == Form.RECOVERY
        val savedEmail = emailPreference.getString("email", null)
        binding.email.setText(emailText ?: if (mode == Form.SIGN_IN) savedEmail else null)
        binding.rememberEmail.isChecked = savedEmail != null
        binding.formTitle.text = when (mode) {
            Form.SIGN_IN -> getString(R.string.welcome_back)
            Form.REGISTER -> getString(R.string.create_account)
            Form.RECOVERY -> getString(R.string.password_reset_heading)
        }
        if (register) binding.formSubtitle.text = getString(R.string.registration_subtitle)
        if (recovery) binding.formSubtitle.text = getString(R.string.recovery_subtitle)
        binding.passwordBox.isVisible = !recovery
        binding.confirmationBox.isVisible = register
        binding.rememberEmail.isVisible = mode == Form.SIGN_IN
        binding.reset.isVisible = mode == Form.SIGN_IN
        binding.privacyNote.isVisible = !recovery
        binding.submit.text = when (mode) {
            Form.SIGN_IN -> getString(R.string.sign_in)
            Form.REGISTER -> getString(R.string.create_account)
            Form.RECOVERY -> getString(R.string.send_reset)
        }
        binding.switchForm.text = when (mode) {
            Form.SIGN_IN -> getString(R.string.create_account_link)
            Form.REGISTER -> getString(R.string.already_registered)
            Form.RECOVERY -> getString(R.string.back_to_sign_in)
        }

        var busy = false
        fun feedback(message: String, error: Boolean = false) {
            binding.authStatus.text = message
            binding.authStatus.isVisible = true
            binding.authStatus.setBackgroundResource(
                if (error) R.drawable.bg_campus_warning else R.drawable.bg_campus_mint
            )
        }
        binding.submit.setOnClickListener {
            if (busy) return@setOnClickListener
            binding.emailBox.error = null
            binding.passwordBox.error = null
            binding.confirmationBox.error = null
            binding.authStatus.isVisible = false
            val email = binding.email.text.toString().trim()
            val password = binding.password.text.toString()
            val configError = services.configError
            when {
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    binding.emailBox.error = getString(R.string.invalid_email)
                !recovery && password.isEmpty() ->
                    binding.passwordBox.error = getString(R.string.password_required)
                register && password != binding.confirmation.text.toString() ->
                    binding.confirmationBox.error = getString(R.string.passwords_mismatch)
                configError != null -> feedback(configError, error = true)
                else -> lifecycleScope.launch {
                    busy = true
                    binding.submit.isEnabled = false
                    feedback(getString(R.string.auth_wait))
                    try {
                        when (mode) {
                            Form.RECOVERY -> {
                                services.auth.sendPasswordResetEmail(email).await()
                                feedback(getString(R.string.reset_feedback))
                            }
                            Form.REGISTER -> {
                                services.auth.createUserWithEmailAndPassword(email, password).await()
                                enter()
                            }
                            Form.SIGN_IN -> {
                                services.auth.signInWithEmailAndPassword(email, password).await()
                                emailPreference.edit().apply {
                                    if (binding.rememberEmail.isChecked) putString("email", email) else remove("email")
                                }.apply()
                                enter()
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        when (mode) {
                            Form.RECOVERY -> feedback(getString(R.string.reset_feedback))
                            Form.REGISTER -> feedback(getString(R.string.register_failed), error = true)
                            Form.SIGN_IN -> feedback(getString(R.string.login_failed), error = true)
                        }
                    } finally {
                        busy = false
                        binding.submit.isEnabled = true
                    }
                }
            }
        }
        val back = {
            if (!busy) {
                if (recovery) form(Form.SIGN_IN, binding.email.text.toString()) else welcome()
            }
        }
        onBack = back
        binding.welcome.setOnClickListener { back() }
        binding.reset.setOnClickListener {
            if (!busy) form(Form.RECOVERY, binding.email.text.toString())
        }
        binding.switchForm.setOnClickListener {
            if (!busy) form(if (mode == Form.SIGN_IN) Form.REGISTER else Form.SIGN_IN, binding.email.text.toString())
        }
        setContentView(binding.root)
        systemBars(dark = false)
        binding.root.systemPadding()
    }
}
