package com.example.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.example.domain.engine.LiquidPalette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct particle silhouettes matching Pourly's glossy glass-and-liquid aesthetic.
 */
enum class ParticleShape {
    CONFETTI_RIBBON,
    STAR_SPARKLE,
    LIQUID_DROP,
    GLASS_BUBBLE,
    DIAMOND_SHARD
}

/**
 * Immutable descriptor for one celebratory particle using viewport-relative coordinates
 * so animations scale identically across phones, foldables, and tablets.
 */
data class CelebrationParticle(
    val originXFrac: Float,
    val originYFrac: Float,
    val vxFrac: Float,
    val vyFrac: Float,
    val gravityFrac: Float,
    val drag: Float,
    val swayAmpFrac: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val spawnDelaySec: Float,
    val lifeSec: Float,
    val sizeDp: Float,
    val aspect: Float,
    val rotationDeg: Float,
    val angularVelDeg: Float,
    val flipFreq: Float,
    val flipPhase: Float,
    val twinkleFreq: Float,
    val color: Color,
    val highlightColor: Color,
    val shape: ParticleShape
)

/**
 * Expanding luminous ring fired at celebration peak moments.
 */
data class ShockwaveRing(
    val originXFrac: Float,
    val originYFrac: Float,
    val spawnDelaySec: Float,
    val lifeSec: Float,
    val maxRadiusFrac: Float,
    val strokeWidthDp: Float,
    val color: Color
)

/**
 * Gentle repeating ambient particle shown after the main burst so the Win dialog stays softly festive.
 */
data class AmbientSparkParticle(
    val baseXFrac: Float,
    val startYFrac: Float,
    val driftSpeedYFrac: Float,
    val swayAmpFrac: Float,
    val swayFreq: Float,
    val phase: Float,
    val sizeDp: Float,
    val twinkleFreq: Float,
    val color: Color,
    val shape: ParticleShape
)

data class CelebrationScene(
    val particles: List<CelebrationParticle>,
    val rings: List<ShockwaveRing>,
    val ambient: List<AmbientSparkParticle>,
    val primaryDurationSec: Float,
    val glowColor: Color,
    val secondaryGlowColor: Color
)

data class EvaluatedParticle(
    val xPx: Float,
    val yPx: Float,
    val vxPx: Float,
    val vyPx: Float,
    val alpha: Float,
    val scale: Float,
    val rotationDeg: Float,
    val flipScaleX: Float,
    val twinkle: Float,
    val progress: Float
)

/**
 * Closed-form damped kinematics so particles move identically across 60/90/120Hz displays
 * with zero per-frame state mutation or heap allocation.
 */
object CelebrationPhysics {
    fun evaluate(
        particle: CelebrationParticle,
        elapsedSec: Float,
        widthPx: Float,
        heightPx: Float
    ): EvaluatedParticle? {
        val localT = elapsedSec - particle.spawnDelaySec
        if (localT < 0f || localT >= particle.lifeSec || particle.lifeSec <= 0f) return null

        val p = (localT / particle.lifeSec).coerceIn(0f, 1f)
        val minDim = minOf(widthPx, heightPx).coerceAtLeast(1f)
        val k = particle.drag.coerceAtLeast(0f)

        val dxFrac: Float
        val dyFrac: Float
        val vxFracNow: Float
        val vyFracNow: Float

        if (k > 0.001f) {
            val decay = exp((-k * localT).toDouble()).toFloat()
            val oneMinusDecay = 1f - decay
            val invK = 1f / k
            val terminalV = particle.gravityFrac * invK
            dxFrac = particle.vxFrac * oneMinusDecay * invK
            dyFrac = particle.vyFrac * oneMinusDecay * invK + terminalV * (localT - oneMinusDecay * invK)
            vxFracNow = particle.vxFrac * decay
            vyFracNow = particle.vyFrac * decay + terminalV * oneMinusDecay
        } else {
            dxFrac = particle.vxFrac * localT
            dyFrac = particle.vyFrac * localT + 0.5f * particle.gravityFrac * localT * localT
            vxFracNow = particle.vxFrac
            vyFracNow = particle.vyFrac + particle.gravityFrac * localT
        }

        val sway = sin((localT * particle.swayFreq + particle.swayPhase).toDouble()).toFloat() *
            particle.swayAmpFrac * (0.25f + 0.75f * p)

        val xPx = particle.originXFrac * widthPx + (dxFrac + sway) * minDim
        val yPx = particle.originYFrac * heightPx + dyFrac * heightPx

        // Crisp pop-in followed by soft eased fade-out
        val fadeIn = (p / 0.08f).coerceIn(0f, 1f)
        val fadeOut = when {
            p < 0.62f -> 1f
            else -> {
                val u = ((p - 0.62f) / 0.38f).coerceIn(0f, 1f)
                1f - u * u
            }
        }
        val alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)

