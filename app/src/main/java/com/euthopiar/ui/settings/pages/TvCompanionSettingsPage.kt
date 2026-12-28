package com.euthopiar.ui.settings.pages

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.tv.TvCompanionPanel

@Composable
fun TvCompanionSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarController = LocalSnackbarController.current

    SettingsScaffold(
        title = "Euthopiar TV",
        onBack = onBack,
        modifier = modifier
    ) { _ ->
        TvCompanionPanel(
            onShowMessage = { msg -> snackbarController.show(msg) },
            showHeaderTitle = false
        )

        Spacer(modifier = Modifier.height(Dimens.spacing24))
    }
}
