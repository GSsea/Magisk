package com.topjohnwu.magisk.ui.superuser

import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import androidx.databinding.Bindable
import com.topjohnwu.magisk.BR
import com.topjohnwu.magisk.R
import com.topjohnwu.magisk.databinding.DiffItem
import com.topjohnwu.magisk.databinding.ObservableRvItem
import com.topjohnwu.magisk.databinding.set

class AppListRvItem(
    private val viewModel: AppListViewModel,
    val info: ApplicationInfo,
    val label: String,
    val icon: Drawable,
    enabled: Boolean
) : ObservableRvItem(), DiffItem<AppListRvItem> {

    override val layoutRes = R.layout.item_app_list_md2

    val packageName get() = info.packageName
    val uid get() = info.uid
    val isSystem get() = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0

    private var _enabled = enabled

    @get:Bindable
    var isEnabled: Boolean
        get() = _enabled
        set(value) = set(value, _enabled, { _enabled = it }, BR.enabled) {
            viewModel.onPolicyChanged(this, value)
        }

    fun setEnabledSilently(value: Boolean) {
        set(value, _enabled, { _enabled = it }, BR.enabled)
    }

    override fun itemSameAs(other: AppListRvItem) = packageName == other.packageName

    override fun contentSameAs(other: AppListRvItem) = _enabled == other._enabled
}
