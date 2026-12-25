package com.swiftfiles.app.data

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

object DuplicateFinder {
    private const val PREFIX_BYTES = 64 * 1024 // 64 KB fast-path hash
    private const val BUFFER_SIZE = 64 * 1024

    fun findDuplicates(
        root: File,
        minSizeBytes: Long = 1L,
        cancelled: AtomicBoolean = AtomicBoolean(false),
        onProgress: ((String) -> Unit)? = null
    ): List<DuplicateGroup> {
        val bySize = HashMap<Long, MutableList<File>>()
        val stack = ArrayDeque<File>()
        stack.addLast(root)

        onProgress?.invoke("Scanning files...")
        while (stack.isNotEmpty() && !cancelled.get()) {
            val current = stack.removeLast()
            val children = try {
                current.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (cancelled.get()) break
                val name = child.name
                if (child.isDirectory) {
                    if (name == TrashManager.TRASH_DIR_NAME) continue
                    stack.addLast(child)
                } else {
                    val len = child.length()
                    if (len >= minSizeBytes) {
                        bySize.getOrPut(len) { mutableListOf() }.add(child)
                    }
                }
            }
        }
        if (cancelled.get()) return emptyList()

        // Phase 2: partial prefix hash for size collisions
        val prefixCandidates = bySize.values.filter { it.size > 1 }
        val groups = mutableListOf<DuplicateGroup>()

        for (sameSizeFiles in prefixCandidates) {
            if (cancelled.get()) break
            val size = sameSizeFiles.first().length()
            val byPrefix = HashMap<String, MutableList<File>>()
            for (file in sameSizeFiles) {
                if (cancelled.get()) break
                onProgress?.invoke(file.name)
                val prefixHash = computeSha256(file, PREFIX_BYTES) ?: continue
                byPrefix.getOrPut(prefixHash) { mutableListOf() }.add(file)
            }

            for ((prefixHash, prefixMatches) in byPrefix) {
                if (prefixMatches.size <= 1) continue
                if (size <= PREFIX_BYTES) {
                    groups.add(
                        DuplicateGroup(
                            hash = prefixHash,
                            fileSize = size,
                            files = prefixMatches.sortedBy { it.lastModified() }
                                .map { FileItem.fromFile(it) }
                        )
                    )
                } else {
                    // Phase 3: full SHA-256 verification
                    val byFullHash = HashMap<String, MutableList<File>>()
                    for (file in prefixMatches) {
                        if (cancelled.get()) break
                        val fullHash = computeSha256(file, maxBytes = -1) ?: continue
                        byFullHash.getOrPut(fullHash) { mutableListOf() }.add(file)
                    }
                    for ((fullHash, exactMatches) in byFullHash) {
                        if (exactMatches.size > 1) {
                            groups.add(
                                DuplicateGroup(
                                    hash = fullHash,
                                    fileSize = size,
                                    files = exactMatches.sortedBy { it.lastModified() }
                                        .map { FileItem.fromFile(it) }
                                )
                            )
                        }
                    }
                }
            }
        }

        return groups.sortedByDescending { it.wastedBytes }
    }

    internal fun computeSha256(file: File, maxBytes: Int): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(BUFFER_SIZE)
                var remaining = if (maxBytes > 0) maxBytes.toLong() else Long.MAX_VALUE
                while (remaining > 0) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = input.read(buf, 0, toRead)
                    if (n == -1) break
                    digest.update(buf, 0, n)
                    if (maxBytes > 0) remaining -= n
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
