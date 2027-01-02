package com.sampahkita.app.ui.login

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.R
import com.sampahkita.app.data.model.User
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.LogoSampahKita
import com.sampahkita.app.ui.components.NamaSampahKita
import com.sampahkita.app.ui.theme.latarHalaman

// Halaman masuk: username/email dan password, atau akun Google.
@Composable
fun LoginScreen(
    onLoginBerhasil: (User) -> Unit,
    onDaftar: () -> Unit,
    onLupaPassword: () -> Unit,
    onPerluLengkapiProfil: () -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val activity = LocalActivity.current

    val status = state.status
    LaunchedEffect(status) {
        when (status) {
            is LoginStatus.Sukses -> onLoginBerhasil(status.user)
            LoginStatus.PerluLengkapiProfil -> onPerluLengkapiProfil()
            else -> Unit
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Logo + nama + tagline
            LogoSampahKita(88.dp)
            Spacer(Modifier.height(16.dp))
            NamaSampahKita()
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pilah sampah mulai dari rumah, setor sampah dapat rupiah.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            // Form
            Kartu(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = state.identifier,
                        onValueChange = viewModel::onIdentifierChange,
                        label = { Text("Username atau Email") },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        isError = state.identifierError != null || status is LoginStatus.Error,
                        supportingText = state.identifierError?.let { { Text(it) } },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = viewModel::togglePasswordTerlihat) {
                                Icon(
                                    imageVector = if (state.passwordTerlihat) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (state.passwordTerlihat) "Sembunyikan password" else "Tampilkan password",
                                )
                            }
                        },
                        visualTransformation = if (state.passwordTerlihat) VisualTransformation.None else PasswordVisualTransformation(),
                        isError = state.passwordError != null || status is LoginStatus.Error,
                        supportingText = state.passwordError?.let { { Text(it) } },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            viewModel.login()
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (status is LoginStatus.Error) {
                        Text(
                            text = status.pesan,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 16.dp),
                        )
                    }
                    TextButton(
                        onClick = onLupaPassword,
                        enabled = !state.isLoading,
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Lupa password?") }
                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.login()
                        },
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        if (status is LoginStatus.Loading) {
                            ButtonProgress()
                        } else {
                            Text("Masuk")
                        }
                    }

                    // Pemisah "atau"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 16.dp),
                    ) {
                        HorizontalDivider(Modifier.weight(1f))
                        Text(
                            text = "atau",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        HorizontalDivider(Modifier.weight(1f))
                    }

                    TombolGoogle(
                        teks = "Masuk dengan Google",
                        onClick = {
                            focusManager.clearFocus()
                            activity?.let(viewModel::masukDenganGoogle)
                        },
                        memuat = status is LoginStatus.LoadingGoogle,
                        enabled = !state.isLoading,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Belum punya akun?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onDaftar,
                    enabled = !state.isLoading,
                ) { Text("Daftar") }
            }
        }
    }
}

/**
 * Tombol outlined "Masuk/Daftar dengan Google" berlogo "G" berwarna (pedoman merek Google).
 * Dipakai di Login dan Daftar.
 */
@Composable
fun TombolGoogle(
    teks: String,
    onClick: () -> Unit,
    memuat: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        if (memuat) {
            ButtonProgress()
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_google),
                contentDescription = null,
                tint = Color.Unspecified, // logo merek tetap berwarna asli
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(teks)
        }
    }
}

// Lingkaran loading kecil di dalam tombol.
@Composable
private fun ButtonProgress() {
    CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = LocalContentColor.current,
    )
}
