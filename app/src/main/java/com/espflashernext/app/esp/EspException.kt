package com.espflashernext.app.esp

import java.io.IOException

open class EspException(message: String, cause: Throwable? = null) : IOException(message, cause)

class EspTimeoutException(message: String) : EspException(message)

class EspCommandException(
    val command: Int,
    val result: Int,
    message: String,
) : EspException(message)

class EspCancelledException : EspException("操作已取消")
