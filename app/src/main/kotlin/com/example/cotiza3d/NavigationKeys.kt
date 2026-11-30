package com.example.cotiza3d

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object DashboardNav : NavKey

@Serializable
data class CreateQuoteNav(val quoteId: String? = null) : NavKey

@Serializable
data class AttachPhotosNav(val quoteId: String) : NavKey

@Serializable
data class ReceiptPreviewNav(val quoteId: String) : NavKey

@Serializable
data object SettingsNav : NavKey
