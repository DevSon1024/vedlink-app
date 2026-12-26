package com.devson.vedlink.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.devson.vedlink.ui.theme.appSurfaces

private const val LIQUID_GLASS_SHADER = """
    uniform shader composable;
    uniform float2 size;
    uniform float isDark;

    half3 boostSaturation(half3 col, float sat) {
        float luma = dot(col, half3(0.2126, 0.7152, 0.0722));
        return mix(half3(luma), col, sat);
    }

    half4 main(float2 fragCoord) {
        float2 safeSize = max(size, float2(1.0));
        float2 uv = fragCoord / safeSize;

        // Subtle edge refraction near top/bottom and left/right rims
        float2 centered = uv - 0.5;
        float edgeDist = length(centered);
        float2 refracted = fragCoord - centered * (edgeDist * 5.0);
        half4 sampleCol = composable.eval(clamp(refracted, float2(0.0), safeSize));

        half3 saturated = boostSaturation(sampleCol.rgb, 1.25);
        half3 tint = isDark > 0.5 ? half3(0.08, 0.10, 0.14) : half3(0.96, 0.98, 1.0);
        float tintAlpha = isDark > 0.5 ? 0.42 : 0.48;
        half3 blended = mix(saturated, tint, tintAlpha);

        // Top and bottom specular rim highlight
        float topRim = smoothstep(0.18, 0.0, uv.y) * (isDark > 0.5 ? 0.12 : 0.22);
        float bottomRim = smoothstep(0.84, 1.0, uv.y) * (isDark > 0.5 ? 0.06 : 0.08);
        half3 finalCol = clamp(blended + half3(topRim + bottomRim), 0.0, 1.0);

        return half4(finalCol, 1.0);
    }
"""

@Composable
fun rememberCanUseLiveLiquidGlass(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice != true
        }
    }
}

@Composable
fun rememberLiquidGlassBorderBrush(
    isDark: Boolean,
    liquidGlassEnabled: Boolean
): Brush {
    val outline = MaterialTheme.colorScheme.outlineVariant
    return remember(isDark, liquidGlassEnabled, outline) {
        if (!liquidGlassEnabled) {
            SolidColor(outline.copy(alpha = 0.4f))
        } else if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.75f),
                    Color.Black.copy(alpha = 0.08f)
                )
            )
        }
    }
}

@Composable
fun BoxScope.LiquidGlassBarBackground(
    shape: Shape,
    liquidGlassEnabled: Boolean,
    isDark: Boolean,
    backdropLayer: GraphicsLayer?,
    containerOffsetInRoot: Offset,
    modifier: Modifier = Modifier
) {
    val canUseLiveGlass = rememberCanUseLiveLiquidGlass()
    val borderBrush = rememberLiquidGlassBorderBrush(isDark = isDark, liquidGlassEnabled = liquidGlassEnabled)
    val density = LocalDensity.current
    val blurPx = with(density) { 24.dp.toPx() }
    var barOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

    val fallbackColor = if (liquidGlassEnabled) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.72f else 0.78f)
    } else {
        MaterialTheme.appSurfaces.navChromeContainer
    }

    Box(
        modifier = modifier
            .matchParentSize()
            .onGloballyPositioned { coords ->
                barOffsetInRoot = coords.positionInRoot()
            }
            .clip(shape)
    ) {
        if (liquidGlassEnabled &&
            canUseLiveGlass &&
            backdropLayer != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            val runtimeShader = remember {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    RuntimeShader(LIQUID_GLASS_SHADER)
                } else {
                    null
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val blurEffect = RenderEffect.createBlurEffect(
                            blurPx,
                            blurPx,
                            Shader.TileMode.CLAMP
                        )
                        renderEffect = if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            runtimeShader != null
                        ) {
                            runtimeShader.setFloatUniform("size", size.width, size.height)
                            runtimeShader.setFloatUniform("isDark", if (isDark) 1f else 0f)
                            val shaderEffect = RenderEffect.createRuntimeShaderEffect(
                                runtimeShader,
                                "composable"
                            )
                            RenderEffect.createChainEffect(shaderEffect, blurEffect).asComposeRenderEffect()
                        } else {
                            blurEffect.asComposeRenderEffect()
                        }
                    }
                    .drawBehind {
                        translate(
                            left = containerOffsetInRoot.x - barOffsetInRoot.x,
                            top = containerOffsetInRoot.y - barOffsetInRoot.y
                        ) {
                            drawLayer(backdropLayer)
                        }
                    }
            )
            // Subtle tint overlay for guaranteed contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = if (isDark) 0.22f else 0.18f
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(fallbackColor)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(width = 1.dp, brush = borderBrush, shape = shape)
        )
    }
}
