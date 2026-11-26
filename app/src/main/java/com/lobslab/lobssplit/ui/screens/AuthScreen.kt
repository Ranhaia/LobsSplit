package com.lobslab.lobssplit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.data.auth.AuthUser

@Composable
fun AuthScreen(
    authUser: AuthUser?,
    isLoading: Boolean,
    errorMessage: String?,
    onSignIn: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onResendVerification: () -> Unit,
    onReloadVerification: () -> Unit,
    onSignOut: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusXl),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "LobsSplit",
                        style = LobsTextStyles.DisplayBalance,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (authUser != null && !authUser.isEmailVerified) {
                            "Confirme o link enviado para ${authUser.email} para liberar o acesso ao casal."
                        } else {
                            "Controle financeiro conjunto em tempo real para o casal."
                        },
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )

                    if (authUser != null && !authUser.isEmailVerified) {
                        Button(
                            onClick = onReloadVerification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            enabled = !isLoading,
                            shape = RoundedCornerShape(RdsShapes.RadiusLg),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Já confirmei meu e-mail")
                        }

                        OutlinedButton(
                            onClick = onResendVerification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        ) {
                            Text("Reenviar e-mail de confirmação")
                        }

                        TextButton(
                            onClick = onSignOut,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Sair e usar outra conta")
                        }
                    } else {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("E-mail") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Senha") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(RdsShapes.RadiusMd),
                                color = LobsTheme.colors.dangerContainer
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.dangerText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = {
                                if (isRegisterMode) onRegister(email, password)
                                else onSignIn(email, password)
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(if (isRegisterMode) "Criar Conta" else "Entrar")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = { isRegisterMode = !isRegisterMode }) {
                                Text(
                                    text = if (isRegisterMode) {
                                        "Já tenho conta? Entrar"
                                    } else {
                                        "Primeiro acesso? Criar conta"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
