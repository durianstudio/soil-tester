package com.soiltester.ui.screens.auth

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Lock
import com.soiltester.data.model.Sensor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Welcome (0)

/** Screen 0 · Welcome. [accountsAvailable] = this build can reach the web/api. */
@Composable
fun WelcomeScreen(accountsAvailable: Boolean, onGetStarted: () -> Unit, onLogIn: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding() // keep the last link clear of the gesture bar
    ) {
        WelcomeHero()
        Column(Modifier.padding(horizontal = ScreenPadding).padding(top = 28.dp, bottom = 24.dp)) {
            Text(stringResource(R.string.welcome_title), fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.welcome_body),
                fontSize = 17.sp, lineHeight = 25.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))
            Feature(PulseIcon, stringResource(R.string.welcome_f1))
            Feature(Icons.Outlined.Place, stringResource(R.string.welcome_f2))
            Feature(Icons.Outlined.Spa, stringResource(R.string.welcome_f3))
            Spacer(Modifier.height(22.dp))
            PrimaryButton(stringResource(R.string.get_started), onGetStarted, trailingIcon = Icons.AutoMirrored.Filled.ArrowForward)
            if (accountsAvailable) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink(stringResource(R.string.have_account), onLogIn)
                }
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(16.dp))
        Text(text, fontSize = 17.sp)
    }
}

/** Green sky, layered soil, a probe in the ground and a few floating readings. */
@Composable
private fun WelcomeHero() {
    val sky = MaterialTheme.colorScheme.primary
    val soil = listOf(Linang.colors.soilTop, Linang.colors.soilMid, Linang.colors.soilDeep)
    val leaf = Linang.colors.goodBand
    val leafLight = Color(0xFFD6EBDD)
    val stem = Color(0xFF8A6A4A)
    val probeLeg = Linang.colors.probeLeg
    val white = Color.White
    Box(
        Modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
            .background(sky)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ground = h * 0.66f
            // Cable from the probe off to the right.
            val cable = Path().apply {
                moveTo(w * 0.53f, h * 0.42f)
                cubicTo(w * 0.53f, h * 0.22f, w * 0.75f, h * 0.36f, w * 1.02f, h * 0.24f)
            }
            drawPath(cable, Color(0xFF123522), style = Stroke(4.dp.toPx()))
            // Soil layers
            drawRect(soil[0], Offset(0f, ground), Size(w, h - ground))
            drawRect(soil[1], Offset(0f, ground + (h - ground) * 0.4f), Size(w, h - ground))
            drawRect(soil[2], Offset(0f, ground + (h - ground) * 0.75f), Size(w, h - ground))
            drawLine(stem, Offset(0f, ground), Offset(w, ground), 3.dp.toPx())
            listOf(0.1f to 0.74f, 0.33f to 0.86f, 0.67f to 0.72f, 0.87f to 0.87f, 0.24f to 0.95f, 0.77f to 0.96f).forEach { (x, y) ->
                drawCircle(Color(0xFF7A5A3A), 3.dp.toPx(), Offset(w * x, h * y))
            }
            // Probe legs and body
            val px = w * 0.53f
            drawLine(probeLeg, Offset(px - 10.dp.toPx(), h * 0.6f), Offset(px - 10.dp.toPx(), h * 0.86f), 7.dp.toPx())
            drawLine(probeLeg, Offset(px + 10.dp.toPx(), h * 0.6f), Offset(px + 10.dp.toPx(), h * 0.86f), 7.dp.toPx())
            val bw = 42.dp.toPx()
            drawRoundRect(white, Offset(px - bw / 2, h * 0.38f), Size(bw, h * 0.27f), CornerRadius(12.dp.toPx()))
            drawRoundRect(sky, Offset(px - 11.dp.toPx(), h * 0.42f), Size(22.dp.toPx(), 5.dp.toPx()), CornerRadius(3.dp.toPx()))
            drawCircle(leaf, 5.dp.toPx(), Offset(px - 2.dp.toPx(), h * 0.48f))
            drawRoundRect(Color(0xFFEDEFE8), Offset(px - 11.dp.toPx(), h * 0.53f), Size(22.dp.toPx(), 30.dp.toPx()), CornerRadius(5.dp.toPx()))
            // Sprouts with roots
            fun sprout(x: Float, scale: Float) {
                val top = ground - 46.dp.toPx() * scale
                drawLine(leaf, Offset(x, ground), Offset(x, top), 3.dp.toPx())
                val l = Path().apply {
                    moveTo(x, top + 8.dp.toPx() * scale)
                    quadraticBezierTo(x - 22.dp.toPx() * scale, top - 6.dp.toPx() * scale, x - 34.dp.toPx() * scale, top + 6.dp.toPx() * scale)
                    quadraticBezierTo(x - 16.dp.toPx() * scale, top + 18.dp.toPx() * scale, x, top + 8.dp.toPx() * scale)
                }
                drawPath(l, leaf)
                val r = Path().apply {
                    moveTo(x, top + 4.dp.toPx() * scale)
                    quadraticBezierTo(x + 22.dp.toPx() * scale, top - 12.dp.toPx() * scale, x + 36.dp.toPx() * scale, top - 4.dp.toPx() * scale)
                    quadraticBezierTo(x + 20.dp.toPx() * scale, top + 12.dp.toPx() * scale, x, top + 4.dp.toPx() * scale)
                }
                drawPath(r, leafLight)
                drawLine(stem, Offset(x, ground), Offset(x - 18.dp.toPx() * scale, ground + 40.dp.toPx() * scale), 1.5.dp.toPx())
                drawLine(stem, Offset(x, ground), Offset(x + 16.dp.toPx() * scale, ground + 44.dp.toPx() * scale), 1.5.dp.toPx())
            }
            sprout(w * 0.19f, 1.1f)
            sprout(w * 0.81f, 0.8f)
        }
        BrandMark(Modifier.statusBarsPadding().padding(start = ScreenPadding, top = 16.dp), inverted = true)
        FloatingValue("pH", "6.4", Modifier.align(Alignment.TopStart).padding(start = 32.dp, top = 120.dp))
        FloatingValue(Sensor.MOISTURE.label, "34 %", Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 100.dp))
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(start = 150.dp, top = 168.dp)
                .clip(RoundedCornerShape(50))
                .background(Linang.colors.goodContainer)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Check, null, tint = Linang.colors.good, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.hero_soil_health), color = Linang.colors.good, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FloatingValue(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFF5C655E))
        Text(value, fontFamily = ValueFont, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF18211B))
    }
}

