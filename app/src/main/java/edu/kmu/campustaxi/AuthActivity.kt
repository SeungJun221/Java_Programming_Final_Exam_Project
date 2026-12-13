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
            Form.SIGN_IN -> "Welcome back"
            Form.REGISTER -> "Create account"
            Form.RECOVERY -> "Let’s get you back in."
        }
        if (register) binding.formSubtitle.text = "Use an email you can access."
        if (recovery) binding.formSubtitle.text = "Enter the email used for your account."
        binding.passwordBox.isVisible = !recovery
        binding.confirmationBox.isVisible = register
        binding.rememberEmail.isVisible = mode == Form.SIGN_IN
        binding.reset.isVisible = mode == Form.SIGN_IN
        binding.privacyNote.isVisible = !recovery
        binding.submit.text = when (mode) {
            Form.SIGN_IN -> "Sign in"
            Form.REGISTER -> "Create account"
            Form.RECOVERY -> "Send reset email"
        }
        binding.switchForm.text = when (mode) {
            Form.SIGN_IN -> "New here? Create your account"
            Form.REGISTER -> "Already registered? Sign in"
            Form.RECOVERY -> "Back to sign in"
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
                    binding.emailBox.error = "Enter a valid email address"
                !recovery && password.isEmpty() ->
                    binding.passwordBox.error = "Enter your password"
                register && password != binding.confirmation.text.toString() ->
                    binding.confirmationBox.error = "Passwords must match."
                configError != null -> feedback(configError, error = true)
                else -> lifecycleScope.launch {
                    busy = true
                    binding.submit.isEnabled = false
                    feedback("Please wait…")
                    try {
                        when (mode) {
                            Form.RECOVERY -> {
                                services.auth.sendPasswordResetEmail(email).await()
                                feedback("Check your inbox\nIf an account exists, we’ll send instructions to reset its password.")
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
                            Form.RECOVERY -> feedback("Check your inbox\nIf an account exists, we’ll send instructions to reset its password.")
                            Form.REGISTER -> feedback("Unable to create account\nCheck your email, password policy and connection.", error = true)
                            Form.SIGN_IN -> feedback("Unable to sign in\nCheck your email, password and connection.", error = true)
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
