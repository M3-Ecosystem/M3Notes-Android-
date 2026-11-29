package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m3notes.app.R
import com.m3notes.app.ui.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(vm: AppViewModel, activity: Activity) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.pwa_icon), "M3Notes", Modifier.size(76.dp).clip(RoundedCornerShape(16.dp)))
        Spacer(Modifier.height(14.dp))
        Text("M3Notes", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(if (register) "Créer un compte" else "Connexion", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                OutlinedTextField(email, { email = it }, label = { Text("E-mail") }, singleLine = true, shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(password, { password = it }, label = { Text("Mot de passe") }, singleLine = true, shape = RoundedCornerShape(10.dp),
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(20.dp))
                Button(enabled = !busy && email.isNotBlank() && password.length >= 6, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(50.dp), onClick = {
                    busy = true; error = null
                    scope.launch {
                        runCatching { if (register) vm.auth.register(email, password) else vm.auth.signIn(email, password) }
                            .onFailure { error = it.localizedMessage ?: "Connexion impossible" }
                        busy = false
                    }
                }) { if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary) else Text(if (register) "S’inscrire" else "Se connecter") }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(enabled = !busy, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(50.dp), onClick = {
                    busy = true; error = null
                    scope.launch {
                        runCatching { vm.auth.signInWithGoogle(activity) }.onFailure { error = it.localizedMessage ?: "Connexion Google impossible" }
                        busy = false
                    }
                }) { Text("Continuer avec Google") }
                TextButton(onClick = { register = !register; error = null }, modifier = Modifier.fillMaxWidth()) { Text(if (register) "Déjà un compte ? Se connecter" else "Pas de compte ? S’inscrire") }
                TextButton(enabled = email.isNotBlank(), onClick = {
                    scope.launch { runCatching { vm.auth.resetPassword(email) }.onFailure { error = it.localizedMessage } }
                }, modifier = Modifier.fillMaxWidth()) { Text("Mot de passe oublié ?") }
            }
        }
    }
}
