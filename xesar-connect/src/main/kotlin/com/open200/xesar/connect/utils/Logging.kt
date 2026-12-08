package com.open200.xesar.connect.utils

import org.slf4j.Logger

/*
 * Lazy logging on top of the SLF4J API: the message is only built if the level is enabled.
 * Published, so that they can be used in public inline functions.
 */

@PublishedApi
internal inline fun Logger.trace(message: () -> String) {
    if (isTraceEnabled) trace(message())
}

@PublishedApi
internal inline fun Logger.debug(message: () -> String) {
    if (isDebugEnabled) debug(message())
}

@PublishedApi
internal inline fun Logger.debug(throwable: Throwable?, message: () -> String) {
    if (isDebugEnabled) debug(message(), throwable)
}

@PublishedApi
internal inline fun Logger.info(message: () -> String) {
    if (isInfoEnabled) info(message())
}

@PublishedApi
internal inline fun Logger.warn(message: () -> String) {
    if (isWarnEnabled) warn(message())
}

@PublishedApi
internal inline fun Logger.warn(throwable: Throwable?, message: () -> String) {
    if (isWarnEnabled) warn(message(), throwable)
}

@PublishedApi
internal inline fun Logger.error(message: () -> String) {
    if (isErrorEnabled) error(message())
}

@PublishedApi
internal inline fun Logger.error(throwable: Throwable?, message: () -> String) {
    if (isErrorEnabled) error(message(), throwable)
}