        val popScale = when {
            p < 0.12f -> 0.35f + 0.80f * (p / 0.12f)
            p < 0.24f -> 1.15f - 0.15f * ((p - 0.12f) / 0.12f)
            else -> 1f - 0.18f * ((p - 0.24f) / 0.76f)
        }.coerceAtLeast(0.05f)

        val rotationDeg = particle.rotationDeg + particle.angularVelDeg * localT
        val flipScaleX = if (particle.flipFreq > 0f) {
            cos((localT * particle.flipFreq + particle.flipPhase).toDouble()).toFloat()
        } else {
            1f
        }
        val twinkle = if (particle.twinkleFreq > 0f) {
            0.55f + 0.45f * sin((localT * particle.twinkleFreq + particle.swayPhase).toDouble()).toFloat()
        } else {
            1f
        }

        return EvaluatedParticle(
            xPx = xPx,
            yPx = yPx,
            vxPx = vxFracNow * minDim,
            vyPx = vyFracNow * heightPx,
            alpha = alpha,
            scale = popScale,
            rotationDeg = rotationDeg,
            flipScaleX = flipScaleX,
            twinkle = twinkle,
            progress = p
        )
    }

    fun evaluateRingProgress(ring: ShockwaveRing, elapsedSec: Float): Float? {
        val localT = elapsedSec - ring.spawnDelaySec
        if (localT < 0f || localT >= ring.lifeSec || ring.lifeSec <= 0f) return null
        val t = (localT / ring.lifeSec).coerceIn(0f, 1f)
        // Ease-out cubic expansion
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    fun evaluateAmbient(
        p: AmbientSparkParticle,
        elapsedSec: Float,
        widthPx: Float,
        heightPx: Float
    ): Triple<Offset, Float, Float> {
        val rawY = p.startYFrac + p.driftSpeedYFrac * elapsedSec
        val wrappedY = ((rawY % 1.16f) + 1.16f) % 1.16f - 0.08f
        val sway = sin((elapsedSec * p.swayFreq + p.phase).toDouble()).toFloat() * p.swayAmpFrac
        val x = ((p.baseXFrac + sway).coerceIn(0.02f, 0.98f)) * widthPx
        val y = wrappedY * heightPx

        // Soft fade at top and bottom margins
        val edgeFade = when {
            wrappedY < 0.06f -> ((wrappedY + 0.08f) / 0.14f).coerceIn(0f, 1f)
            wrappedY > 0.94f -> ((1.08f - wrappedY) / 0.14f).coerceIn(0f, 1f)
            else -> 1f
        }
        val twinkle = 0.42f + 0.58f * ((sin((elapsedSec * p.twinkleFreq + p.phase).toDouble()).toFloat() + 1f) * 0.5f)
        val alpha = (edgeFade * twinkle).coerceIn(0f, 1f)
        val scale = 0.72f + 0.34f * twinkle
        return Triple(Offset(x, y), alpha, scale)
    }
}

/**
 * Generates rich, choreographed celebration particle scenes tailored to Pourly's liquid palette.
 */
object CelebrationEmitter {
    private val gold = Color(0xFFFFD86B)
    private val warmGold = Color(0xFFFFB733)
    private val champagne = Color(0xFFFFF3C4)
    private val iceWhite = Color(0xFFFFFFFF)
    private val cyanGlow = Color(0xFF56E1FF)

    private fun basePalette(liquidPalette: LiquidPalette, isMilestone: Boolean): List<Pair<Color, Color>> {
        val liquids = liquidPalette.swatches.map { it.hex to it.lightHex }
        val accents = if (isMilestone) {
            listOf(
                gold to champagne,
                warmGold to gold,
                gold to iceWhite,
                champagne to iceWhite,
                cyanGlow to iceWhite
            )
        } else {
            listOf(
                gold to champagne,
                champagne to iceWhite,
                cyanGlow to iceWhite
            )
        }
        return liquids + accents
    }

