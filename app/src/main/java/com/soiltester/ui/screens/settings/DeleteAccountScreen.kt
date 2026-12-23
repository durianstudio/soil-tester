package com.soiltester.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.R
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import kotlinx.coroutines.launch

/**
 * Settings → Delete my account. [onDelete] returns an error message, or null once the account is gone
 * (the caller then closes this screen).
 */
@Composable
fun DeleteAccountScreen(
    email: String?,
    unsyncedCount: Int,
    onDelete: suspend (password: String, alsoLocal: Boolean) -> String?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var alsoLocal by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSubmit = password.isNotEmpty() && !busy
    val submit: () -> Unit = {
        if (canSubmit) scope.launch {
            busy = true; error = null
            error = onDelete(password, alsoLocal)
            busy = false
        }
    }

    // One scrolling column, so the password field is never hidden behind the button.
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
    ) {
        Column(Modifier.padding(top = 16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Linang.colors.careContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.ErrorOutline, null, tint = Linang.colors.care, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.delete_account_title), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.delete_account_body), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!email.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(email, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))

            LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
                Text(stringResource(R.string.delete_account_what), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                listOf(R.string.delete_account_w1, R.string.delete_account_w2).forEach {
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Icon(Icons.Outlined.Close, null, tint = Linang.colors.care, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(it), fontSize = 16.sp, lineHeight = 22.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.delete_account_keep), fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (unsyncedCount > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        androidx.compose.ui.res.pluralStringResource(R.plurals.readings_waiting, unsyncedCount, unsyncedCount),
                        fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(alsoLocal, { alsoLocal = it }, colors = CheckboxDefaults.colors(checkedColor = Linang.colors.care))
                    Text(stringResource(R.string.delete_account_local), fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(20.dp))

            Text(
                stringResource(R.string.delete_account_password), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                password, { password = it.take(128); error = null },
                placeholder = { Text(stringResource(R.string.your_password)) }, singleLine = true,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton({ show = !show }) {
                        Icon(
                            if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            stringResource(if (show) R.string.hide_password else R.string.show_password)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Linang.colors.care, fontSize = 16.sp, lineHeight = 22.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.padding(bottom = 16.dp)) {
            Button(
                onClick = submit, enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Linang.colors.care, contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Text(stringResource(if (busy) R.string.deleting else R.string.delete_my_account), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextLink(stringResource(R.string.cancel), onBack)
            }
        }
    }
}
