package worddefinition.server

import java.io.File

fun main(args: Array<String>) {
    val webDir = File(args.firstOrNull() ?: "web/dist")
    require(webDir.resolve("index.html").isFile) {
        "No web client in ${webDir.absolutePath}. Build it with: cd web && npm run build"
    }
    val port = freePort()
    println("Word Definition running at http://localhost:$port")
    createServer(DirectoryWebAssets(webDir), port).start(wait = true)
}
