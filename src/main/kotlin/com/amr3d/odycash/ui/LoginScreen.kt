package com.amr3d.odycash.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.amr3d.odycash.AppModel

@Composable
fun LoginScreen(model: AppModel) {
    var code by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    fun go() { if (!model.login(code)) { wrong = true; code = "" } }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("اودي كاش", style = MaterialTheme.typography.headlineMedium)
            Text("اكتب كود الدخول")
            OutlinedTextField(code, { code = it; wrong = false }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { go() }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                modifier = Modifier.fillMaxWidth())
            if (wrong) Text("الكود غلط", color = MaterialTheme.colorScheme.error)
            Button({ go() }, Modifier.fillMaxWidth()) { Text("دخول") }
        }
    }
}
