package com.antihb.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.antihb.R

@Composable
fun HomeScreen(onAdd: () -> Unit, onDashboard: () -> Unit, onBackup: () -> Unit, onEndHeartburn: (() -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_data))
        }
        if (onEndHeartburn != null) {
            Button(onClick = onEndHeartburn, modifier = Modifier.fillMaxWidth()) {
                Text("End heartburn")
            }
        }
        Button(onClick = onDashboard, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dashboard))
        }
        OutlinedButton(onClick = onBackup, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.backup_restore))
        }
        Text("Private, offline food, drink and heartburn journal. Charts help you explore patterns, not diagnose a condition.")
    }
}
