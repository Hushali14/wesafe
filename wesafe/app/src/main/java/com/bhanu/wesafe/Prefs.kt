package com.bhanu.wesafe

import android.content.Context

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("wesafe", Context.MODE_PRIVATE)

    fun contacts(ctx: Context): List<String> =
        (sp(ctx).getString("contacts", "") ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun setContacts(ctx: Context, numbers: List<String>) {
        sp(ctx).edit().putString("contacts", numbers.joinToString(",")).apply()
    }

    fun scriptUrl(ctx: Context): String = sp(ctx).getString("script_url", "") ?: ""

    fun setScriptUrl(ctx: Context, url: String) {
        sp(ctx).edit().putString("script_url", url.trim()).apply()
    }
}
