package com.devson.vedlink.data.ai

sealed interface AiFeatureState {
    data object Checking : AiFeatureState
    data object Available : AiFeatureState
    data object Downloadable : AiFeatureState
    data class Downloading(val bytesDownloaded: Long) : AiFeatureState
    data object Unavailable : AiFeatureState
}
