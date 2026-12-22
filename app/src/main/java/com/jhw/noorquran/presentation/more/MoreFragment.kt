package com.jhw.noorquran.presentation.more

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.FragmentMoreBinding
import com.jhw.noorquran.databinding.ItemAdSlotBinding
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.view_models.MoreViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.AdSlotAdapter
import com.jhw.noorquran.presentation.adapters.Tool
import com.jhw.noorquran.presentation.adapters.ToolAdapter
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visible
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Everything that is not used every hour, in one place. */
class MoreFragment : BaseFragment<FragmentMoreBinding>(), SkyTab {

    /** The header is dark and stays. */
    override val isSkyGone: Boolean = false

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentMoreBinding =
        FragmentMoreBinding::inflate

    private val viewModel: MoreViewModel by viewModel()
    private val screenAds: ScreenAds by inject()

    private val tools = listOf(
        Tool(R.drawable.ic_tool_qibla, R.string.tool_qibla, R.string.tool_qibla_hint, R.drawable.shape_tool_green, Screens::qibla),
        Tool(R.drawable.ic_tool_duas, R.string.tool_duas, R.string.tool_duas_hint, R.drawable.shape_tool_coral, Screens::duas),
        Tool(R.drawable.ic_tool_hadith, R.string.tool_hadith, R.string.tool_hadith_hint, R.drawable.shape_tool_teal, Screens::hadithCollections),
        Tool(R.drawable.ic_tool_names, R.string.tool_names, R.string.tool_names_hint, R.drawable.shape_tool_violet, Screens::names),
        Tool(R.drawable.ic_tool_tasbeeh, R.string.tool_tasbeeh, R.string.tool_tasbeeh_hint, R.drawable.shape_tool_amber, Screens::tasbeeh),
        Tool(R.drawable.ic_tool_calendar, R.string.tool_calendar, R.string.tool_calendar_hint, R.drawable.shape_tool_blue, Screens::calendar, mayFollowAd = true),
        Tool(R.drawable.ic_tool_ramadan, R.string.tool_ramadan, R.string.tool_ramadan_hint, R.drawable.shape_tool_indigo, Screens::ramadan, mayFollowAd = true),
        Tool(R.drawable.ic_tool_zakat, R.string.tool_zakat, R.string.tool_zakat_hint, R.drawable.shape_tool_rose, Screens::zakat, mayFollowAd = true),
        Tool(R.drawable.ic_tool_saved, R.string.tool_saved, R.string.tool_saved_hint, R.drawable.shape_tool_coral, Screens::saved, mayFollowAd = true),
        Tool(R.drawable.ic_tool_goal, R.string.tool_goal, R.string.tool_goal, R.drawable.shape_tool_green, Screens::goal, mayFollowAd = true),
    )
    private val firstTools = ToolAdapter(tools.take(TOOLS_ABOVE_AD), ::open)
    private val moreTools = ToolAdapter(tools.drop(TOOLS_ABOVE_AD), ::open)

    override fun setupViews(): Unit = with(binding) {
        header.root.applyStatusBarTopMargin()
        header.tabTitle.setText(R.string.nav_more)
        with(header.tabAction) {
            setImageResource(R.drawable.ic_settings)
            contentDescription = getString(R.string.action_settings)
            visible()
            expandTouchTarget()
            onClick(button = "settings") { afterAd { Screens.open(requireContext(), Screens.settings(requireContext())) } }
        }
        tools.setHasFixedSize(true)
        tools.itemAnimator = null
        val mid = ItemAdSlotBinding.inflate(layoutInflater, tools, false)
        tools.adapter = ConcatAdapter(firstTools, AdSlotAdapter(mid.root), moreTools)
        (tools.layoutManager as GridLayoutManager).spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (position == TOOLS_ABOVE_AD) 2 else 1
        }
        screenAds.slots(requireActivity(), viewLifecycleOwner, AdPlace.MORE, adSlotTop, mid.adSlotMid, adSlotBottom)
    }

    private fun open(tool: Tool) {
        val open = { Screens.open(requireContext(), tool.screen(requireContext())) }
        if (tool.mayFollowAd) afterAd(open) else open()
    }

    private fun afterAd(action: () -> Unit) =
        screenAds.forward(requireActivity(), AdPlace.MORE) { if (isAdded) action() }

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
        moreTools.hints = mapOf(R.string.tool_goal to text)
    }

    override fun onDestroyView() {
        binding.tools.adapter = null
        super.onDestroyView()
    }

    private companion object {
        /** Whole rows of two; the mid ad slot follows them. */
        const val TOOLS_ABOVE_AD = 6
    }
}