    /**
     * Immediate full-screen celebratory burst fired over the completed bottles when the final cork pops.
     */
    fun createStageBurst(
        seed: Long,
        isMilestone: Boolean = false,
        liquidPalette: LiquidPalette = LiquidPalette.CLASSIC
    ): CelebrationScene {
        val rng = Random(seed + 101L)
        val palette = basePalette(liquidPalette, isMilestone)
        val particles = ArrayList<CelebrationParticle>(if (isMilestone) 128 else 92)

        // Central luminous fountain burst right over the bottle grid
        val centerCount = if (isMilestone) 64 else 46
        for (i in 0 until centerCount) {
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = 0.42f + rng.nextFloat() * 0.92f
            val (color, hi) = palette[rng.nextInt(palette.size)]
            val shape = when {
                i % 5 == 0 -> ParticleShape.STAR_SPARKLE
                i % 5 == 1 -> ParticleShape.LIQUID_DROP
                i % 5 == 2 -> ParticleShape.DIAMOND_SHARD
                i % 5 == 3 -> ParticleShape.GLASS_BUBBLE
                else -> ParticleShape.CONFETTI_RIBBON
            }
            val isBubble = shape == ParticleShape.GLASS_BUBBLE
            particles += CelebrationParticle(
                originXFrac = 0.50f + (rng.nextFloat() - 0.5f) * 0.24f,
                originYFrac = 0.48f + (rng.nextFloat() - 0.5f) * 0.16f,
                vxFrac = cos(angle) * speed * 0.95f,
                vyFrac = if (isBubble) -kotlin.math.abs(sin(angle)) * speed * 0.48f - 0.22f
                else sin(angle) * speed * 0.58f - 0.30f,
                gravityFrac = if (isBubble) -0.22f else (0.58f + rng.nextFloat() * 0.28f),
                drag = if (isBubble) 1.6f else (1.35f + rng.nextFloat() * 0.65f),
                swayAmpFrac = if (isBubble) 0.045f else 0.028f,
                swayFreq = 3.2f + rng.nextFloat() * 3.8f,
                swayPhase = rng.nextFloat() * 6.28f,
                spawnDelaySec = rng.nextFloat() * 0.16f,
                lifeSec = 1.05f + rng.nextFloat() * 0.55f,
                sizeDp = when (shape) {
                    ParticleShape.STAR_SPARKLE -> 9f + rng.nextFloat() * 8f
                    ParticleShape.GLASS_BUBBLE -> 6f + rng.nextFloat() * 8f
                    ParticleShape.LIQUID_DROP -> 7f + rng.nextFloat() * 5f
                    ParticleShape.DIAMOND_SHARD -> 6.5f + rng.nextFloat() * 5f
                    ParticleShape.CONFETTI_RIBBON -> 8f + rng.nextFloat() * 5.5f
                },
                aspect = 0.42f + rng.nextFloat() * 0.22f,
                rotationDeg = rng.nextFloat() * 360f,
                angularVelDeg = (rng.nextFloat() - 0.5f) * 520f,
                flipFreq = if (shape == ParticleShape.CONFETTI_RIBBON) 5.5f + rng.nextFloat() * 5f else 0f,
                flipPhase = rng.nextFloat() * 6.28f,
                twinkleFreq = if (shape == ParticleShape.STAR_SPARKLE) 10f + rng.nextFloat() * 7f else 0f,
                color = color,
                highlightColor = hi,
                shape = shape
            )
        }

        // Twin quick upward side sprays sweeping in from lower edges
        val sidePerCorner = if (isMilestone) 32 else 23
        listOf(0.06f to 1f, 0.94f to -1f).forEach { (originX, dirX) ->
            for (i in 0 until sidePerCorner) {
                val spreadAngle = (0.34f + rng.nextFloat() * 0.68f) // angled upward inward
                val speed = 0.78f + rng.nextFloat() * 0.85f
                val (color, hi) = palette[rng.nextInt(palette.size)]
                val shape = when (i % 4) {
                    0 -> ParticleShape.CONFETTI_RIBBON
                    1 -> ParticleShape.LIQUID_DROP
                    2 -> ParticleShape.STAR_SPARKLE
                    else -> ParticleShape.DIAMOND_SHARD
                }
                particles += CelebrationParticle(
                    originXFrac = originX,
                    originYFrac = 0.78f + (rng.nextFloat() - 0.5f) * 0.12f,
                    vxFrac = cos(spreadAngle) * speed * dirX * 0.95f,
                    vyFrac = -sin(spreadAngle) * speed * 1.10f,
                    gravityFrac = 0.88f + rng.nextFloat() * 0.30f,
                    drag = 1.25f + rng.nextFloat() * 0.55f,
                    swayAmpFrac = if (shape == ParticleShape.CONFETTI_RIBBON) 0.042f else 0.015f,
                    swayFreq = 4.0f + rng.nextFloat() * 3.5f,
                    swayPhase = rng.nextFloat() * 6.28f,
                    spawnDelaySec = 0.06f + rng.nextFloat() * 0.20f,
                    lifeSec = 1.15f + rng.nextFloat() * 0.45f,
                    sizeDp = if (shape == ParticleShape.CONFETTI_RIBBON) 8.5f + rng.nextFloat() * 5.5f else 6.5f + rng.nextFloat() * 6f,
                    aspect = 0.40f + rng.nextFloat() * 0.22f,
                    rotationDeg = rng.nextFloat() * 360f,
                    angularVelDeg = (rng.nextFloat() - 0.5f) * 620f,
                    flipFreq = if (shape == ParticleShape.CONFETTI_RIBBON) 6.5f + rng.nextFloat() * 4.5f else 0f,
                    flipPhase = rng.nextFloat() * 6.28f,
                    twinkleFreq = if (shape == ParticleShape.STAR_SPARKLE) 11f + rng.nextFloat() * 6f else 0f,
                    color = color,
                    highlightColor = hi,
                    shape = shape
                )
            }
        }

        val rings = listOf(
            ShockwaveRing(
                originXFrac = 0.50f,
                originYFrac = 0.48f,
                spawnDelaySec = 0.0f,
                lifeSec = 0.68f,
                maxRadiusFrac = 0.72f,
                strokeWidthDp = 5.5f,
                color = if (isMilestone) gold else cyanGlow
            ),
            ShockwaveRing(
                originXFrac = 0.50f,
                originYFrac = 0.48f,
                spawnDelaySec = 0.14f,
                lifeSec = 0.74f,
                maxRadiusFrac = 0.90f,
                strokeWidthDp = 3.2f,
                color = champagne
            )
        )

        return CelebrationScene(
            particles = particles,
            rings = rings,
            ambient = emptyList(),
            primaryDurationSec = 1.85f,
            glowColor = if (isMilestone) gold else cyanGlow,
            secondaryGlowColor = liquidPalette.swatch(4).hex
        )
    }

