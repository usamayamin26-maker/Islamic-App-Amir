package com.jhw.noorquran.presentation.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.RecyclerView
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemOnboardingPageBinding
import com.jhw.noorquran.domain.entities.Prayer

/** Each page under the sky of another prayer. [sunX] and [sunY] are parts of the sky's width and height. */
enum class OnboardingPage(
    val sky: Prayer,
    val sunX: Float,
    val sunY: Float,
    @param:DrawableRes val picture: Int,
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
) {
    READ(Prayer.DHUHR, 0.55f, 0.2f, R.drawable.img_onboarding_read, R.string.onboarding_read_title, R.string.onboarding_read_text),
    PRAYER(Prayer.MAGHRIB, 0.83f, 0.47f, R.drawable.img_onboarding_prayer, R.string.onboarding_prayer_title, R.string.onboarding_prayer_text),
    GOAL(Prayer.ISHA, 0.8f, 0.36f, R.drawable.img_onboarding_goal, R.string.onboarding_goal_title, R.string.onboarding_goal_text),
}

class OnboardingAdapter : RecyclerView.Adapter<OnboardingAdapter.Holder>() {

    override fun getItemCount(): Int = OnboardingPage.entries.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemOnboardingPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(OnboardingPage.entries[position])

    class Holder(private val binding: ItemOnboardingPageBinding) : RecyclerView.ViewHolder(binding.root) {

        init {
            // The picture begins under the top ad; the sky behind both goes up to the edge.
            val picture = binding.pagePicture
            val designTop = (picture.layoutParams as ViewGroup.MarginLayoutParams).topMargin
            val gap = picture.resources.getDimensionPixelSize(SdpR.dimen._14sdp)
            ViewCompat.setOnApplyWindowInsetsListener(picture) { view, insets ->
                val top = maxOf(designTop, insets.getInsets(WindowInsetsCompat.Type.statusBars()).top + gap)
                if ((view.layoutParams as ViewGroup.MarginLayoutParams).topMargin != top) {
                    view.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = top }
                }
                insets
            }
            picture.doOnAttach { ViewCompat.requestApplyInsets(it) }
        }

        fun bind(page: OnboardingPage) = with(binding) {
            pageSky.setSunPlace(page.sunX, page.sunY)
            pageSky.show(page.sky)
            pagePicture.setImageResource(page.picture)
            pageTitle.setText(page.title)
            pageText.setText(page.text)
        }
    }
}
