package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.player.offline.copyToMusicDirectory
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

suspend fun DownloadRecord.saveToDevice(downloads: Path, destination: Path): Path = withContext(Dispatchers.IO) {
    require(isPlayable && destination.isAbsolute)
    val source = Path.of(filePath)
    require(source.isAbsolute && source.parent == downloads && Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS))
    val file = source.toFile()
    require(file.extension.lowercase() in setOf("mp3", "m4a", "flac", "webm", "ogg", "opus", "aac", "wav"))
    check(bytesDownloaded == 0L || file.length() == bytesDownloaded)
    file.copyToMusicDirectory(destination.toFile(), file.name, currentCoroutineContext()).toPath()
}