    /**
     * Full-screen multi-wave fireworks & continuous ambient shimmer shown behind and around the Win card.
     */
    fun createWinOverlayScene(
        seed: Long,
        isMilestone: Boolean = false,
        liquidPalette: LiquidPalette = LiquidPalette.CLASSIC
    ): CelebrationScene {
        val rng = Random(seed + 777L)
        val palette = basePalette(liquidPalette, isMilestone)
        val particles = ArrayList<CelebrationParticle>(if (isMilestone) 160 else 118)

        // Wave 1: Radial burst from behind the Win card
        val wave1Count = if (isMilestone) 60 else 44
        for (i in 0 until wave1Count) {
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = 0.48f + rng.nextFloat() * 0.96f
            val (color, hi) = palette[rng.nextInt(palette.size)]
            val shape = when (i % 5) {
                0 -> ParticleShape.STAR_SPARKLE
                1 -> ParticleShape.CONFETTI_RIBBON
                2 -> ParticleShape.LIQUID_DROP
                3 -> ParticleShape.DIAMOND_SHARD
                else -> ParticleShape.GLASS_BUBBLE
            }
            val isBubble = shape == ParticleShape.GLASS_BUBBLE
            particles += CelebrationParticle(
                originXFrac = 0.50f,
                originYFrac = 0.46f,
                vxFrac = cos(angle) * speed * 1.05f,
                vyFrac = if (isBubble) -kotlin.math.abs(sin(angle)) * speed * 0.50f - 0.22f
                else sin(angle) * speed * 0.65f - 0.22f,
                gravityFrac = if (isBubble) -0.22f else (0.50f + rng.nextFloat() * 0.28f),
                drag = if (isBubble) 1.4f else (1.35f + rng.nextFloat() * 0.55f),
                swayAmpFrac = if (shape == ParticleShape.CONFETTI_RIBBON) 0.048f else 0.025f,
                swayFreq = 3.0f + rng.nextFloat() * 3.5f,
                swayPhase = rng.nextFloat() * 6.28f,
                spawnDelaySec = rng.nextFloat() * 0.14f,
                lifeSec = 1.65f + rng.nextFloat() * 0.85f,
                sizeDp = when (shape) {
                    ParticleShape.STAR_SPARKLE -> 9.5f + rng.nextFloat() * 8.5f
                    ParticleShape.CONFETTI_RIBBON -> 8.5f + rng.nextFloat() * 6f
                    ParticleShape.LIQUID_DROP -> 7f + rng.nextFloat() * 5.5f
                    ParticleShape.GLASS_BUBBLE -> 6.5f + rng.nextFloat() * 8.5f
                    ParticleShape.DIAMOND_SHARD -> 6.5f + rng.nextFloat() * 5f
                },
                aspect = 0.38f + rng.nextFloat() * 0.24f,
                rotationDeg = rng.nextFloat() * 360f,
                angularVelDeg = (rng.nextFloat() - 0.5f) * 560f,
                flipFreq = if (shape == ParticleShape.CONFETTI_RIBBON) 5.5f + rng.nextFloat() * 5f else 0f,
                flipPhase = rng.nextFloat() * 6.28f,
                twinkleFreq = if (shape == ParticleShape.STAR_SPARKLE) 9f + rng.nextFloat() * 7f else 0f,
                color = color,
                highlightColor = hi,
                shape = shape
            )
        }

        // Wave 2: Dual staggered confetti cannons launching from lower left & lower right
        val cannonPerSide = if (isMilestone) 38 else 28
        val waves = if (isMilestone) listOf(0.22f, 0.58f) else listOf(0.24f)
        waves.forEachIndexed { waveIdx, baseDelay ->
            listOf(0.04f to 1f, 0.96f to -1f).forEach { (originX, dirX) ->
                val count = if (waveIdx == 0) cannonPerSide else cannonPerSide / 2
                for (i in 0 until count) {
                    val spread = 0.42f + rng.nextFloat() * 0.66f
                    val speed = 0.85f + rng.nextFloat() * 0.92f
                    val (color, hi) = palette[rng.nextInt(palette.size)]
                    val shape = when (i % 4) {
                        0, 1 -> ParticleShape.CONFETTI_RIBBON
                        2 -> ParticleShape.STAR_SPARKLE
                        else -> ParticleShape.LIQUID_DROP
                    }
                    particles += CelebrationParticle(
                        originXFrac = originX,
                        originYFrac = 0.84f + (rng.nextFloat() - 0.5f) * 0.10f,
                        vxFrac = cos(spread) * speed * dirX * 1.05f,
                        vyFrac = -sin(spread) * speed * 1.15f,
                        gravityFrac = 0.72f + rng.nextFloat() * 0.28f,
                        drag = 1.25f + rng.nextFloat() * 0.45f,
                        swayAmpFrac = if (shape == ParticleShape.CONFETTI_RIBBON) 0.055f else 0.020f,
                        swayFreq = 3.8f + rng.nextFloat() * 3.4f,
                        swayPhase = rng.nextFloat() * 6.28f,
                        spawnDelaySec = baseDelay + rng.nextFloat() * 0.26f,
                        lifeSec = 1.90f + rng.nextFloat() * 0.80f,
                        sizeDp = if (shape == ParticleShape.CONFETTI_RIBBON) 9f + rng.nextFloat() * 5.5f else 7.5f + rng.nextFloat() * 6f,
                        aspect = 0.38f + rng.nextFloat() * 0.24f,
                        rotationDeg = rng.nextFloat() * 360f,
                        angularVelDeg = (rng.nextFloat() - 0.5f) * 640f,
                        flipFreq = if (shape == ParticleShape.CONFETTI_RIBBON) 6.0f + rng.nextFloat() * 5.5f else 0f,
                        flipPhase = rng.nextFloat() * 6.28f,
                        twinkleFreq = if (shape == ParticleShape.STAR_SPARKLE) 10f + rng.nextFloat() * 7f else 0f,
                        color = color,
                        highlightColor = hi,
                        shape = shape
                    )
                }
            }
        }

        // Wave 3: Top gentle celebratory sprinkle drifting down over the whole window
        val sprinkleCount = if (isMilestone) 24 else 18
        for (i in 0 until sprinkleCount) {
            val (color, hi) = palette[rng.nextInt(palette.size)]
            val shape = if (i % 3 == 0) ParticleShape.STAR_SPARKLE else ParticleShape.CONFETTI_RIBBON
            particles += CelebrationParticle(
                originXFrac = 0.08f + rng.nextFloat() * 0.84f,
                originYFrac = -0.04f - rng.nextFloat() * 0.08f,
                vxFrac = (rng.nextFloat() - 0.5f) * 0.14f,
                vyFrac = 0.18f + rng.nextFloat() * 0.18f,
                gravityFrac = 0.16f + rng.nextFloat() * 0.10f,
                drag = 0.8f,
                swayAmpFrac = 0.055f + rng.nextFloat() * 0.03f,
                swayFreq = 2.4f + rng.nextFloat() * 2.2f,
                swayPhase = rng.nextFloat() * 6.28f,
                spawnDelaySec = 0.18f + rng.nextFloat() * 0.90f,
                lifeSec = 2.40f + rng.nextFloat() * 0.90f,
                sizeDp = 7.5f + rng.nextFloat() * 5f,
                aspect = 0.40f + rng.nextFloat() * 0.22f,
                rotationDeg = rng.nextFloat() * 360f,
                angularVelDeg = (rng.nextFloat() - 0.5f) * 320f,
                flipFreq = if (shape == ParticleShape.CONFETTI_RIBBON) 4.2f + rng.nextFloat() * 3.8f else 0f,
                flipPhase = rng.nextFloat() * 6.28f,
                twinkleFreq = if (shape == ParticleShape.STAR_SPARKLE) 7f + rng.nextFloat() * 5f else 0f,
                color = color,
                highlightColor = hi,
                shape = shape
            )
        }

        val rings = buildList {
            add(
                ShockwaveRing(
                    originXFrac = 0.50f,
                    originYFrac = 0.46f,
                    spawnDelaySec = 0.0f,
                    lifeSec = 0.78f,
                    maxRadiusFrac = 0.80f,
                    strokeWidthDp = 5.0f,
                    color = if (isMilestone) gold else cyanGlow
                )
            )
            add(
                ShockwaveRing(
                    originXFrac = 0.50f,
                    originYFrac = 0.46f,
                    spawnDelaySec = 0.18f,
                    lifeSec = 0.86f,
                    maxRadiusFrac = 1.02f,
                    strokeWidthDp = 3.0f,
                    color = champagne
                )
            )
            if (isMilestone) {
                add(
                    ShockwaveRing(
                        originXFrac = 0.50f,
                        originYFrac = 0.46f,
                        spawnDelaySec = 0.42f,
                        lifeSec = 0.92f,
                        maxRadiusFrac = 1.15f,
                        strokeWidthDp = 2.6f,
                        color = warmGold
                    )
                )
            }
        }

        // Gentle continuous ambient floaters (rising glass bubbles + twinkling stars)
        val ambientCount = if (isMilestone) 28 else 20
        val ambient = List(ambientCount) { i ->
            val (color, _) = palette[rng.nextInt(palette.size)]
            val isBubble = i % 2 == 0
            AmbientSparkParticle(
                baseXFrac = 0.05f + rng.nextFloat() * 0.90f,
                startYFrac = rng.nextFloat() * 1.10f,
                driftSpeedYFrac = if (isBubble) -(0.045f + rng.nextFloat() * 0.050f) else (0.015f + rng.nextFloat() * 0.025f),
                swayAmpFrac = 0.022f + rng.nextFloat() * 0.026f,
                swayFreq = 1.1f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * 6.28f,
                sizeDp = if (isBubble) 5.5f + rng.nextFloat() * 7.5f else 5.5f + rng.nextFloat() * 5.5f,
                twinkleFreq = 2.4f + rng.nextFloat() * 3.0f,
                color = if (isBubble) color else (if (rng.nextBoolean()) gold else champagne),
                shape = if (isBubble) ParticleShape.GLASS_BUBBLE else ParticleShape.STAR_SPARKLE
            )
        }

        return CelebrationScene(
            particles = particles,
            rings = rings,
            ambient = ambient,
            primaryDurationSec = 3.60f,
            glowColor = if (isMilestone) gold else cyanGlow,
            secondaryGlowColor = if (isMilestone) liquidPalette.swatch(6).hex else liquidPalette.swatch(4).hex
        )
    }
}

