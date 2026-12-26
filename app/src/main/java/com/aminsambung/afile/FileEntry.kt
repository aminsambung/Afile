package com.aminsambung.afile

data class FileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val childDirs: Int,
    val childFiles: Int
)
