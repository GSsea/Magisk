package com.topjohnwu.magisk.ui.superuser

import android.annotation.SuppressLint
import android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES
import android.os.Process
import androidx.databinding.Bindable
import androidx.lifecycle.viewModelScope
import com.topjohnwu.magisk.BR
import com.topjohnwu.magisk.arch.AsyncLoadViewModel
import com.topjohnwu.magisk.core.AppContext
import com.topjohnwu.magisk.core.R
import com.topjohnwu.magisk.core.data.magiskdb.PolicyDao
import com.topjohnwu.magisk.core.ktx.getLabel
import com.topjohnwu.magisk.core.model.su.SuPolicy
import com.topjohnwu.magisk.databinding.filterList
import com.topjohnwu.magisk.databinding.set
import com.topjohnwu.magisk.events.SnackbarEvent
import com.topjohnwu.magisk.utils.asText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class AppListViewModel(
    private val db: PolicyDao
) : AsyncLoadViewModel() {

    var isShowSystem = false
        set(value) {
            field = value
            doQuery(query)
        }

    var query = ""
        set(value) {
            field = value
            doQuery(value)
        }

    val items = filterList<AppListRvItem>(viewModelScope)

    private var allApps: List<AppListRvItem> = emptyList()

    @get:Bindable
    var loading = true
        private set(value) = set(value, field, { field = it }, BR.loading)

    @SuppressLint("InlinedApi")
    override suspend fun doLoadWork() {
        loading = true
        val apps = withContext(Dispatchers.IO) {
            val pm = AppContext.packageManager
            val allowed = db.fetchAll()
                .filter { it.policy == SuPolicy.ALLOW }
                .mapTo(HashSet()) { it.uid }
            pm.getInstalledApplications(MATCH_UNINSTALLED_PACKAGES)
                .asSequence()
                .filter { it.packageName != AppContext.packageName }
                .filter { it.uid >= Process.FIRST_APPLICATION_UID }
                .map { info ->
                    AppListRvItem(
                        this@AppListViewModel,
                        info,
                        info.getLabel(pm),
                        runCatching { info.loadIcon(pm) }.getOrDefault(pm.defaultActivityIcon),
                        info.uid in allowed
                    )
                }
                .sortedWith(compareBy({ it.label.lowercase(Locale.ROOT) }, { it.packageName }))
                .toList()
        }
        allApps = apps
        items.set(apps)
        doQuery(query)
    }

    private fun doQuery(s: String) {
        items.filter {
            (isShowSystem || !it.isSystem) &&
                (it.label.contains(s, true) || it.packageName.contains(s, true))
        }
        loading = false
    }

    fun onPolicyChanged(item: AppListRvItem, enable: Boolean) {
        viewModelScope.launch {
            // until == 0 means the policy never expires
            val policy = SuPolicy(item.uid).apply {
                this.policy = if (enable) SuPolicy.ALLOW else SuPolicy.DENY
                until = 0L
            }
            db.update(policy)
            // Apps sharing the same UID share the same policy
            allApps.forEach {
                if (it !== item && it.uid == item.uid) {
                    it.setEnabledSilently(enable)
                }
            }
            val res = if (enable) R.string.su_snack_grant else R.string.su_snack_deny
            SnackbarEvent(res.asText(item.label)).publish()
        }
    }
}
