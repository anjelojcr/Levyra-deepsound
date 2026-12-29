package com.luc4n3x.levyra.desktop.core.localmusic

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

fun deleteLocalAudioFile(track: LocalTrack, folders: List<LocalFolder>) {
    val path = Path.of(track.path)
    require(path.isAbsolute)
    val folder = checkNotNull(folders.singleOrNull { it.id == track.folderId })
    val root = Path.of(folder.path)
    check(track.available && root.isAbsolute && AudioTagReader.isSupported(path))
    check(path.toRealPath().startsWith(root.toRealPath()))
    val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    check(attributes.isRegularFile && !attributes.isSymbolicLink)
    check(attributes.size() == track.fileSize && attributes.lastModifiedTime().toMillis() == track.modifiedAtMs)
    Files.delete(path)
}
