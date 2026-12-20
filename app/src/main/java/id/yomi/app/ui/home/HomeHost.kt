// path: app/src/main/java/id/yomi/app/ui/home/HomeHost.kt
package id.yomi.app.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.contract.SeriesId
import id.yomi.app.ui.LocalYomiServices

/**
 * Penyambung Home ke layanan: membuat [HomeViewModel], mengumpulkan keadaannya, dan meneruskan aksi.
 * Navigasi ([onOpenSeries], [onOpenSettings]) diberikan pemanggil karena bukan urusan ViewModel.
 */
@Composable
fun HomeHost(
    onOpenSeries: (SeriesId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val services = LocalYomiServices.current
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory(services))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Teks pencarian dipegang di sini (bukan lewat aliran ViewModel) supaya pengetikan tidak tersendat.
    var queryText by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.setQuery(queryText) }

    HomeScreen(
        state = state.copy(query = queryText),
        actions = object : HomeActions {
            override fun onTab(tab: HomeTab) {
                viewModel.setTab(tab)
            }

            override fun onQuery(text: String) {
                queryText = text
                viewModel.setQuery(text)
            }

            override fun onSeries(id: SeriesId) {
                onOpenSeries(id)
            }

            override fun onSettings() {
                onOpenSettings()
            }
        },
        modifier = modifier,
    )
}