// ---------------------------------------------------------------- Log in (0a) and Sign up (0b)

/** Screen 0a · Log in. [onLogIn] returns an error message, or null on success. */
@Composable
fun LoginScreen(
    onLogIn: suspend (email: String, password: String, keepLoggedIn: Boolean) -> String?,
    /** Opens Forgot password with whatever email was typed so far. */
    onForgotPassword: (email: String) -> Unit,
    /** "Email me a sign-in link", with whatever email was typed so far. */
    onEmailLink: (email: String) -> Unit,
    onCreateAccount: () -> Unit,
    onSkip: () -> Unit,
    onBack: (() -> Unit)?
) {
    if (onBack != null) BackHandler(onBack = onBack)
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var keep by rememberSaveable { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSubmit = email.isNotBlank() && password.isNotEmpty() && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null
            error = onLogIn(email.trim(), password, keep)
            busy = false
        }
    }

    AuthScaffold(onBack) {
        Text(stringResource(R.string.welcome_back), fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.login_sub), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
            FieldLabel(stringResource(R.string.email))
            EmailField(email, { email = it; error = null })
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { FieldLabel(stringResource(R.string.password)) }
                Text(
                    stringResource(R.string.forgot_password_q), color = MaterialTheme.colorScheme.primary,
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onForgotPassword(email.trim()) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            PasswordField(password, { password = it; error = null }, stringResource(R.string.your_password), ImeAction.Done, onDone = submit)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(keep, { keep = it }, colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary))
                Text(stringResource(R.string.keep_logged_in), fontSize = 17.sp)
            }
        }
        error?.let { ErrorLine(it) }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) stringResource(R.string.logging_in) else stringResource(R.string.log_in), submit, enabled = canSubmit)
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
            Text(stringResource(R.string.or), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        }
        SecondaryButton(
            stringResource(R.string.email_sign_in_link), { onEmailLink(email.trim()) },
            Modifier.fillMaxWidth(), icon = Icons.Outlined.MailOutline
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.use_without_account), onSkip, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
        SwitchLine(stringResource(R.string.new_to_linang), stringResource(R.string.create_an_account), onCreateAccount)
    }
}

