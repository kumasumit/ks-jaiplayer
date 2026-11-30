package com.ks.jaiplayer.tvweb

/**
 * The TV's own files and USB drives, through Tizen's file API (privilege filesystem.read). webOS
 * gives a web app no way to list them, so there [available] is false and only links play.
 */
object FileSource {
    val available: Boolean get() = tv == Tv.Tizen

    /** The folders to start from: the TV's media folders and every mounted USB drive. */
    fun roots(texts: Texts, done: (List<TvEntry>) -> Unit) {
        val own = listOf("videos" to "tv.videos", "music" to "tv.music", "downloads" to "tv.downloads")
            .map { (path, key) -> TvEntry(texts.get(key), path, "", isFolder = true) }
        val failed: (dynamic) -> Unit = { done(own) }
        val found: (dynamic) -> Unit = { storages ->
            val drives = storages.unsafeCast<Array<dynamic>>()
                .filter { it.type == "EXTERNAL" && it.state == "MOUNTED" }
                .map {
                    val label = it.label.unsafeCast<String>()
                    TvEntry(texts.get("tv.usb", "name" to label.removePrefix("removable_")), label, "", isFolder = true)
                }
            done(drives + own)
        }
        try {
            tizenApi.filesystem.listStorages(found, failed)
        } catch (e: Throwable) {
            done(own)
        }
    }

    /** What is in the folder [path], or null when it cannot be read. */
    fun list(path: String, done: (List<TvEntry>?) -> Unit) = resolve(path, { done(null) }) { folder ->
        val listed: (dynamic) -> Unit = { files ->
            done(files.unsafeCast<Array<dynamic>>().map { f ->
                val name = f.name.unsafeCast<String>()
                TvEntry(name, "$path/$name", f.toURI().unsafeCast<String>(), f.isDirectory.unsafeCast<Boolean>())
            })
        }
        val failed: (dynamic) -> Unit = { done(null) }
        folder.listFiles(listed, failed)
    }

    fun readText(url: String, done: (String?) -> Unit) = resolve(url, { done(null) }) { file ->
        val read: (dynamic) -> Unit = { text -> done(text.unsafeCast<String>()) }
        val failed: (dynamic) -> Unit = { done(null) }
        file.readAsText(read, failed, "UTF-8")
    }

    private fun resolve(path: String, failed: () -> Unit, found: (dynamic) -> Unit) {
        val ok: (dynamic) -> Unit = { file ->
            try {
                found(file)
            } catch (e: Throwable) {
                failed()
            }
        }
        val no: (dynamic) -> Unit = { failed() }
        try {
            tizenApi.filesystem.resolve(path, ok, no, "r")
        } catch (e: Throwable) {
            failed()
        }
    }
}
