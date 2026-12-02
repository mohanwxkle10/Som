package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.firebase.UserRepository
import com.example.i18n.LocalSomChatStrings
import com.example.ui.components.UserAvatar
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProfileSetupScreen(
    firebaseUser: FirebaseUser,
    viewModel: MainViewModel
) {
    val strings = LocalSomChatStrings.current
    val scope = rememberCoroutineScope()

    var displayName by remember {
        mutableStateOf(firebaseUser.displayName?.take(60).orEmpty())
    }
    val suggestedHandle = remember(firebaseUser.email) {
        (firebaseUser.email?.substringBefore("@") ?: "somuser")
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .take(20)
            .let { if (it.length < 3) "${it}_chat" else it }
    }
    var username by remember { mutableStateOf(suggestedHandle) }
    var bio by remember { mutableStateOf("") }

    var isCheckingUsername by remember { mutableStateOf(false) }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val normalizedUsername = username.trim().lowercase()
    val isUsernameFormatValid = UserRepository.USERNAME_REGEX.matches(normalizedUsername)

    LaunchedEffect(normalizedUsername) {
        if (!isUsernameFormatValid) {
            usernameAvailable = null
            isCheckingUsername = false
            return@LaunchedEffect
        }
        isCheckingUsername = true
        delay(350L)
        viewModel.checkUsernameAvailable(normalizedUsername)
            .onSuccess { usernameAvailable = it }
            .onFailure { usernameAvailable = null }
        isCheckingUsername = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    displayName = displayName.ifBlank { "S" },
                    photoUrl = firebaseUser.photoUrl?.toString(),
                    size = 84.dp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.completeProfileTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.completeProfileSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 60) displayName = it },
                            label = { Text(strings.displayNameLabel) },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_display_name_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = username,
                            onValueChange = { input ->
                                val filtered = input.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                                if (filtered.length <= 24) username = filtered
                            },
                            label = { Text(strings.usernameLabel) },
                            placeholder = { Text(strings.usernameHint) },
                            leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                            trailingIcon = {
                                when {
                                    isCheckingUsername -> CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    usernameAvailable == true -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = strings.usernameAvailable,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    usernameAvailable == false || (normalizedUsername.isNotEmpty() && !isUsernameFormatValid) -> Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = strings.usernameInvalid,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            },
                            supportingText = {
                                Text(
                                    text = when {
                                        normalizedUsername.isNotEmpty() && !isUsernameFormatValid -> strings.usernameInvalid
                                        usernameAvailable == true -> strings.usernameAvailable
                                        usernameAvailable == false -> strings.usernameTaken
                                        else -> strings.usernameRules
                                    },
                                    color = when {
                                        normalizedUsername.isNotEmpty() && !isUsernameFormatValid -> MaterialTheme.colorScheme.error
                                        usernameAvailable == false -> MaterialTheme.colorScheme.error
                                        usernameAvailable == true -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_username_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { if (it.length <= 160) bio = it },
                            label = { Text(strings.bioLabel) },
                            placeholder = { Text(strings.bioPlaceholder) },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_bio_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = {
                        if (displayName.isBlank()) {
                            errorMessage = strings.displayNameRequired
                            return@Button
                        }
                        if (!isUsernameFormatValid) {
                            errorMessage = strings.usernameInvalid
                            return@Button
                        }
                        errorMessage = null
                        isSaving = true
                        scope.launch {
                            val result = viewModel.createProfile(
                                displayName = displayName,
                                username = normalizedUsername,
                                bio = bio.ifBlank { strings.bioPlaceholder },
                                email = firebaseUser.email.orEmpty(),
                                photoUrl = firebaseUser.photoUrl?.toString()
                            )
                            isSaving = false
                            result.onFailure { err ->
                                errorMessage = if (err.message?.contains("USERNAME_TAKEN") == true) {
                                    strings.usernameTaken
                                } else {
                                    err.localizedMessage ?: strings.errorGeneric
                                }
                            }
                        }
                    },
                    enabled = !isSaving && isUsernameFormatValid && usernameAvailable != false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.saving)
                    } else {
                        Text(strings.saveProfile, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
