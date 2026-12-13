package com.open200.xesar.connect.util

import io.kotest.core.annotation.Condition
import io.kotest.core.spec.Spec
import kotlin.reflect.KClass

class EnableTestLocally : Condition {

    override fun evaluate(kclass: KClass<out Spec>): Boolean =
        when {
            System.getenv("CI")?.toBoolean() != true -> true
            else -> false
        }
}
