package org.kodein.di.internal

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

private class SynchronizedMutableMap<K, V>(
    private val delegate: MutableMap<K, V> = HashMap()
) : MutableMap<K, V> {
    private val lock = SynchronizedObject()

    override val size: Int
        get() = synchronized(lock) { delegate.size }

    override fun isEmpty(): Boolean =
        synchronized(lock) { delegate.isEmpty() }

    override fun containsKey(key: K): Boolean =
        synchronized(lock) { delegate.containsKey(key) }

    override fun containsValue(value: V): Boolean =
        synchronized(lock) { delegate.containsValue(value) }

    override fun get(key: K): V? =
        synchronized(lock) { delegate[key] }

    override fun put(key: K, value: V): V? =
        synchronized(lock) { delegate.put(key, value) }

    override fun remove(key: K): V? =
        synchronized(lock) { delegate.remove(key) }

    override fun putAll(from: Map<out K, V>) {
        val copy = if (from is SynchronizedMutableMap) HashMap(from) else from
        synchronized(lock) { delegate.putAll(copy) }
    }

    override fun clear() {
        synchronized(lock) { delegate.clear() }
    }

    override val keys: MutableSet<K>
        get() = synchronized(lock) { LinkedHashSet(delegate.keys) }

    override val values: MutableCollection<V>
        get() = synchronized(lock) { ArrayList(delegate.values) }

    override val entries: MutableSet<MutableMap.MutableEntry<K, V>>
        get() = synchronized(lock) {
            delegate.entries.mapTo(LinkedHashSet(delegate.size)) { (k, v) ->
                SnapshotEntry(k, v)
            }
        }

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        val snapshot = synchronized(lock) { HashMap(delegate) }
        return snapshot == other
    }

    override fun hashCode(): Int =
        synchronized(lock) { delegate.hashCode() }

    override fun toString(): String =
        synchronized(lock) { delegate.toString() }

    private inner class SnapshotEntry(
        override val key: K,
        private var currentValue: V
    ) : MutableMap.MutableEntry<K, V> {
        override val value: V
            get() = currentValue

        override fun setValue(newValue: V): V {
            val previous = this@SynchronizedMutableMap.put(key, newValue) ?: currentValue
            currentValue = newValue
            return previous
        }

        override fun equals(other: Any?): Boolean =
            other is Map.Entry<*, *> && key == other.key && value == other.value

        override fun hashCode(): Int =
            (key?.hashCode() ?: 0) xor (value?.hashCode() ?: 0)

        override fun toString(): String = "$key=$value"
    }
}

internal actual fun <K, V> newConcurrentMap(): MutableMap<K, V> = SynchronizedMutableMap()
internal actual fun <T> newLinkedList(): MutableList<T> = ArrayList()
internal actual fun <T> newLinkedList(c: Collection<T>): MutableList<T> = ArrayList(c)
