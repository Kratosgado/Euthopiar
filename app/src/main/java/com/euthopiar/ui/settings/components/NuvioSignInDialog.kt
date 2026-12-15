package com.euthopiar.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM

/** Nuvio brand accent used in the integrations card and sign-in sheet. */
val NuvioAccent = Color(0xFF7C8CFF)

/**
 * Sign-in sheet for a Nuvio account. [defaultServer] pre-fills the server field; use `api.nuvio.tv`
 * for the official service or the address of a self-hosted server.
 */
@Composable
fun NuvioSignInDialog(
    defaultServer: String = "api.nuvio.tv",
    isSigningIn: Boolean,
    errorMessage: String?,
    onSignIn: (server: String, email: String, password: String) -> Unit,
    onDismiss: () -> Unit,
    onClearError: () -> Unit
) {
    var server by remember { mutableStateOf(defaultServer) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val canSubmit = !isSigningIn && server.isNotBlank() && email.isNotBlank() && password.isNotEmpty()

    Dialog(
        onDismissRequest = { if (!isSigningIn) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isSigningIn,
                    onClick = onDismiss
                )
                .imePadding()
                .padding(Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .clip(ShapeL)
                    .background(EuthopiarColors.SurfaceLow)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.spacing20),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Text("Nuvio", color = NuvioAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Sign in to sync your library, progress, watched items and addons.",
                    color = EuthopiarColors.TextWhite72,
                    fontSize = 13.sp
                )

                LabeledField("Server", server, { server = it; onClearError() }, KeyboardType.Uri, enabled = !isSigningIn)
                LabeledField("Email", email, { email = it; onClearError() }, KeyboardType.Email, enabled = !isSigningIn)
                LabeledField(
                    "Password", password, { password = it; onClearError() }, KeyboardType.Password,
                    enabled = !isSigningIn, transformation = PasswordVisualTransformation()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = EuthopiarColors.Error, fontSize = 13.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8), modifier = Modifier.fillMaxWidth()) {
                    DialogPill("Cancel", enabled = !isSigningIn, filled = false, modifier = Modifier.weight(1f), onClick = onDismiss)
                    DialogPill(
                        text = "Sign in", enabled = canSubmit, filled = true, loading = isSigningIn,
                        modifier = Modifier.weight(1f)
                    ) { onSignIn(server, email, password) }
                }
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    enabled: Boolean,
    transformation: VisualTransformation = VisualTransformation.None
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = EuthopiarColors.TextWhite72, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeM)
                .background(EuthopiarColors.SurfaceSubtle)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = transformation,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DialogPill(
    text: String,
    enabled: Boolean,
    filled: Boolean,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(
                when {
                    filled && enabled -> Color.White
                    filled -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Text(
                text,
                color = when {
                    filled && enabled -> Color.Black
                    enabled -> Color.White
                    else -> Color.White.copy(alpha = 0.4f)
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
