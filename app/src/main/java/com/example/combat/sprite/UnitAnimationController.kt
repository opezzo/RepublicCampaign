package com.example.combat.sprite

/**
 * Lightweight, allocation-free per-unit animation state machine that synchronizes character
 * facing, animation clips, interruption rules, muzzle flashes, and lightsaber ignition/swing.
 */
class UnitAnimationController(
    val profile: CharacterSpriteProfile,
    initialDirection: SpriteDirection = SpriteDirection.NORTH,
) {
    var state: CharacterAnimState = CharacterAnimState.IDLE
        private set

    var elapsed: Float = 0f
        private set

    var direction: SpriteDirection = initialDirection
        private set

    var muzzleFlashTimer: Float = 0f
        private set

    var saberActiveTarget: Boolean = false
        private set

    /** 0f = fully retracted, 1f = fully ignited (always 0f for non-lightsaber units). */
    var saberProgress: Float = if (profile.hasLightsaber) 0.15f else 0f
        private set

    /** 0f..1f progress of the active directional lightsaber swing arc. */
    var saberSwingProgress: Float = 0f
        private set

    var isBlocking: Boolean = false
        private set

    var isDead: Boolean = false
        private set

    /** Increments on each attack shot so dual-wield weapons alternate barrels cleanly. */
    var attackToggle: Int = 0
        private set

    val currentFrameIndex: Int
        get() {
            val clip = profile.clipFor(state)
            val rawFrame = (elapsed / clip.frameDurationSec).toInt()
            return if (clip.loop) {
                rawFrame % clip.frameCount.coerceAtLeast(1)
            } else {
                rawFrame.coerceIn(0, clip.frameCount - 1)
            }
        }

    val normalizedClipProgress: Float
        get() {
            val clip = profile.clipFor(state)
            return (elapsed / clip.totalDurationSec).coerceIn(0f, 1f)
        }

    val isCurrentClipComplete: Boolean
        get() {
            val clip = profile.clipFor(state)
            return !clip.loop && elapsed >= clip.totalDurationSec
        }

    fun updateDirectionFromVector(dx: Float, dy: Float) {
        if (isDead) return
        direction = SpriteDirection.fromVector(dx, dy, fallback = direction)
    }

    fun updateDirectionFromAngle(angleDeg: Float) {
        if (isDead) return
        direction = SpriteDirection.fromFacingAngleDeg(angleDeg)
    }

    fun triggerLocomotion(newState: CharacterAnimState) {
        if (isDead) return
        val allowed = newState == CharacterAnimState.IDLE ||
            newState == CharacterAnimState.COMBAT_STANCE ||
            newState == CharacterAnimState.WALK ||
            newState == CharacterAnimState.ADVANCE ||
            newState == CharacterAnimState.RETREAT ||
            newState == CharacterAnimState.RUN
        if (!allowed) return
        if (state == newState) return

        // Do not clobber active non-looping action clips (attack/hit/block/ability)
        val currentClip = profile.clipFor(state)
        if (!currentClip.loop && elapsed < currentClip.totalDurationSec) return

        state = newState
        elapsed = 0f
        isBlocking = false
    }

    fun triggerAttack(withMuzzleFlash: Boolean = true) {
        if (isDead) return
        if (state == CharacterAnimState.SPECIAL_ABILITY || state == CharacterAnimState.ULTIMATE_ABILITY) {
            if (!isCurrentClipComplete) return
        }
        state = CharacterAnimState.ATTACK
        elapsed = 0f
        attackToggle = (attackToggle + 1) % 4
        if (withMuzzleFlash && !profile.hasLightsaber) {
            muzzleFlashTimer = when (profile.weaponKind) {
                WeaponVisualKind.Z6_ROTARY -> 0.08f
                WeaponVisualKind.PLX1_LAUNCHER, WeaponVisualKind.AAT_CANNON, WeaponVisualKind.SPIDER_LASER -> 0.16f
                WeaponVisualKind.DC15X_SNIPER -> 0.14f
                else -> 0.10f
            }
        }
        if (profile.hasLightsaber) {
            saberActiveTarget = true
            saberSwingProgress = 0.01f
        }
    }

    fun triggerSpecialAbility() {
        if (isDead) return
        state = CharacterAnimState.SPECIAL_ABILITY
        elapsed = 0f
        if (profile.hasLightsaber) {
            saberActiveTarget = true
            saberSwingProgress = 0.01f
        } else {
            muzzleFlashTimer = 0.18f
        }
    }

    fun triggerUltimateAbility() {
        if (isDead) return
        state = CharacterAnimState.ULTIMATE_ABILITY
        elapsed = 0f
        if (profile.hasLightsaber) {
            saberActiveTarget = true
            saberSwingProgress = 0.01f
        } else {
            muzzleFlashTimer = 0.22f
        }
    }

    fun triggerBlock() {
        if (isDead) return
        if (state.priority > CharacterAnimState.BLOCK.priority && !isCurrentClipComplete) return
        state = CharacterAnimState.BLOCK
        elapsed = 0f
        isBlocking = true
        if (profile.hasLightsaber) {
            saberActiveTarget = true
        }
    }

    fun triggerDamage(heavy: Boolean = false) {
        if (isDead) return
        val target = if (heavy) CharacterAnimState.HIT_REACT else CharacterAnimState.TAKE_DAMAGE
        val currentClip = profile.clipFor(state)
        val canInterrupt = currentClip.loop || state.isInterruptible || isCurrentClipComplete ||
            (heavy && state != CharacterAnimState.ULTIMATE_ABILITY)
        if (!canInterrupt) return
        state = target
        elapsed = 0f
        isBlocking = false
    }

    fun triggerDeath() {
        if (isDead) return
        isDead = true
        state = CharacterAnimState.DEATH
        elapsed = 0f
        isBlocking = false
        muzzleFlashTimer = 0f
        saberActiveTarget = false
    }

    fun setEngaged(engaged: Boolean) {
        if (profile.hasLightsaber && !isDead) {
            saberActiveTarget = engaged
        }
    }

    fun advance(dt: Float, fallbackLocomotion: CharacterAnimState = CharacterAnimState.COMBAT_STANCE) {
        val safeDt = dt.coerceAtLeast(0f)
        elapsed += safeDt
        if (muzzleFlashTimer > 0f) {
            muzzleFlashTimer = (muzzleFlashTimer - safeDt).coerceAtLeast(0f)
        }

        // Lightsaber ignition/retraction and swing arc advancement (strictly saber units only)
        if (profile.hasLightsaber) {
            val spec = profile.lightsaberSpec!!
            val target = if (saberActiveTarget && !isDead) 1f else 0f
            val rate = if (target > saberProgress) {
                1f / spec.ignitionDurationSec.coerceAtLeast(0.05f)
            } else {
                1f / spec.retractionDurationSec.coerceAtLeast(0.05f)
            }
            saberProgress = when {
                target > saberProgress -> (saberProgress + rate * safeDt).coerceAtMost(target)
                target < saberProgress -> (saberProgress - rate * safeDt).coerceAtLeast(target)
                else -> target
            }

            if (saberSwingProgress > 0f) {
                val swingDur = if (state == CharacterAnimState.SPECIAL_ABILITY || state == CharacterAnimState.ULTIMATE_ABILITY) 0.34f else 0.24f
                saberSwingProgress += safeDt / swingDur
                if (saberSwingProgress >= 1f) {
                    saberSwingProgress = 0f
                }
            }
        } else {
            saberProgress = 0f
            saberSwingProgress = 0f
        }

        if (!isDead) {
            val clip = profile.clipFor(state)
            if (!clip.loop && elapsed >= clip.totalDurationSec) {
                isBlocking = false
                state = fallbackLocomotion
                elapsed = 0f
            }
        }
    }
}
