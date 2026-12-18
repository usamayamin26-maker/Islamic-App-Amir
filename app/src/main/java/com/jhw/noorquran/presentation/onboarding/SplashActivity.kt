package com.jhw.noorquran.presentation.onboarding

import android.annotation.SuppressLint
import android.content.Intent
import android.view.LayoutInflater
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jhw.noorquran.databinding.ActivitySplashBinding
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** The brand for a moment, then the first run or Home. It waits for nothing: Home opens from Room. */
@SuppressLint("CustomSplashScreen")
class SplashActivity : BaseActivity<ActivitySplashBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySplashBinding = ActivitySplashBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val sharedPref: SharedPref by inject()

    override fun setupViews() = with(binding) {
        sky.keepClearOf(splashBrand)
        splashBrand.applyStatusBarTopMargin()
    }

    override fun observeState() {
        // Opened again over a running app, as Play Store's "Open" does: the screen below stays.
        if (!isTaskRoot) {
            finish()
            return
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(SHOWN_MS)
                val next = if (sharedPref.onboardingSeen) MainActivity::class.java else LanguageActivity::class.java
                startActivity(Intent(this@SplashActivity, next))
                finish()
            }
        }
    }

    private companion object {
        const val SHOWN_MS = 900L
    }
}
