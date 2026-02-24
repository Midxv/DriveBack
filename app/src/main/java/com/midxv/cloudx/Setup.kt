package com.midxv.cloudx

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    viewModel: CloudViewModel,
    onCredentialsSaved: (String, String, String, String) -> Unit
) {
    var bucketName by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var keyId by remember { mutableStateOf("") }
    var appKey by remember { mutableStateOf("") }

    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Welcome to CloudX") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Connect Your Backblaze B2", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Enter your S3-compatible credentials.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (errorMessage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = bucketName,
                onValueChange = { bucketName = it; errorMessage = "" },
                label = { Text("Bucket Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = region,
                onValueChange = { region = it; errorMessage = "" },
                label = { Text("Region (e.g., eu-central-003)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = keyId,
                onValueChange = { keyId = it; errorMessage = "" },
                label = { Text("Key ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = appKey,
                onValueChange = { appKey = it; errorMessage = "" },
                label = { Text("Application Key") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (bucketName.isNotBlank() && region.isNotBlank() && keyId.isNotBlank() && appKey.isNotBlank()) {
                        isVerifying = true
                        errorMessage = ""

                        // Launch verification in a coroutine
                        scope.launch {
                            val success = viewModel.verifyCredentials(
                                bucketName.trim(),
                                region.trim(),
                                keyId.trim(),
                                appKey.trim()
                            )
                            isVerifying = false

                            if (success) {
                                onCredentialsSaved(
                                    bucketName.trim(),
                                    region.trim(),
                                    keyId.trim(),
                                    appKey.trim()
                                )
                            } else {
                                errorMessage = "Verification Failed. Check your keys, bucket, and region."
                            }
                        }
                    } else {
                        errorMessage = "Please fill in all fields."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isVerifying
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Connect Bucket")
                }
            }
        }
    }
}