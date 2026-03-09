package com.simats.meshnetdisaster.network

import android.content.Context
import java.util.UUID

object NodeIdProvider {

    private const val PREF = "mesh_ids"
    private const val KEY_NODE_ID = "node_id"

    fun getOrCreate(context: Context): String {
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val existing = sp.getString(KEY_NODE_ID, null)
        if (!existing.isNullOrBlank()) return existing

        val created = UUID.randomUUID().toString()
        sp.edit().putString(KEY_NODE_ID, created).apply()
        return created
    }
}