/** Screen 0b · Sign up. [onCreate] returns an error message, or null on success. */
@Composable
fun SignUpScreen(
    onCreate: suspend (name: String, email: String, password: String) -> String?,
    onLogIn: () -> Unit,
    onSkip: () -> Unit,
    onBack: (() -> Unit)?
) {
    if (onBack != null) BackHandler(onBack = onBack)
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val strength = passwordStrength(password)
    val passwordOk = password.length >= 8 && password.any { it.isDigit() }
    val canSubmit = name.isNotBlank() && email.contains('@') && passwordOk && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null
            error = onCreate(name.trim(), email.trim(), password)
            busy = false
        }
    }

    AuthScaffold(onBack) {
        Text(stringResource(R.string.create_your_account), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.signup_sub), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
            FieldLabel(stringResource(R.string.name))
            OutlinedTextField(
                name, { name = it.take(60); error = null }, placeholder = { Text(stringResource(R.string.your_name)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors()
            )
            Spacer(Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.email))
            EmailField(email, { email = it; error = null })
            Spacer(Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.password))
            PasswordField(password, { password = it; error = null }, stringResource(R.string.create_password), ImeAction.Done, onDone = submit)
            Spacer(Modifier.height(10.dp))
            StrengthBars(strength)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.password_rule), fontSize = 15.sp,
                color = if (password.isNotEmpty() && !passwordOk) Linang.colors.fair else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        error?.let { ErrorLine(it) }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) stringResource(R.string.creating_account) else stringResource(R.string.create_account), submit, enabled = canSubmit)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.use_without_account), onSkip, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
        SwitchLine(stringResource(R.string.already_have_account), stringResource(R.string.log_in), onLogIn)
    }
}

// ---------------------------------------------------------------- Forgot password (13)

/** Screen 13 · Forgot password, step 1: ask for the email. [onSendCode] returns an error message, or null once sent. */
@Composable
fun ForgotPasswordScreen(
    initialEmail: String,
    onSendCode: suspend (email: String) -> String?,
    onRemembered: () -> Unit
) = EmailStep(
    initialEmail, onSendCode, onRemembered,
    title = R.string.forgot_title, subtitle = R.string.forgot_sub, button = R.string.send_code, backLink = R.string.remember_it_now
)

/** "Email me a sign-in link", step 1, when no email was typed on Log in. [onSend] returns an error message, or null once sent. */
@Composable
fun SignInLinkScreen(
    initialEmail: String,
    onSend: suspend (email: String) -> String?,
    onBack: () -> Unit,
    initialError: String? = null
) = EmailStep(
    initialEmail, onSend, onBack, initialError = initialError,
    title = R.string.link_title, subtitle = R.string.link_sub, button = R.string.send_link, backLink = R.string.use_password_instead
)

@Composable
private fun EmailStep(
    initialEmail: String,
    onSendCode: suspend (email: String) -> String?,
    onRemembered: () -> Unit,
    @StringRes title: Int,
    @StringRes subtitle: Int,
    @StringRes button: Int,
    @StringRes backLink: Int,
    initialError: String? = null
) {
    BackHandler(onBack = onRemembered)
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var error by remember(initialError) { mutableStateOf(initialError) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSubmit = email.contains('@') && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null
            error = onSendCode(email.trim())
            busy = false
        }
    }

    KeyScaffold(
        onBack = onRemembered,
        bottom = {
            PrimaryButton(if (busy) stringResource(R.string.sending) else stringResource(button), submit, enabled = canSubmit)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextLink(stringResource(backLink), onRemembered)
            }
        }
    ) {
        Text(stringResource(title), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(subtitle), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        FieldLabel(stringResource(R.string.email))
        EmailField(email, { email = it; error = null }, ImeAction.Done, onDone = submit, white = true)
        error?.let { ErrorLine(it) }
    }
}

/**
 * Forgot password, step 2 (not in the mockups): the emailed code and a new password.
 * [onReset] and [onResend] return an error message, or null on success.
 */
