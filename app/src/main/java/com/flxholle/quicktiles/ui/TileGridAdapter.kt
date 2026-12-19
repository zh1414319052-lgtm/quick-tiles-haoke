package com.flxholle.quicktiles.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.flxholle.quicktiles.R

sealed class DashboardItem {
    data class ShizukuPlaque(
        val text: String,
        val ready: Boolean,
    ) : DashboardItem()

    data class SectionHeader(
        val title: String,
    ) : DashboardItem()

    data class TileItem(
        val entry: TileCatalog.TileEntry,
        val title: String,
        val subtitle: String,
        val iconRes: Int,
        val enabled: Boolean,
        val showWarningDot: Boolean,
        val showGear: Boolean,
    ) : DashboardItem()

    data class EmptyState(
        val title: String,
        val summary: String,
    ) : DashboardItem()
}

class TileGridAdapter(
    private val listener: Listener,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    interface Listener {
        fun onShizukuClicked()
        fun onBackupClicked()
        fun onTileClicked(entry: TileCatalog.TileEntry, cardView: View, iconView: View)
        fun onTileLongClicked(entry: TileCatalog.TileEntry)
        fun onTileGearClicked(entry: TileCatalog.TileEntry)
    }

    private val items = ArrayList<DashboardItem>()
    private var highlightKey: String? = null

    fun submitList(newItems: List<DashboardItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun findPositionByKey(key: String): Int {
        return items.indexOfFirst { it is DashboardItem.TileItem && it.entry.key == key }
    }

    fun requestHighlight(key: String) {
        highlightKey = key
        val pos = findPositionByKey(key)
        if (pos >= 0) {
            notifyItemChanged(pos)
        }
    }

    fun getItem(position: Int): DashboardItem = items[position]

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is DashboardItem.ShizukuPlaque -> TYPE_SHIZUKU
        is DashboardItem.SectionHeader -> TYPE_HEADER
        is DashboardItem.TileItem -> TYPE_TILE
        is DashboardItem.EmptyState -> TYPE_EMPTY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_SHIZUKU -> ShizukuHolder(inflater.inflate(R.layout.item_shizuku_plaque, parent, false))
            TYPE_HEADER -> HeaderHolder(inflater.inflate(R.layout.item_section_header, parent, false))
            TYPE_TILE -> TileHolder(inflater.inflate(R.layout.item_tile_25d, parent, false))
            else -> EmptyHolder(inflater.inflate(R.layout.item_empty_state, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is DashboardItem.ShizukuPlaque -> (holder as ShizukuHolder).bind(item, listener)
            is DashboardItem.SectionHeader -> (holder as HeaderHolder).bind(item)
            is DashboardItem.TileItem -> {
                val shouldPulse = item.entry.key == highlightKey
                if (shouldPulse) {
                    highlightKey = null
                }
                (holder as TileHolder).bind(item, shouldPulse, listener)
            }
            is DashboardItem.EmptyState -> (holder as EmptyHolder).bind(item)
        }
    }

    private class ShizukuHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val text: TextView = itemView.findViewById(R.id.shizuku_banner_text)
        private val backupBtn: AppCompatButton = itemView.findViewById(R.id.shizuku_backup_btn)

        init {
            QuickTilesMotion.attachPressFeedback(itemView, 0.985f, 1.0f)
            QuickTilesMotion.attachPressFeedback(backupBtn, 0.95f, 1.0f)
        }

        fun bind(item: DashboardItem.ShizukuPlaque, listener: Listener) {
            text.text = item.text
            itemView.setOnClickListener { listener.onShizukuClicked() }
            backupBtn.setOnClickListener { listener.onBackupClicked() }
        }
    }

    private class HeaderHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val text: TextView = itemView.findViewById(R.id.section_header_text)
        fun bind(item: DashboardItem.SectionHeader) {
            text.text = item.title
        }
    }

    private class EmptyHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.empty_title)
        private val summary: TextView = itemView.findViewById(R.id.empty_summary)
        fun bind(item: DashboardItem.EmptyState) {
            title.text = item.title
            summary.text = item.summary
        }
    }

    private class TileHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: FrameLayout = itemView.findViewById(R.id.tile_card)
        private val iconWell: FrameLayout = itemView.findViewById(R.id.tile_icon_well)
        private val icon: ImageView = itemView.findViewById(R.id.tile_icon)
        private val title: TextView = itemView.findViewById(R.id.tile_title)
        private val subtitle: TextView = itemView.findViewById(R.id.tile_subtitle)
        private val warnDot: ImageView = itemView.findViewById(R.id.tile_warn_dot)
        private val gearBtn: ImageButton = itemView.findViewById(R.id.tile_gear_btn)

        init {
            QuickTilesMotion.attachPressFeedback(card)
        }

        fun bind(item: DashboardItem.TileItem, pulse: Boolean, listener: Listener) {
            val ctx = itemView.context
            card.setBackgroundResource(
                if (item.enabled) R.drawable.bg_25d_pill_active else R.drawable.bg_25d_pill_inactive,
            )
            iconWell.setBackgroundResource(
                if (item.enabled) R.drawable.bg_25d_icon_well_active else R.drawable.bg_25d_icon_well_inactive,
            )
            icon.setImageResource(item.iconRes)
            val iconColor = ContextCompat.getColor(
                ctx,
                if (item.enabled) R.color.icon_on_cobalt else R.color.icon_on_ceramic,
            )
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(iconColor))

            title.text = item.title
            title.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (item.enabled) R.color.text_on_cobalt else R.color.text_primary,
                ),
            )

            subtitle.text = item.subtitle
            subtitle.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (item.enabled) R.color.text_on_cobalt_sub else R.color.text_secondary,
                ),
            )

            warnDot.visibility = if (item.showWarningDot && !item.enabled) View.VISIBLE else View.GONE

            if (item.showGear) {
                gearBtn.visibility = View.VISIBLE
                val gearTint = ContextCompat.getColor(
                    ctx,
                    if (item.enabled) R.color.text_on_cobalt_sub else R.color.text_secondary,
                )
                ImageViewCompat.setImageTintList(gearBtn, ColorStateList.valueOf(gearTint))
                gearBtn.setOnClickListener { listener.onTileGearClicked(item.entry) }
                // Give title breathing room so it never overlaps the gear icon
                (title.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd =
                    (18 * ctx.resources.displayMetrics.density).toInt()
            } else {
                gearBtn.visibility = View.GONE
                gearBtn.setOnClickListener(null)
                (title.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd = 0
            }

            card.setOnClickListener {
                listener.onTileClicked(item.entry, card, icon)
            }
            card.setOnLongClickListener {
                listener.onTileLongClicked(item.entry)
                true
            }

            if (pulse) {
                card.post { QuickTilesMotion.playHighlightPulse(card) }
            }
        }
    }

    companion object {
        const val TYPE_SHIZUKU = 0
        const val TYPE_HEADER = 1
        const val TYPE_TILE = 2
        const val TYPE_EMPTY = 3
    }
}
