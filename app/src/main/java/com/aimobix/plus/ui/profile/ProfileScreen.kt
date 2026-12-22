package com.aimobix.plus.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aimobix.plus.BuildConfig
import com.aimobix.plus.ui.components.InfoCard
import com.aimobix.plus.ui.components.SectionHeader
import com.aimobix.plus.ui.components.str

private const val GITHUB_URL = "https://github.com/Aimobixnet517/Aimobix"

@Composable
fun ProfileScreen(onNavigateToSettings: () -> Unit) {
    val context = LocalContext.current
    val aboutTitle = str(com.aimobix.plus.R.string.profile_about)
    val termsTitle = str(com.aimobix.plus.R.string.profile_terms)
    val termsBody = str(com.aimobix.plus.R.string.terms_content)
    val privacyTitle = str(com.aimobix.plus.R.string.profile_privacy)
    val privacyBody = str(com.aimobix.plus.R.string.privacy_content)
    var dialogContent by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = str(com.aimobix.plus.R.string.profile_title),
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(16.dp))

        // Account header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(Modifier.size(14.dp))
            Column {
                Text(str(com.aimobix.plus.R.string.profile_local_user), style = MaterialTheme.typography.titleLarge)
                Text(
                    str(com.aimobix.plus.R.string.profile_plan_free),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader(str(com.aimobix.plus.R.string.profile_account_info))
        InfoCard {
            ProfileRow(
                icon = Icons.Filled.WorkspacePremium,
                label = str(com.aimobix.plus.R.string.profile_plan),
                value = str(com.aimobix.plus.R.string.profile_plan_free)
            )
            Text(
                str(com.aimobix.plus.R.string.profile_plan_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 32.dp, top = 2.dp, bottom = 8.dp)
            )
        }

        SectionHeader(str(com.aimobix.plus.R.string.profile_open_settings))
        InfoCard {
            ProfileRow(
                icon = Icons.Filled.Settings,
                label = str(com.aimobix.plus.R.string.profile_open_settings),
                value = "",
                onClick = onNavigateToSettings
            )
        }

        SectionHeader(str(com.aimobix.plus.R.string.profile_about))
        InfoCard {
            ProfileRow(
                icon = Icons.Filled.Info,
                label = str(com.aimobix.plus.R.string.profile_about),
                value = "",
                onClick = {
                    dialogContent =
                        aboutTitle to
                            "Aimobix Plus v${BuildConfig.VERSION_NAME}"
                }
            )
            ProfileRow(
                icon = Icons.Filled.Code,
                label = str(com.aimobix.plus.R.string.profile_version),
                value = BuildConfig.VERSION_NAME
            )
            ProfileRow(
                icon = Icons.Filled.Code,
                label = str(com.aimobix.plus.R.string.profile_source),
                value = "",
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                    } catch (_: Exception) {
                    }
                }
            )
        }

        SectionHeader(str(com.aimobix.plus.R.string.profile_terms))
        InfoCard {
            ProfileRow(
                icon = Icons.Filled.Description,
                label = str(com.aimobix.plus.R.string.profile_terms),
                value = "",
                onClick = {
                    dialogContent = termsTitle to termsBody
                }
            )
            ProfileRow(
                icon = Icons.Filled.Description,
                label = str(com.aimobix.plus.R.string.profile_privacy),
                value = "",
                onClick = {
                    dialogContent = privacyTitle to privacyBody
                }
            )
        }

        Spacer(Modifier.height(24.dp))
    }

    dialogContent?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { dialogContent = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { dialogContent = null }) {
                    Text(str(com.aimobix.plus.R.string.common_close))
                }
            }
        )
    }
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 12.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.size(12.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (value.isNotBlank()) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