@Composable
fun ResetPasswordScreen(
    email: String,
    onReset: suspend (code: String, password: String) -> String?,
    onResend: suspend () -> String?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var code by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // The server sends at most one code a minute, so the resend link waits too.
    var resendAt by rememberSaveable { mutableStateOf(System.currentTimeMillis() + 60_000) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(resendAt) {
        while (now < resendAt) { kotlinx.coroutines.delay(1_000); now = System.currentTimeMillis() }
    }
    val scope = rememberCoroutineScope()
    val passwordOk = password.length >= 8 && password.any { it.isDigit() }
    val canSubmit = code.length == 6 && passwordOk && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null; notice = null
            error = onReset(code, password)
            busy = false
        }
    }
    val sentNotice = stringResource(R.string.code_resent)

    KeyScaffold(
        onBack = onBack,
        bottom = {
            PrimaryButton(if (busy) stringResource(R.string.saving_password) else stringResource(R.string.set_new_password), submit, enabled = canSubmit)
            Spacer(Modifier.height(4.dp))
            ResendLink(resendAt, now) {
                scope.launch {
                    error = null; notice = null
                    val e = onResend()
                    if (e == null) {
                        notice = sentNotice; code = ""
                        resendAt = System.currentTimeMillis() + 60_000; now = System.currentTimeMillis()
                    } else error = e
                }
            }
        }
    ) {
        Text(stringResource(R.string.check_email_title), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.check_email_sub, email), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        FieldLabel(stringResource(R.string.code))
        CodeField(code, { code = it; error = null }, ImeAction.Next)
        Spacer(Modifier.height(20.dp))
        FieldLabel(stringResource(R.string.new_password))
        PasswordField(password, { password = it; error = null }, stringResource(R.string.create_password), ImeAction.Done, onDone = submit, white = true)
        Spacer(Modifier.height(10.dp))
        StrengthBars(passwordStrength(password))
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.password_rule), fontSize = 15.sp,
            color = if (password.isNotEmpty() && !passwordOk) Linang.colors.fair else MaterialTheme.colorScheme.onSurfaceVariant
        )
        error?.let { ErrorLine(it) }
        notice?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Linang.colors.good, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.no_email_hint), fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * "Email me a sign-in link", step 2: wait for the link (it opens the app by itself) or type the code.
 * [onSignIn] and [onResend] return an error message, or null on success.
 */
@Composable
fun SignInCodeScreen(
    email: String,
    onSignIn: suspend (code: String) -> String?,
    onResend: suspend () -> String?,
    onBack: () -> Unit,
    /** Set when signing in from a tapped link failed, so the reason shows here. */
    linkError: String? = null
) {
    BackHandler(onBack = onBack)
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember(linkError) { mutableStateOf(linkError) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resendAt by rememberSaveable { mutableStateOf(System.currentTimeMillis() + 60_000) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(resendAt) {
        while (now < resendAt) { kotlinx.coroutines.delay(1_000); now = System.currentTimeMillis() }
    }
    val scope = rememberCoroutineScope()
    val canSubmit = code.length == 6 && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null; notice = null
            error = onSignIn(code)
            busy = false
        }
    }
    val sentNotice = stringResource(R.string.code_resent)

    KeyScaffold(
        onBack = onBack,
        icon = Icons.Outlined.MailOutline,
        bottom = {
            PrimaryButton(if (busy) stringResource(R.string.signing_in) else stringResource(R.string.sign_in), submit, enabled = canSubmit)
            Spacer(Modifier.height(4.dp))
            ResendLink(resendAt, now) {
                scope.launch {
                    error = null; notice = null
                    val e = onResend()
                    if (e == null) {
                        notice = sentNotice; code = ""
                        resendAt = System.currentTimeMillis() + 60_000; now = System.currentTimeMillis()
                    } else error = e
                }
            }
        }
    ) {
        Text(stringResource(R.string.check_email_title), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.link_check_sub, email), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        FieldLabel(stringResource(R.string.code))
        CodeField(code, { code = it; error = null }, ImeAction.Done, onDone = submit)
        error?.let { ErrorLine(it) }
        notice?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Linang.colors.good, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.no_email_hint), fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "Send a new code in 42 s", then a link once the server will send another. */
@Composable
private fun ResendLink(resendAt: Long, now: Long, onResend: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        val wait = ((resendAt - now + 999) / 1000).toInt()
        if (wait > 0) {
            Text(
                stringResource(R.string.resend_in, wait), fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp)
            )
        } else TextLink(stringResource(R.string.resend_code), onResend)
    }
}

@Composable
private fun CodeField(value: String, onChange: (String) -> Unit, ime: ImeAction, onDone: () -> Unit = {}) {
    OutlinedTextField(
        value, { v -> onChange(v.filter { it.isDigit() }.take(6)) },
        placeholder = { Text("000000", fontFamily = ValueFont, fontSize = 24.sp, letterSpacing = 6.sp) },
        textStyle = LocalTextStyle.current.copy(fontFamily = ValueFont, fontSize = 24.sp, letterSpacing = 6.sp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(white = true)
    )
}

/** Layout for the password-reset screens: back button, lock tile, content, actions pinned to the bottom. */
@Composable
private fun KeyScaffold(
    onBack: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.Lock,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = ScreenPadding)
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
            CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Linang.colors.goodContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(24.dp))
            content()
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.padding(bottom = 16.dp), content = bottom)
    }
}

