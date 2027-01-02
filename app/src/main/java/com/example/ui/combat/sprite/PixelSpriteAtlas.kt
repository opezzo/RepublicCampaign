package com.example.ui.combat.sprite

import androidx.compose.ui.graphics.ImageBitmap
import com.example.combat.sprite.CharacterAnimState
import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.SpriteRegistry

/**
 * Cached nearest-neighbor HD-2D pixel-art sprite atlas.
 * Each (spriteKey, direction, pose) frame is rasterized at most once into an ARGB ImageBitmap
 * and reused across all frames with zero per-frame bitmap allocations.
 *
 * Future external PNG sprite sheets can replace individual keys directly inside this cache
 * without changing any gameplay or rendering call sites.
 */
object PixelSpriteAtlas {

    private data class CacheKey(
        val spriteKey: String,
        val direction: SpriteDirection,
        val pose: SpritePose,
    )

    private val cache = HashMap<CacheKey, ImageBitmap>(1024)
    private val buffers = HashMap<Pair<Int, Int>, PixelGridBuffer>()

    fun getFrame(
        spriteKey: String,
        direction: SpriteDirection,
        animState: CharacterAnimState,
        frameIndex: Int,
        isFriendly: Boolean,
    ): ImageBitmap {
        val pose = mapStateToPose(animState, frameIndex)
        val key = CacheKey(spriteKey, direction, pose)
        return cache.getOrPut(key) {
            val profile = SpriteRegistry.profileByKey(spriteKey)
            val dims = profile.widthPx to profile.heightPx
            val buffer = buffers.getOrPut(dims) { PixelGridBuffer(profile.widthPx, profile.heightPx) }
            if (isFriendly) {
                CloneSpritePainter.paint(buffer, spriteKey, direction, pose)
            } else {
                EnemySpritePainter.paint(buffer, spriteKey, direction, pose)
            }
            buffer.toImageBitmap()
        }
    }

    internal fun mapStateToPose(state: CharacterAnimState, frameIndex: Int): SpritePose = when (state) {
        CharacterAnimState.IDLE, CharacterAnimState.COMBAT_STANCE -> SpritePose.IDLE
        CharacterAnimState.WALK, CharacterAnimState.ADVANCE,
        CharacterAnimState.RETREAT, CharacterAnimState.RUN -> {
            when (frameIndex % 4) {
                0 -> SpritePose.STRIDE_A
                2 -> SpritePose.STRIDE_B
                else -> SpritePose.IDLE
            }
        }
        CharacterAnimState.ATTACK, CharacterAnimState.SPECIAL_ABILITY,
        CharacterAnimState.ULTIMATE_ABILITY -> {
            if (frameIndex % 2 == 0) SpritePose.ATTACK_A else SpritePose.ATTACK_B
        }
        CharacterAnimState.BLOCK -> SpritePose.BLOCK
        CharacterAnimState.TAKE_DAMAGE, CharacterAnimState.HIT_REACT -> SpritePose.HIT
        CharacterAnimState.DEATH -> if (frameIndex <= 1) SpritePose.DEATH_FALL else SpritePose.DEATH_DOWN
    }

    fun clearCache() {
        cache.clear()
        buffers.clear()
    }
}
