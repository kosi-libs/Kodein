package org.kodein.di

import org.kodein.di.bindings.Reference
import org.kodein.di.bindings.StandardScopeRegistry
import org.kodein.di.internal.newConcurrentMap
import org.kodein.di.test.FixMethodOrder
import org.kodein.di.test.MethodSorters
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ObsoleteWorkersApi::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class NativeTests_00_Concurrency {

    private class ContextA
    private class ContextB
    private class ContextC
    private class ContextD

    private class Service(val id: Int)

    @Test
    fun test_00_ConcurrentMapReadWrite() {
        val map = newConcurrentMap<Int, Int>()
        val workerCount = 4
        val iterations = 1_000
        val workers = List(workerCount) { Worker.start() }

        try {
            val futures = workers.mapIndexed { workerIndex, worker ->
                worker.execute(TransferMode.SAFE, { Triple(map, workerIndex, iterations) }) { (sharedMap, idx, count) ->
                    val base = idx * count
                    for (i in 0 until count) {
                        val key = base + i
                        sharedMap[key] = key
                        assertEquals(key, sharedMap[key])
                        if (i % 50 == 0) {
                            // Exercise snapshot iteration concurrently with mutations
                            sharedMap.entries.size
                            sharedMap.keys.size
                            sharedMap.values.size
                        }
                    }
                    true
                }
            }
            futures.forEach { assertTrue(it.result) }
            assertEquals(workerCount * iterations, map.size)
        } finally {
            workers.forEach { it.requestTermination().result }
        }
    }

    @Test
    fun test_01_ConcurrentDITreeCacheResolution() {
        val di = DI {
            for (i in 0 until 200) {
                bindSingleton(tag = "service-$i") { Service(i) }
            }
        }

        val workerCount = 4
        val workers = List(workerCount) { Worker.start() }

        try {
            val futures = workers.mapIndexed { workerIndex, worker ->
                worker.execute(TransferMode.SAFE, { Pair(di, workerIndex) }) { (container, idx) ->
                    val ctx: Any = when (idx % 4) {
                        0 -> ContextA()
                        1 -> ContextB()
                        2 -> ContextC()
                        else -> ContextD()
                    }
                    val direct = container.direct
                    for (round in 0 until 5) {
                        for (i in 0 until 200) {
                            val service = when (ctx) {
                                is ContextA -> direct.on(ctx).instance<Service>(tag = "service-$i")
                                is ContextB -> direct.on(ctx).instance<Service>(tag = "service-$i")
                                is ContextC -> direct.on(ctx).instance<Service>(tag = "service-$i")
                                else -> direct.on(ctx as ContextD).instance<Service>(tag = "service-$i")
                            }
                            assertEquals(i, service.id)
                        }
                    }
                    true
                }
            }
            futures.forEach { assertTrue(it.result) }
        } finally {
            workers.forEach { it.requestTermination().result }
        }
    }

    @Test
    fun test_02_ConcurrentScopeRegistryAccess() {
        val registry = StandardScopeRegistry()
        val workerCount = 4
        val iterations = 500
        val workers = List(workerCount) { Worker.start() }

        try {
            val futures = workers.mapIndexed { workerIndex, worker ->
                worker.execute(TransferMode.SAFE, { Triple(registry, workerIndex, iterations) }) { (reg, idx, count) ->
                    for (i in 0 until count) {
                        val key = "binding-${idx % 2}-$i"
                        val value = reg.getOrCreate(key, sync = true) {
                            val created = "val-$i"
                            Reference(created) { created }
                        }
                        assertEquals("val-$i", value)
                        reg.getOrNull(key)
                        if (i % 50 == 0) {
                            reg.values()
                        }
                    }
                    true
                }
            }
            futures.forEach { assertTrue(it.result) }
            assertEquals(iterations * 2, registry.size)
        } finally {
            workers.forEach { it.requestTermination().result }
            registry.clear()
        }
    }
}
