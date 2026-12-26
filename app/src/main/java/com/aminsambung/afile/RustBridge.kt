package com.aminsambung.afile

object RustBridge {
    init {
        System.loadLibrary("afile_core")
    }

    external fun listDir(path: String, showHidden: Boolean, sortBy: Int): String
    external fun getStorageStats(path: String): String
    external fun createDir(path: String): Boolean
    external fun createFile(path: String): Boolean
    external fun renamePath(oldPath: String, newPath: String): Boolean
    external fun deletePath(path: String): Boolean
}
