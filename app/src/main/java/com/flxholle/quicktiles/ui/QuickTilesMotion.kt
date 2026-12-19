package com.flxholle.quicktiles.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

/**
 * Lightweight compositor-only tactile 2.5D motion helpers.
 * Strictly animates scale, translation, and alpha — never blurRadius or layout bounds.
 * Honors system reduced-motion setting via ValueAnimator.areAnimatorsEnabled().
 */
object QuickTilesMotion {
    private val decelerate = DecelerateInterpolator()
    private val overshoot = OvershootInterpolator(1.0f)
    private val fastOutSlowIn = FastOutSlowInInterpolator()

    fun isEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                ValueAnimator.areAnimatorsEnabled()
            } catch (_: Throwable) {
                false
            }
        } else {
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachPressFeedback(view: View, pressScale: Float = 0.97f, pressDropDp: Float = 1.5f) {
        val dropPx = pressDropDp * view.resources.displayMetrics.density
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    if (isEnabled()) {
                        v.animate()
                            .scaleX(pressScale)
                            .scaleY(pressScale)
                            .translationY(dropPx)
                            .setDuration(90L)
                            .setInterpolator(decelerate)
                            .start()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    if (isEnabled()) {
                        v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .translationY(0f)
                            .setDuration(140L)
                            .setInterpolator(overshoot)
                            .start()
                    } else {
                        v.scaleX = 1f
                        v.scaleY = 1f
                        v.translationY = 0f
                    }
                }
            }
            false
        }
    }

    fun playTogglePop(iconView: View) {
        iconView.animate().cancel()
        if (!isEnabled()) {
            iconView.scaleX = 1f
            iconView.scaleY = 1f
            return
        }
        iconView.scaleX = 0.86f
        iconView.scaleY = 0.86f
        iconView.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(160L)
            .setInterpolator(fastOutSlowIn)
            .start()
    }

    fun playChipBounce(chipView: View) {
        chipView.animate().cancel()
        if (!isEnabled()) {
            chipView.scaleX = 1f
            chipView.scaleY = 1f
            return
        }
        chipView.scaleX = 0.94f
        chipView.scaleY = 0.94f
        chipView.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(130L)
            .setInterpolator(decelerate)
            .start()
    }

    fun showBanner(banner: View) {
        banner.animate().cancel()
        val slidePx = 40f * banner.resources.displayMetrics.density
        if (!isEnabled()) {
            banner.translationY = 0f
            banner.alpha = 1f
            banner.visibility = View.VISIBLE
            return
        }
        if (banner.visibility != View.VISIBLE) {
            banner.translationY = slidePx
            banner.alpha = 0f
            banner.visibility = View.VISIBLE
        }
        banner.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(fastOutSlowIn)
            .start()
    }

    fun hideBanner(banner: View, onHidden: () -> Unit) {
        banner.animate().cancel()
        if (banner.visibility != View.VISIBLE) {
            onHidden()
            return
        }
        val slidePx = 32f * banner.resources.displayMetrics.density
        if (!isEnabled()) {
            banner.visibility = View.GONE
            banner.translationY = 0f
            banner.alpha = 1f
            onHidden()
            return
        }
        banner.animate()
            .translationY(slidePx)
            .alpha(0f)
            .setDuration(160L)
            .setInterpolator(fastOutSlowIn)
            .withEndAction {
                banner.visibility = View.GONE
                banner.translationY = 0f
                banner.alpha = 1f
                onHidden()
            }
            .start()
    }

    fun playHighlightPulse(view: View) {
        view.animate().cancel()
        if (!isEnabled()) return
        view.animate()
            .alpha(0.55f)
            .setDuration(160L)
            .withEndAction {
                view.animate()
                    .alpha(1f)
                    .setDuration(160L)
                    .withEndAction {
                        view.animate()
                            .alpha(0.55f)
                            .setDuration(160L)
                            .withEndAction {
                                view.animate().alpha(1f).setDuration(160L).start()
                            }
                            .start()
                    }
                    .start()
            }
            .start()
    }
}
