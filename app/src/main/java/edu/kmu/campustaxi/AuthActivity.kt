package edu.kmu.campustaxi

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import edu.kmu.campustaxi.databinding.ActivityAuthBinding
import edu.kmu.campustaxi.databinding.ActivityWelcomeBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val MIN_REGISTRATION_PASSWORD_LENGTH = 6
private const val MAX_REGISTRATION_PASSWORD_LENGTH = 4096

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
        var registrationSubmitted = false
        fun setSubmitting(submitting: Boolean) {
            busy = submitting
            binding.submit.isEnabled = !submitting
            if (register) {
                binding.email.isEnabled = !submitting
                binding.password.isEnabled = !submitting
                binding.confirmation.isEnabled = !submitting
            }
        }

        if (register) {
            binding.emailBox.helperText = getString(R.string.register_email_hint)
            binding.passwordBox.helperText = getString(
                R.string.password_min_length, MIN_REGISTRATION_PASSWORD_LENGTH
            )
            binding.confirmationBox.helperText = getString(R.string.register_confirmation_hint)
            binding.email.doAfterTextChanged { email ->
                if (registrationSubmitted) {
                    binding.emailBox.error = emailError(email.toString().trim())
                    binding.authStatus.isVisible = false
                }
            }
            binding.password.doAfterTextChanged { password ->
                if (registrationSubmitted) {
                    binding.passwordBox.error = registrationPasswordError(password.toString())
                    binding.confirmationBox.error = confirmationError(
                        password.toString(), binding.confirmation.text.toString()
                    )
                    binding.authStatus.isVisible = false
                }
            }
            binding.confirmation.doAfterTextChanged { confirmation ->
                if (registrationSubmitted) {
                    binding.confirmationBox.error = confirmationError(
                        binding.password.text.toString(), confirmation.toString()
                    )
                    binding.authStatus.isVisible = false
                }
            }
        }

        binding.submit.setOnClickListener {
            if (busy) return@setOnClickListener
            binding.authStatus.isVisible = false
            val email = binding.email.text.toString().trim()
            val password = binding.password.text.toString()
            if (register) registrationSubmitted = true

            binding.emailBox.error = emailError(email)
            binding.passwordBox.error = when {
                register -> registrationPasswordError(password)
                !recovery && password.isEmpty() -> getString(R.string.password_required)
                else -> null
            }
            binding.confirmationBox.error = if (register) {
                confirmationError(password, binding.confirmation.text.toString())
            } else null

            val firstInvalidField = when {
                binding.emailBox.error != null -> binding.email
                binding.passwordBox.error != null -> binding.password
                binding.confirmationBox.error != null -> binding.confirmation
                else -> null
            }
            if (firstInvalidField != null) {
                firstInvalidField.requestFocus()
                return@setOnClickListener
            }

            val configError = services.configError
            if (configError != null) {
                showFeedback(binding, configError, error = true)
                return@setOnClickListener
            }

            lifecycleScope.launch {
                setSubmitting(true)
                showFeedback(binding, getString(R.string.auth_wait))
                val failure = try {
                    when (mode) {
                        Form.RECOVERY -> {
                            services.auth.sendPasswordResetEmail(email).await()
                            showFeedback(binding, getString(R.string.reset_feedback))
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
                    null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    error
                } finally {
                    setSubmitting(false)
                }

                if (failure != null) {
                    when (mode) {
                        Form.RECOVERY -> showFeedback(binding, getString(R.string.reset_feedback))
                        Form.REGISTER -> showRegistrationFailure(binding, failure)
                        Form.SIGN_IN -> showFeedback(binding, getString(R.string.login_failed), error = true)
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

    private fun emailError(email: String): String? = when {
        email.isEmpty() -> getString(R.string.email_required)
        !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> getString(R.string.invalid_email)
        else -> null
    }

    private fun registrationPasswordError(password: String): String? = when {
        password.isEmpty() -> getString(R.string.password_required)
        password.length < MIN_REGISTRATION_PASSWORD_LENGTH ->
            getString(R.string.password_min_length, MIN_REGISTRATION_PASSWORD_LENGTH)
        password.length > MAX_REGISTRATION_PASSWORD_LENGTH ->
            getString(R.string.password_max_length, MAX_REGISTRATION_PASSWORD_LENGTH)
        else -> null
    }

    private fun confirmationError(password: String, confirmation: String): String? = when {
        confirmation.isEmpty() -> getString(R.string.confirmation_required)
        confirmation != password -> getString(R.string.passwords_mismatch)
        else -> null
    }

    private fun showFeedback(binding: ActivityAuthBinding, message: String, error: Boolean = false) {
        binding.authStatus.text = message
        binding.authStatus.isVisible = true
        binding.authStatus.setBackgroundResource(
            if (error) R.drawable.bg_campus_warning else R.drawable.bg_campus_mint
        )
    }

    private fun showRegistrationFailure(binding: ActivityAuthBinding, failure: Exception) {
        binding.authStatus.isVisible = false
        val code = (failure as? FirebaseAuthException)?.errorCode
        when {
            failure is FirebaseAuthUserCollisionException -> {
                binding.emailBox.error = getString(R.string.register_email_unavailable)
                binding.email.requestFocus()
            }
            code == "ERROR_INVALID_EMAIL" -> {
                binding.emailBox.error = getString(R.string.invalid_email)
                binding.email.requestFocus()
            }
            failure is FirebaseAuthWeakPasswordException || code == "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS" -> {
                binding.passwordBox.error = getString(R.string.register_password_policy)
                binding.password.requestFocus()
            }
            failure is FirebaseNetworkException && BuildConfig.FIREBASE_EMULATOR ->
                showFeedback(binding, getString(R.string.register_demo_network_error), error = true)
            failure is FirebaseNetworkException ->
                showFeedback(binding, getString(R.string.register_network_error), error = true)
            failure is FirebaseTooManyRequestsException ->
                showFeedback(binding, getString(R.string.register_rate_limited), error = true)
            else -> showFeedback(binding, getString(R.string.register_failed), error = true)
        }
    }
}
