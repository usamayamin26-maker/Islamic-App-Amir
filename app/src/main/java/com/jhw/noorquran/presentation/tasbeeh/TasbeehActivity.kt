package com.jhw.noorquran.presentation.tasbeeh

import android.app.Dialog
import android.text.TextUtils
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.intuit.sdp.R as SdpR
import com.intuit.ssp.R as SspR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityTasbeehBinding
import com.jhw.noorquran.databinding.ItemSwitchBinding
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.view_models.TasbeehUiState
import com.jhw.noorquran.domain.view_models.TasbeehViewModel
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.name
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setTextIfNew
import com.jhw.noorquran.utils.vibrate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The digital beads: tap the ring. */
class TasbeehActivity : BaseActivity<ActivityTasbeehBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityTasbeehBinding = ActivityTasbeehBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: TasbeehViewModel by viewModel()
    private var dialog: Dialog? = null
    private var shownDhikrs: List<Dhikr> = emptyList()

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_tasbeeh, ::finish)
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_repeat, R.string.tasbeeh_reset) { askForReset() }
        scroll.applyNavigationBarBottomPadding()
        beads.onCounted = ::count
        editButton.onClick { openSheet(viewModel.state.value.selected) }
        vibrationRow.set(R.string.tasbeeh_vibration, R.string.tasbeeh_vibration_hint, 0) {
            viewModel.onVibrationChanged(!viewModel.state.value.isVibrating)
        }
        volumeRow.set(R.string.tasbeeh_volume, R.string.tasbeeh_volume_hint, 1) {
            viewModel.onVolumeKeysChanged(!viewModel.state.value.isOnVolumeKeys)
        }
    }

    private fun ItemSwitchBinding.set(@StringRes title: Int, @StringRes hint: Int, index: Int, onClick: () -> Unit) {
        switchTitle.setText(title)
        switchHint.setText(hint)
        rowSwitch.contentDescription = getString(title)
        root.showAsCardRow(index, 2)
        root.onClick(0, button = resources.getResourceEntryName(title)) { onClick() }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    viewModel.onTimePassed()
                    delay(1_000)
                }
            }
        }
    }

    private fun count() {
        val isTarget = viewModel.onCounted()
        if (viewModel.state.value.isVibrating) vibrate(if (isTarget) TARGET_MS else COUNT_MS)
    }

    // ---- the volume keys ----

    private fun isCounting(keyCode: Int) = viewModel.state.value.isOnVolumeKeys &&
        (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isCounting(keyCode)) return super.onKeyDown(keyCode, event)
        // A key that is held down is one count.
        if (event.repeatCount == 0) count()
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = isCounting(keyCode) || super.onKeyUp(keyCode, event)

    // ---- state ----

    private fun show(state: TasbeehUiState) = with(binding) {
        showChips(state)
        vibrationRow.rowSwitch.isChecked = state.isVibrating
        volumeRow.rowSwitch.isChecked = state.isOnVolumeKeys
        val dhikr = state.selected ?: return@with
        showText(dhikr)
        editButton.text = getString(R.string.tasbeeh_target, formatNumber(dhikr.target))
        beads.show(state.count?.inRound ?: 0, dhikr.target)
        todayLine.setTextIfNew(
            getString(R.string.tasbeeh_today, formatNumber(state.count?.count ?: 0), formatNumber(state.count?.rounds ?: 0))
        )
        state.count?.let { week.show(state.week, it.day) }
    }

    private fun showText(dhikr: Dhikr) = with(binding.dhikrText) {
        if (text.toString() == dhikr.text) return@with
        text = dhikr.text
        val isArabic = dhikr.text.any { it in ARABIC_LETTERS }
        typeface = ResourcesCompat.getFont(context, if (isArabic) R.font.amiri_regular else R.font.manrope_semi_bold)
        textDirection = if (isArabic) TextView.TEXT_DIRECTION_RTL else TextView.TEXT_DIRECTION_FIRST_STRONG
        val size = when {
            dhikr.text.length > LONG -> SspR.dimen._15ssp
            dhikr.text.length > MIDDLE || !isArabic -> SspR.dimen._21ssp
            else -> SspR.dimen._34ssp
        }
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(size))
    }

    /** The chips stay as they are while only the choice changes. */
    private fun showChips(state: TasbeehUiState) = with(binding.chips) {
        val selected = state.dhikrs.indexOfFirst { it.key == state.selected?.key }
        if (shownDhikrs != state.dhikrs) {
            shownDhikrs = state.dhikrs
            removeAllViews()
            state.dhikrs.forEach { dhikr -> addChip(dhikr.name(context)) { viewModel.onDhikrSelected(dhikr) } }
            addChip(getString(R.string.dhikr_add)) { openSheet(null) }
        }
        children.forEachIndexed { index, chip ->
            if (index == selected && !chip.isSelected) bringIntoView(chip as TextView)
            chip.isSelected = index == selected
        }
    }

    /** Posted: a strip that is just being laid out with other chips does not scroll yet. */
    private fun bringIntoView(chip: TextView) = chip.doOnLayout { chip.post { scrollTo(chip) } }

    private fun scrollTo(chip: TextView) {
        binding.chipsScroll.smoothScrollTo(chip.left - (binding.chipsScroll.width - chip.width) / 2, 0)
    }

    private fun LinearLayout.addChip(label: String, onClick: () -> Unit) {
        val chip = TextView(ContextThemeWrapper(context, R.style.Widget_NoorQuran_Chip), null, 0, R.style.Widget_NoorQuran_Chip)
        chip.text = label
        chip.maxWidth = resources.getDimensionPixelSize(SdpR.dimen._150sdp)
        chip.ellipsize = TextUtils.TruncateAt.END
        chip.onClick(0) { onClick() }
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, resources.getDimensionPixelSize(SdpR.dimen._39sdp))
        params.marginStart = resources.getDimensionPixelSize(SdpR.dimen._3sdp)
        params.marginEnd = resources.getDimensionPixelSize(SdpR.dimen._3sdp)
        addView(chip, params)
    }

    // ---- dialogs ----

    private fun askForReset() = showDialog(
        AppDialog.show(
            context = this,
            popup = "tasbeeh_reset",
            title = getString(R.string.tasbeeh_reset_title),
            message = getString(R.string.tasbeeh_reset_message),
            primaryLabel = getString(R.string.tasbeeh_reset),
            secondaryLabel = getString(R.string.action_cancel),
            onPrimary = viewModel::onReset,
        )
    )

    private fun openSheet(dhikr: Dhikr?) {
        val sheet = dhikrSheet(
            context = this,
            dhikr = dhikr,
            onSave = { text, target -> viewModel.onDhikrSaved(dhikr?.key, text, target) },
            onDelete = { dhikr?.let(::askForDelete) },
        )
        sheet.show()
        showDialog(sheet)
    }

    private fun askForDelete(dhikr: Dhikr) = showDialog(
        AppDialog.show(
            context = this,
            popup = "dhikr_delete",
            title = getString(R.string.dhikr_delete_title),
            message = getString(R.string.dhikr_delete_message),
            primaryLabel = getString(R.string.action_delete),
            secondaryLabel = getString(R.string.action_cancel),
            onPrimary = { viewModel.onDhikrDeleted(dhikr.key) },
        )
    )

    private fun showDialog(new: Dialog) {
        dialog?.dismiss()
        dialog = new
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private companion object {
        /** Shorter ones some phones do not bring to the motor. */
        const val COUNT_MS = 25L
        const val TARGET_MS = 250L
        const val MIDDLE = 40
        const val LONG = 90
        val ARABIC_LETTERS = '؀'..'ۿ'
    }
}
