package com.jhw.noorquran.presentation.more

import android.view.LayoutInflater
import android.view.ViewGroup
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.FragmentMoreBinding
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.view_models.MoreViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.Tool
import com.jhw.noorquran.presentation.adapters.ToolAdapter
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visible
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Everything that is not used every hour, in one place. */
class MoreFragment : BaseFragment<FragmentMoreBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentMoreBinding =
        FragmentMoreBinding::inflate

    private val viewModel: MoreViewModel by viewModel()

    private val tools = listOf(
        Tool(R.drawable.ic_qibla, R.string.tool_qibla, R.string.tool_qibla_hint, R.color.tool_blue, R.color.on_tool_blue, Screens::qibla),
        Tool(R.drawable.ic_dua, R.string.tool_duas, R.string.tool_duas_hint, R.color.tool_peach, R.color.on_tool_peach, Screens::duas),
        Tool(R.drawable.ic_hadith, R.string.tool_hadith, R.string.tool_hadith_hint, R.color.brand_soft, R.color.brand, Screens::hadithCollections),
        Tool(R.drawable.ic_names, R.string.tool_names, R.string.tool_names_hint, R.color.tool_violet, R.color.on_tool_violet, Screens::names),
        Tool(R.drawable.ic_tasbeeh, R.string.tool_tasbeeh, R.string.tool_tasbeeh_hint, R.color.accent_soft, R.color.on_accent_soft, Screens::tasbeeh),
        Tool(R.drawable.ic_calendar, R.string.tool_calendar, R.string.tool_calendar_hint, R.color.tool_blue, R.color.on_tool_blue, Screens::calendar),
        Tool(R.drawable.ic_moon, R.string.tool_ramadan, R.string.tool_ramadan_hint, R.color.tool_violet, R.color.on_tool_violet, Screens::ramadan),
        Tool(R.drawable.ic_zakat, R.string.tool_zakat, R.string.tool_zakat_hint, R.color.brand_soft, R.color.brand, Screens::zakat),
        Tool(R.drawable.ic_bookmark_filled, R.string.tool_saved, R.string.tool_saved_hint, R.color.tool_peach, R.color.on_tool_peach, Screens::saved),
        Tool(R.drawable.ic_check, R.string.tool_goal, R.string.tool_goal, R.color.accent_soft, R.color.on_accent_soft, Screens::goal),
    )
    private val adapter = ToolAdapter(tools) { Screens.open(requireContext(), it.screen(requireContext())) }

    override fun setupViews(): Unit = with(binding) {
        header.root.applyStatusBarTopMargin()
        header.tabTitle.setText(R.string.nav_more)
        with(header.tabAction) {
            setImageResource(R.drawable.ic_settings)
            contentDescription = getString(R.string.action_settings)
            visible()
            expandTouchTarget()
            onClick { Screens.open(requireContext(), Screens.settings(requireContext())) }
        }
        tools.setHasFixedSize(true)
        tools.itemAnimator = null
        tools.adapter = adapter
    }

    override fun observeState() = viewModel.goal.collectState { it?.let(::showGoal) }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun showGoal(goal: DailyGoal) {
        val context = requireContext()
        val text = getString(
            R.string.tool_goal_hint, context.formatNumber(goal.read), context.formatNumber(goal.target)
        )
        adapter.hints = mapOf(R.string.tool_goal to text)
    }

    override fun onDestroyView() {
        binding.tools.adapter = null
        super.onDestroyView()
    }
}
