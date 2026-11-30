package com.example.cotiza3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.cotiza3d.data.LocalDataRepository
import com.example.cotiza3d.ui.dashboard.DashboardScreen
import com.example.cotiza3d.ui.photos.PiecePhotosScreen
import com.example.cotiza3d.ui.quote.CreateQuoteScreen
import com.example.cotiza3d.ui.receipt.ReceiptPreviewScreen
import com.example.cotiza3d.ui.settings.SettingsScreen

@Composable
fun MainNavigation() {
    val context = LocalContext.current
    val repository = remember { LocalDataRepository(context.applicationContext) }
    val backStack = rememberNavBackStack(DashboardNav)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<DashboardNav> {
                DashboardScreen(
                    repository = repository,
                    onNewQuoteClick = { backStack.add(CreateQuoteNav()) },
                    onQuoteClick = { quoteId -> backStack.add(CreateQuoteNav(quoteId)) },
                    onAttachPhotosClick = { quoteId -> backStack.add(AttachPhotosNav(quoteId)) },
                    onViewReceiptClick = { quoteId -> backStack.add(ReceiptPreviewNav(quoteId)) },
                    onSettingsClick = { backStack.add(SettingsNav) }
                )
            }

            entry<CreateQuoteNav> { key ->
                CreateQuoteScreen(
                    quoteId = key.quoteId,
                    repository = repository,
                    onBackClick = { backStack.removeLastOrNull() },
                    onContinueToPhotosClick = { quoteId ->
                        backStack.add(AttachPhotosNav(quoteId))
                    }
                )
            }

            entry<AttachPhotosNav> { key ->
                PiecePhotosScreen(
                    quoteId = key.quoteId,
                    repository = repository,
                    onBackClick = { backStack.removeLastOrNull() },
                    onContinueToReceiptClick = { quoteId ->
                        backStack.add(ReceiptPreviewNav(quoteId))
                    }
                )
            }

            entry<ReceiptPreviewNav> { key ->
                ReceiptPreviewScreen(
                    quoteId = key.quoteId,
                    repository = repository,
                    onBackClick = { backStack.removeLastOrNull() },
                    onHomeClick = {
                        while (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        }
                    }
                )
            }

            entry<SettingsNav> {
                SettingsScreen(
                    repository = repository,
                    onBackClick = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
