package worddefinition.server

import java.io.File

/** Where the built web client comes from. Android reads its assets, the desktop a directory. */
fun interface WebAssets {
    /** The bytes of a file such as `assets/app.js`, or null if there is no such file. */
    fun read(path: String): ByteArray?
}

/** False for any path that could leave the client's folder. */
fun isSafeAssetPath(path: String): Boolean =
    path.isNotEmpty() && !path.startsWith("/") && !path.contains("..") && !path.contains('\\')

class DirectoryWebAssets(private val root: File) : WebAssets {
    override fun read(path: String): ByteArray? {
        if (!isSafeAssetPath(path)) return null
        return root.resolve(path).takeIf { it.isFile }?.readBytes()
    }
}