/**
 * Full-screen celebratory particle renderer powered by a single monotonic `withFrameNanos` clock.
 * Respects `reduceMotion` by rendering nothing when motion reduction is enabled.
 */
@Composable
fun CelebrationParticlesOverlay(
    scene: CelebrationScene,
    playKey: Any?,
    loopAmbient: Boolean,
    showCenterGlow: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (reduceMotion) return

    var elapsedSec by remember(playKey) { mutableFloatStateOf(0f) }
    val reusablePath = remember { Path() }

    LaunchedEffect(playKey, loopAmbient) {
        elapsedSec = 0f
        var startNanos = -1L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                elapsedSec = ((nanos - startNanos) / 1_000_000_000.0).toFloat()
            }
            if (!loopAmbient && elapsedSec >= scene.primaryDurationSec) break
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val minDim = minOf(w, h)
        val t = elapsedSec

        // 1. Soft radiant victory glow pulse behind center
        if (showCenterGlow) {
            val burstPulse = if (t < 1.2f) {
                val u = (t / 1.2f).coerceIn(0f, 1f)
                sin(u * PI).toFloat() * 0.28f
            } else {
                0f
            }
            val ambientBreath = 0.08f + 0.04f * sin(t * 2.1).toFloat()
            val glowAlpha = (burstPulse + ambientBreath).coerceIn(0f, 0.36f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        scene.glowColor.copy(alpha = glowAlpha),
                        scene.secondaryGlowColor.copy(alpha = glowAlpha * 0.42f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.46f),
                    radius = minDim * 0.72f
                ),
                radius = minDim * 0.72f,
                center = Offset(w * 0.50f, h * 0.46f)
            )
        }

        // 2. Expanding luminous shockwave rings
        scene.rings.forEach { ring ->
            val progress = CelebrationPhysics.evaluateRingProgress(ring, t) ?: return@forEach
            val alpha = ((1f - progress) * (1f - progress) * 0.78f).coerceIn(0f, 1f)
            val radius = (minDim * ring.maxRadiusFrac * progress).coerceAtLeast(1f)
            val strokePx = ring.strokeWidthDp.dp.toPx() * (1f - progress * 0.65f).coerceAtLeast(0.6f)
            drawCircle(
                color = ring.color.copy(alpha = alpha),
                radius = radius,
                center = Offset(w * ring.originXFrac, h * ring.originYFrac),
                style = Stroke(width = strokePx)
            )
        }

        // 3. Ambient gentle floaters (bubbles & twinkling stars)
        if (loopAmbient && scene.ambient.isNotEmpty()) {
            val ambientFadeIn = (t / 0.55f).coerceIn(0f, 1f)
            scene.ambient.forEach { ap ->
                val (pos, a, sc) = CelebrationPhysics.evaluateAmbient(ap, t, w, h)
                val finalAlpha = (a * ambientFadeIn * (if (ap.shape == ParticleShape.GLASS_BUBBLE) 0.55f else 0.72f))
                    .coerceIn(0f, 1f)
                val szPx = ap.sizeDp.dp.toPx() * sc
                when (ap.shape) {
                    ParticleShape.GLASS_BUBBLE -> drawGlassBubble(pos, szPx, ap.color, finalAlpha)
                    else -> drawStarSparkle(pos, szPx, ap.color, Color.White, finalAlpha, reusablePath)
                }
            }
        }

        // 4. Primary physics-driven celebratory particles
        if (t <= scene.primaryDurationSec) {
            scene.particles.forEach { particle ->
                val ev = CelebrationPhysics.evaluate(particle, t, w, h) ?: return@forEach
                val baseSizePx = particle.sizeDp.dp.toPx() * ev.scale
                val center = Offset(ev.xPx, ev.yPx)

                when (particle.shape) {
                    ParticleShape.CONFETTI_RIBBON -> {
                        val rw = baseSizePx * 1.15f
                        val rh = baseSizePx * particle.aspect
                        val flipX = ev.flipScaleX.let { if (kotlin.math.abs(it) < 0.14f) if (it < 0f) -0.14f else 0.14f else it }
                        val sheenColor = if (ev.flipScaleX >= 0f) particle.color else particle.highlightColor
                        withTransform({
                            translate(left = center.x, top = center.y)
                            rotate(degrees = ev.rotationDeg, pivot = Offset.Zero)
                            scale(scaleX = flipX, scaleY = 1f, pivot = Offset.Zero)
                        }) {
                            drawRoundRect(
                                color = sheenColor.copy(alpha = ev.alpha * 0.94f),
                                topLeft = Offset(-rw * 0.5f, -rh * 0.5f),
                                size = Size(rw, rh),
                                cornerRadius = CornerRadius(rh * 0.35f, rh * 0.35f)
                            )
                            // Crisp foil highlight strip across ribbon
                            drawRoundRect(
                                color = Color.White.copy(alpha = ev.alpha * 0.38f),
                                topLeft = Offset(-rw * 0.42f, -rh * 0.34f),
                                size = Size(rw * 0.84f, rh * 0.28f),
                                cornerRadius = CornerRadius(rh * 0.2f, rh * 0.2f)
                            )
                        }
                    }

                    ParticleShape.STAR_SPARKLE -> {
                        val alpha = (ev.alpha * ev.twinkle).coerceIn(0f, 1f)
                        drawStarSparkle(
                            center = center,
                            radius = baseSizePx * 0.92f,
                            color = particle.color,
                            coreColor = particle.highlightColor,
                            alpha = alpha,
                            path = reusablePath
                        )
                    }

                    ParticleShape.LIQUID_DROP -> {
                        val angleDeg = Math.toDegrees(atan2(ev.vyPx.toDouble(), ev.vxPx.toDouble())).toFloat() + 90f
                        drawLiquidDrop(
                            center = center,
                            sizePx = baseSizePx,
                            angleDeg = angleDeg,
                            color = particle.color,
                            highlightColor = particle.highlightColor,
                            alpha = ev.alpha,
                            path = reusablePath
                        )
                    }

                    ParticleShape.GLASS_BUBBLE -> {
                        drawGlassBubble(
                            center = center,
                            sizePx = baseSizePx * 1.1f,
                            color = particle.color,
                            alpha = ev.alpha * 0.85f
                        )
                    }

                    ParticleShape.DIAMOND_SHARD -> {
                        withTransform({
                            translate(left = center.x, top = center.y)
                            rotate(degrees = ev.rotationDeg, pivot = Offset.Zero)
                        }) {
                            reusablePath.reset()
                            val rx = baseSizePx * 0.42f
                            val ry = baseSizePx * 0.78f
                            reusablePath.moveTo(0f, -ry)
                            reusablePath.lineTo(rx, 0f)
                            reusablePath.lineTo(0f, ry)
                            reusablePath.lineTo(-rx, 0f)
                            reusablePath.close()
                            drawPath(reusablePath, color = particle.color.copy(alpha = ev.alpha * 0.92f))
                            drawPath(
                                reusablePath,
                                color = particle.highlightColor.copy(alpha = ev.alpha * 0.65f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStarSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    coreColor: Color,
    alpha: Float,
    path: Path
) {
    if (alpha <= 0.02f || radius <= 0.5f) return
    val inner = radius * 0.24f

    // Soft outer halo glow
    drawCircle(
        color = color.copy(alpha = alpha * 0.28f),
        radius = radius * 1.05f,
        center = center
    )

    path.reset()
    path.moveTo(center.x, center.y - radius)
    path.quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
    path.quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
    path.quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
    path.quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
    path.close()
    drawPath(path, color = color.copy(alpha = alpha))

    // Bright pinpoint core
    drawCircle(
        color = coreColor.copy(alpha = (alpha * 1.05f).coerceIn(0f, 1f)),
        radius = (radius * 0.24f).coerceAtLeast(1f),
        center = center
    )
}

private fun DrawScope.drawLiquidDrop(
    center: Offset,
    sizePx: Float,
    angleDeg: Float,
    color: Color,
    highlightColor: Color,
    alpha: Float,
    path: Path
) {
    if (alpha <= 0.02f || sizePx <= 0.5f) return
    val r = sizePx * 0.52f
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        path.reset()
        path.moveTo(0f, -r * 1.45f)
        path.cubicTo(r * 0.95f, -r * 0.35f, r * 1.05f, r * 0.85f, 0f, r * 1.0f)
        path.cubicTo(-r * 1.05f, r * 0.85f, -r * 0.95f, -r * 0.35f, 0f, -r * 1.45f)
        path.close()
        drawPath(path, color = color.copy(alpha = alpha * 0.95f))

        // Glossy specular bubble on drop cheek
        drawCircle(
            color = highlightColor.copy(alpha = alpha * 0.82f),
            radius = r * 0.28f,
            center = Offset(-r * 0.28f, r * 0.12f)
        )
    }
}

private fun DrawScope.drawGlassBubble(
    center: Offset,
    sizePx: Float,
    color: Color,
    alpha: Float
) {
    val radius = sizePx * 0.52f
    if (alpha <= 0.02f || radius <= 0.5f) return
    drawCircle(
        color = color.copy(alpha = alpha * 0.20f),
        radius = radius,
        center = center
    )
    drawCircle(
        color = color.copy(alpha = alpha * 0.78f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.4.dp.toPx())
    )
    // Specular curved highlight dot
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.86f),
        radius = (radius * 0.25f).coerceAtLeast(1f),
        center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f)
    )
}
