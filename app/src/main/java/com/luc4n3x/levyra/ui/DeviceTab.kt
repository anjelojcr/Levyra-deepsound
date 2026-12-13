package com.luc4n3x.levyra.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.library.LevyraLibraryScreen
import com.luc4n3x.levyra.viewmodel.LibraryViewModel

internal fun deviceTabEntry(strings: LevyraStrings, nocturne: Boolean): LevyraTabEntry =
    LevyraTabEntry(
        LevyraTab.Device,
        if (nocturne) Icons.Outlined.PhoneAndroid else Icons.Rounded.PhoneAndroid,
        Icons.Outlined.PhoneAndroid,
        strings.localOnDevice
    )

@Composable
internal fun DeviceTabScreen(
    viewModel: LibraryViewModel,
    backEnabled: Boolean
) {
    val screenState by viewModel.state.collectAsStateWithLifecycle()
    LevyraLibraryScreen(
        viewModel = viewModel,
        state = screenState,
        onOpenDownloads = {},
        backEnabled = backEnabled,
        deviceOnly = true
    )
}
