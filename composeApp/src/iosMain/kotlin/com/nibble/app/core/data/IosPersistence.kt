package com.nibble.app.core.data

import com.nibble.app.core.data.db.nibbleDb
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile

private fun documentsPath(): String {
    val dirs = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
    return (dirs.firstOrNull() as? String) ?: "."
}

/** Room-backed persistence; migrates the legacy JSON snapshot on first load. */
@OptIn(ExperimentalForeignApi::class)
class IosPersistence : RoomPersistence(
    db = nibbleDb(),
    legacyJson = {
        NSString.stringWithContentsOfFile("${documentsPath()}/nibble_state.json", NSUTF8StringEncoding, null) as String?
    },
    archiveLegacy = {
        val path = "${documentsPath()}/nibble_state.json"
        NSFileManager.defaultManager.moveItemAtPath(path, "$path.bak", null)
    },
)
