package com.example.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Helper modifier adding subtle 3D rotation hint during artwork interactions without clipping halos.
 */
fun Modifier.sonoraArtTilt(rotationYDeg: Float = 0f, rotationZDeg: Float = 0f): Modifier =
    this.graphicsLayer {
        rotationY = rotationYDeg
        rotationZ = rotationZDeg
        cameraDistance = 12f * density
    }
