package com.sdd.marketplace.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sdd.marketplace.domain.model.User
import com.sdd.marketplace.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoading: Boolean = false,
    val user: User? = null,
    val error: String? = null,
    val isAuthenticated: Boolean = false,
    val otpSent: Boolean = false,
    val phone: String = "",
    val email: String = "",
    val isEmailOtp: Boolean = false,
    val otpIsForRecovery: Boolean = false,
    val needsEmailVerification: Boolean = false,
    val successMessage: String? = null
)

sealed class AuthEvent {
    data class ShowError(val message: String) : AuthEvent()
    object NavigateToHome : AuthEvent()
    object NavigateToOtp : AuthEvent()
    data class ShowSuccess(val message: String) : AuthEvent()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>()
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.isAuthenticated.collect { isAuth ->
                _uiState.update { it.copy(isAuthenticated = isAuth) }
            }
        }
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _uiState.update { it.copy(user = user) }
            }
        }
    }

    fun signInWithEmail(email: String, password: String) = viewModelScope.launch {
        if (email.isBlank()) { _uiState.update { it.copy(error = "Please enter your email") }; return@launch }
        if (password.isBlank()) { _uiState.update { it.copy(error = "Please enter your password") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null) }
        authRepository.signInWithEmail(email, password)
            .onSuccess { _events.emit(AuthEvent.NavigateToHome) }
            .onFailure { e ->
                val msg = when {
                    e.message?.contains("Invalid login credentials") == true -> "Invalid email or password. Please try again."
                    e.message?.contains("Email not confirmed") == true -> "Please verify your email before signing in."
                    e.message?.contains("network") == true -> "Network error. Please check your connection."
                    else -> e.message ?: "Sign in failed. Please try again."
                }
                _uiState.update { it.copy(error = msg) }
            }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun signInWithPhone(phone: String) = viewModelScope.launch {
        if (phone.isBlank()) { _uiState.update { it.copy(error = "Please enter your phone number") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null, phone = phone, isEmailOtp = false) }
        authRepository.signInWithPhone(phone)
            .onSuccess { _events.emit(AuthEvent.NavigateToOtp) }
            .onFailure { e ->
                _uiState.update { it.copy(error = e.message ?: "Failed to send OTP. Please try again.") }
            }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun verifyOtp(otp: String) = viewModelScope.launch {
        if (otp.isBlank()) { _uiState.update { it.copy(error = "Please enter the OTP") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null) }
        val state = _uiState.value
        val result = if (state.isEmailOtp) {
            authRepository.verifyEmailOtp(state.email, otp, state.otpIsForRecovery)
        } else {
            authRepository.verifyOtp(state.phone, otp)
        }
        result
            .onSuccess { _events.emit(AuthEvent.NavigateToHome) }
            .onFailure { e ->
                val msg = when {
                    e.message?.contains("Token has expired") == true -> "OTP has expired. Please request a new one."
                    e.message?.contains("invalid") == true -> "Invalid OTP. Please check and try again."
                    else -> e.message ?: "OTP verification failed."
                }
                _uiState.update { it.copy(error = msg) }
            }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun signUp(fullName: String, email: String, phone: String, password: String) = viewModelScope.launch {
        if (fullName.isBlank()) { _uiState.update { it.copy(error = "Please enter your full name") }; return@launch }
        if (email.isBlank()) { _uiState.update { it.copy(error = "Please enter your email") }; return@launch }
        val emailDomain = email.substringAfterLast("@").lowercase().trim()
        if (emailDomain in DISPOSABLE_EMAIL_DOMAINS) {
            _uiState.update { it.copy(error = "Disposable or temporary email addresses are not allowed. Please use a real email address (e.g. Gmail, Outlook, Yahoo).") }
            return@launch
        }
        if (password.length < 6) { _uiState.update { it.copy(error = "Password must be at least 6 characters") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null, email = email, isEmailOtp = true, otpIsForRecovery = false) }
        authRepository.signUpWithEmail(fullName, email, phone, password)
            .onSuccess { _events.emit(AuthEvent.NavigateToOtp) }
            .onFailure { e ->
                val msg = when {
                    e.message?.contains("already registered") == true -> "An account with this email already exists. Please sign in."
                    e.message?.contains("invalid email") == true -> "Please enter a valid email address."
                    e.message?.contains("password") == true -> "Password is too weak. Please use at least 6 characters."
                    else -> e.message ?: "Registration failed. Please try again."
                }
                _uiState.update { it.copy(error = msg) }
            }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun signUpWithPhone(fullName: String, phone: String) = viewModelScope.launch {
        if (fullName.isBlank()) { _uiState.update { it.copy(error = "Please enter your full name") }; return@launch }
        if (phone.isBlank()) { _uiState.update { it.copy(error = "Please enter your phone number") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null, phone = phone, isEmailOtp = false) }
        authRepository.signUpWithPhone(fullName, phone)
            .onSuccess { _events.emit(AuthEvent.NavigateToOtp) }
            .onFailure { e ->
                _uiState.update { it.copy(error = e.message ?: "Failed to send OTP. Please try again.") }
            }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun continueAsGuest() = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true, error = null) }
        authRepository.signInAnonymously()
            .onSuccess { _events.emit(AuthEvent.NavigateToHome) }
            .onFailure { _events.emit(AuthEvent.NavigateToHome) }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun sendPasswordReset(email: String) = viewModelScope.launch {
        if (email.isBlank()) { _uiState.update { it.copy(error = "Please enter your email") }; return@launch }
        _uiState.update { it.copy(isLoading = true, error = null, email = email, isEmailOtp = true, otpIsForRecovery = true) }
        authRepository.sendPasswordResetEmail(email)
            .onSuccess { _events.emit(AuthEvent.NavigateToOtp) }
            .onFailure { e -> _uiState.update { s -> s.copy(error = e.message ?: "Failed to send OTP. Please try again.") } }
        _uiState.update { it.copy(isLoading = false) }
    }

    fun resendEmailOtp() = viewModelScope.launch {
        val state = _uiState.value
        if (state.otpIsForRecovery) {
            sendPasswordReset(state.email)
        } else if (state.isEmailOtp) {
            _uiState.update { it.copy(error = "Please go back and try signing up again.") }
        } else {
            signInWithPhone(state.phone)
        }
    }

    fun signOut() = viewModelScope.launch { authRepository.signOut() }
    fun clearError() = _uiState.update { it.copy(error = null) }
    fun clearSuccess() = _uiState.update { it.copy(successMessage = null, needsEmailVerification = false) }

    companion object {
        private val DISPOSABLE_EMAIL_DOMAINS = setOf(
            "mailinator.com", "guerrillamail.com", "guerrillamail.net", "guerrillamail.org",
            "guerrillamail.biz", "guerrillamail.de", "guerrillamailblock.com", "sharklasers.com",
            "spam4.me", "yopmail.com", "yopmail.fr", "cool.fr.nf", "jetable.fr.nf", "nospam.ze.tc",
            "nomail.xl.cx", "mega.zik.dj", "speed.1s.fr", "courriel.fr.nf", "moncourrier.fr.nf",
            "monemail.fr.nf", "monmail.fr.nf", "trashmail.com", "trashmail.at", "trashmail.io",
            "trashmail.me", "trashmail.net", "dispostable.com", "mailnull.com", "spamgourmet.com",
            "spamgourmet.net", "spamgourmet.org", "tempr.email", "discard.email", "spamspot.com",
            "spamspot.net", "throwam.com", "throwam.net", "throwam.org", "maildrop.cc",
            "mailnesia.com", "mailnull.com", "spamdecoy.net", "spambox.us", "tempinbox.com",
            "throwam.com", "fakeinbox.com", "filzmail.com", "10minutemail.com", "10minutemail.net",
            "10minutemail.org", "10minutemail.de", "20minutemail.com", "20minutemail.it",
            "throwam.net", "mailtemp.net", "tempmail.com", "tempmail.net", "temp-mail.org",
            "temp-mail.io", "tempmail.de", "getnada.com", "nada.email", "mohmal.com",
            "jetable.com", "jetable.net", "jetable.org", "notsharingmy.info", "binkmail.com",
            "bobmail.info", "cheatmail.de", "dayrep.com", "deagot.com", "despam.it",
            "dudmail.com", "etranquil.net", "getairmail.com", "getonemail.com", "giantmail.de",
            "ieatspam.eu", "ieatspam.info", "inoutmail.de", "inoutmail.eu", "inoutmail.info",
            "inoutmail.net", "instant-mail.de", "klzlk.com", "lopl.co.cc", "lortemail.dk",
            "meltmail.com", "minemail.in", "mintemail.com", "mt2009.com", "mx0.wwwnew.eu",
            "netzidiot.de", "nnot.net", "no-spam.ws", "nobulk.com", "nospamfor.us",
            "nowmymail.com", "objectmail.com", "odaymail.com", "oneoffemail.com",
            "proxymail.eu", "punkass.com", "qismail.com", "quickinbox.com", "rcpt.at",
            "rklips.com", "rmqkr.net", "rppkn.com", "rtrtr.com", "s0ny.net", "safe-mail.net",
            "safetymail.info", "sandelf.de", "shieldedmail.com", "skeefmail.com", "slopsbox.com",
            "smashmail.de", "smellfear.com", "snakemail.com", "sneakemail.com", "sofort-mail.de",
            "spam.la", "spaml.de", "spambob.com", "spambob.net", "spambob.org", "spamcannon.net",
            "spamcero.com", "spamcon.org", "spamevader.com", "spamfree24.de", "spamfree24.eu",
            "spamfree24.info", "spamfree24.net", "spamfree24.org", "spamfree.eu",
            "spamgoes.in", "spamherelots.com", "spamherenow.com", "spamhole.com",
            "spamify.com", "spaminator.de", "spamkill.info", "spaml.com", "spammotel.com",
            "spamobox.com", "spamoff.de", "spamslicer.com", "spamstack.net", "spamthisplease.com",
            "spamtrail.com", "speed.1s.fr", "super-auswahl.de", "supergreatmail.com",
            "supermailer.jp", "suremail.info", "sweetxxx.de", "tafmail.com", "tagyourself.com",
            "talkinator.com", "teewars.org", "teleworm.com", "teleworm.us", "tempe-mail.com",
            "temporarioemail.com.br", "temporaryemail.net", "temporaryemail.us",
            "temporaryforwarding.com", "temporaryinbox.com", "temporarymailaddress.com",
            "thankyou2010.com", "thisisnotmyrealemail.com", "throwam.net", "toomail.biz",
            "trashdevil.com", "trashdevil.de", "trashemail.de", "trashmail.at", "trashmail.com",
            "trashmail.io", "trashmail.me", "trashmail.net", "trashmailer.com", "trashmailer.de",
            "trbvm.com", "trg.pw", "trickmail.net", "trillianpro.com", "turual.com",
            "twinmail.de", "tyldd.com", "uggsrock.com", "uroid.com", "us.af", "venompen.com",
            "veryrealemail.com", "viditag.com", "viralplays.com", "vpn.st", "walala.org",
            "wasteland.raptors.dk", "webemail.me", "webm4il.info", "weg-werf-email.de",
            "wegwerf-emails.de", "wegwerfadresse.de", "wegwerfemail.com", "wegwerfemail.de",
            "wegwerfmail.de", "wegwerfmail.info", "wegwerfmail.net", "wegwerfmail.org",
            "wetrainbayarea.org", "wh4f.org", "whyspam.me", "willhackforfood.biz",
            "willselfdestruct.com", "winemaven.info", "wronghead.com", "wuzupmail.net",
            "xagloo.com", "xemaps.com", "xents.com", "xmaily.com", "xoxy.net",
            "xyzfree.net", "yep.it", "yogamaven.com", "yopmail.pp.ua", "yourdomain.com",
            "yuurok.com", "zehnminutenmail.de", "zippymail.info", "zoemail.com",
            "zoemail.net", "zoemail.org", "zomg.info"
        )
    }
}
