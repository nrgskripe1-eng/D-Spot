package com.mika.dspot.expect.ui

import androidx.compose.runtime.Composable
import com.mika.dspot.viewModel.SharedViewModel

@Composable
actual fun ConnectDevicesDialog(
    sharedViewModel: SharedViewModel,
    onDismiss: () -> Unit,
) {
    // Not yet supported on iOS
}

