package org.kodein.di

import org.kodein.di.test.A
import org.kodein.di.test.B
import org.kodein.di.test.FixMethodOrder
import org.kodein.di.test.MethodSorters
import org.kodein.type.TypeToken
import org.kodein.type.generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Tests_30_KeyHashCode {

    // A key that differs from another only by its argType must not share the same hashCode,
    // otherwise every factory binding of a given return type collides in the container's hash maps.
    @Test
    fun test_00_argTypeIsPartOfHashCode() {
        val base: DI.Key<*, *, *> = DI.Key(TypeToken.Any, TypeToken.Unit, generic<A>(), null)
        val differentArg: DI.Key<*, *, *> = DI.Key(TypeToken.Any, generic<B>(), generic<A>(), null)

        assertNotEquals(base, differentArg)
        assertNotEquals(base.hashCode(), differentArg.hashCode())
    }

    // A key that differs from another only by its contextType must not share the same hashCode.
    @Test
    fun test_01_contextTypeIsPartOfHashCode() {
        val base: DI.Key<*, *, *> = DI.Key(TypeToken.Any, TypeToken.Unit, generic<A>(), null)
        val differentContext: DI.Key<*, *, *> = DI.Key(generic<B>(), TypeToken.Unit, generic<A>(), null)

        assertNotEquals(base, differentContext)
        assertNotEquals(base.hashCode(), differentContext.hashCode())
    }

    // Sanity: equal keys keep equal hashCodes (hashCode contract).
    @Test
    fun test_02_equalKeysShareHashCode() {
        val a: DI.Key<*, *, *> = DI.Key(generic<B>(), generic<B>(), generic<A>(), "tag")
        val b: DI.Key<*, *, *> = DI.Key(generic<B>(), generic<B>(), generic<A>(), "tag")

        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }
}
