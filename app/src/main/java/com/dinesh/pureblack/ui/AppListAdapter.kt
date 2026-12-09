package com.dinesh.pureblack.ui

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.dinesh.pureblack.R
import com.dinesh.pureblack.databinding.ItemAppRowBinding
import com.dinesh.pureblack.model.AppMode

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isAutoExcluded: Boolean,
    val mode: AppMode
)

class AppListAdapter(
    private val onModeSelected: (packageName: String, mode: AppMode) -> Unit
) : ListAdapter<AppEntry, AppListAdapter.Holder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemAppRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class Holder(private val binding: ItemAppRowBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppEntry) {
            binding.tvAppLabel.text = item.label
            binding.tvPackageName.text = item.packageName
            binding.ivAppIcon.setImageDrawable(item.icon)
            binding.tvExcludedBadge.visibility = if (item.isAutoExcluded) View.VISIBLE else View.GONE

            binding.toggleMode.clearOnButtonCheckedListeners()
            val checkedId = when (item.mode) {
                AppMode.OFF -> R.id.btnModeOff
                AppMode.PURE_BLACK -> R.id.btnModePure
                AppMode.PURE_BLACK_HAIRLINE -> R.id.btnModeHairline
            }
            binding.toggleMode.check(checkedId)

            binding.toggleMode.addOnButtonCheckedListener { _, id, isChecked ->
                if (!isChecked) return@addOnButtonCheckedListener
                val nextMode = when (id) {
                    R.id.btnModePure -> AppMode.PURE_BLACK
                    R.id.btnModeHairline -> AppMode.PURE_BLACK_HAIRLINE
                    else -> AppMode.OFF
                }
                if (nextMode != item.mode) {
                    onModeSelected(item.packageName, nextMode)
                }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<AppEntry>() {
        override fun areItemsTheSame(oldItem: AppEntry, newItem: AppEntry): Boolean =
            oldItem.packageName == newItem.packageName

        override fun areContentsTheSame(oldItem: AppEntry, newItem: AppEntry): Boolean =
            oldItem.label == newItem.label &&
                oldItem.isAutoExcluded == newItem.isAutoExcluded &&
                oldItem.mode == newItem.mode
    }
}
