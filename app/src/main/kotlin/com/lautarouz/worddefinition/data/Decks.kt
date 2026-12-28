package com.lautarouz.worddefinition.data

import android.content.Context
import java.io.File

/** The decks of this phone: the bundled assets, replaced by saved copies once edited. */
fun deckStore(context: Context): DeckStore {
    val app = context.applicationContext
    return DeckStore(File(app.filesDir, "decks")) { language ->
        app.assets.open("decks/base-$language.json").bufferedReader().use { it.readText() }
    }
}
