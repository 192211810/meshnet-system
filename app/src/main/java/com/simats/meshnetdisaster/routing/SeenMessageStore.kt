package com.simats.meshnetdisaster.routing

import java.util.Collections
import java.util.LinkedHashMap

class SeenMessageStore(
    private val maxSize: Int = 4000
) {
    private val lru = Collections.synchronizedMap(
        object : LinkedHashMap<String, Boolean>(maxSize, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                return size > maxSize
            }
        }
    )

    fun hasSeen(id: String): Boolean = lru.containsKey(id)

    fun markSeen(id: String) {
        lru[id] = true
    }
}