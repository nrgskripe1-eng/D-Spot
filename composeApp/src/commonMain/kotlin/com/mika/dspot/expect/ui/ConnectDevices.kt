package com.mika.dspot.expect.ui

import androidx.compose.runtime.Composable
import com.mika.dspot.viewModel.SharedViewModel

@Composable
expect fun ConnectDevicesDialog(
    sharedViewModel: SharedViewModel,
    onDismiss: () -> Unit,
)