/** 0 = empty, 1 weak … 4 strong. */
private fun passwordStrength(p: String): Int {
    if (p.isEmpty()) return 0
    var s = 1
    if (p.length >= 8 && p.any { it.isDigit() }) s++
    if (p.any { it.isUpperCase() } && p.any { it.isLowerCase() } || p.any { !it.isLetterOrDigit() }) s++
    if (p.length >= 12) s++
    return s
}

@Composable
private fun StrengthBars(strength: Int) {
    val color = when (strength) {
        1 -> Linang.colors.care
        2 -> Linang.colors.fairAccent
        else -> Linang.colors.good
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(4) { i ->
            Box(
                Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i < strength) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            )
        }
    }
}

@Composable
private fun AuthScaffold(onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SoilStrip(Modifier.align(Alignment.BottomCenter))
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = 12.dp, bottom = 72.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(56.dp)) {
                if (onBack != null) {
                    CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.align(Alignment.CenterStart))
                    BrandMark(Modifier.align(Alignment.Center))
                } else BrandMark(Modifier.align(Alignment.CenterStart))
            }
            Spacer(Modifier.height(20.dp))
            content()
        }
    }
}

/** Strip of soil with a sprout along the bottom edge. */
@Composable
private fun SoilStrip(modifier: Modifier) {
    val soil = Linang.colors.soilTop
    val line = Linang.colors.soilDeep
    val leaf = Linang.colors.goodBand
    val stem = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxWidth().navigationBarsPadding().height(56.dp)) {
        val top = size.height * 0.45f
        drawRect(soil, Offset(0f, top), Size(size.width, size.height - top))
        drawLine(line, Offset(0f, top), Offset(size.width, top), 3.dp.toPx())
        listOf(0.09f, 0.25f, 0.41f, 0.55f, 0.67f, 0.87f).forEachIndexed { i, x ->
            drawCircle(Color(0xFF7A5A3A), 2.5.dp.toPx(), Offset(size.width * x, top + (if (i % 2 == 0) 14 else 22).dp.toPx()))
        }
        val x = size.width * 0.77f
        drawLine(stem, Offset(x, top), Offset(x, top - 22.dp.toPx()), 2.5.dp.toPx())
        val l = Path().apply {
            moveTo(x, top - 12.dp.toPx())
            quadraticBezierTo(x - 14.dp.toPx(), top - 22.dp.toPx(), x - 22.dp.toPx(), top - 14.dp.toPx())
            quadraticBezierTo(x - 10.dp.toPx(), top - 6.dp.toPx(), x, top - 12.dp.toPx())
        }
        drawPath(l, leaf)
        val r = Path().apply {
            moveTo(x, top - 20.dp.toPx())
            quadraticBezierTo(x + 12.dp.toPx(), top - 30.dp.toPx(), x + 24.dp.toPx(), top - 26.dp.toPx())
            quadraticBezierTo(x + 12.dp.toPx(), top - 16.dp.toPx(), x, top - 20.dp.toPx())
        }
        drawPath(r, stem)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
}

/** [white] gives the plain white field of the Forgot password design. */
@Composable
private fun fieldColors(white: Boolean = false) = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = if (white) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
)

@Composable
private fun EmailField(
    value: String,
    onChange: (String) -> Unit,
    ime: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    white: Boolean = false
) {
    OutlinedTextField(
        value, { onChange(it.take(120).trim()) }, placeholder = { Text("you@example.com") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(white)
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, placeholder: String, ime: ImeAction, onDone: () -> Unit, white: Boolean = false) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { onChange(it.take(128)) }, placeholder = { Text(placeholder) }, singleLine = true,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton({ show = !show }) {
                Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) stringResource(R.string.hide_password) else stringResource(R.string.show_password))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(white)
    )
}

@Composable
private fun ErrorLine(text: String) {
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = Linang.colors.care, modifier = Modifier.padding(top = 1.dp).size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Linang.colors.care, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun SwitchLine(prompt: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(prompt, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextLink(action, onClick)
    }
}
