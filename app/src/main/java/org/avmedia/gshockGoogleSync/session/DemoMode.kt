package org.avmedia.gshockGoogleSync.session

/** Demo mode: a fake watch connection for looking at the UI. Its address marks the session. */
object DemoMode {
    const val ADDRESS = "00:00:00:00:00:00"
    const val NAME = "CASIO GBD-200"

    fun isDemo(address: String?): Boolean = address == ADDRESS
}
