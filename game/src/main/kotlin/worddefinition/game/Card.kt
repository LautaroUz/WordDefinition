package worddefinition.game

/** A word plus its real definition. */
data class Card(val id: String, val word: String, val definition: String)

/** What is wrong with a deck. An empty list means it can be played. */
fun deckProblems(cards: List<Card>, config: GameConfig = GameConfig()): List<String> = buildList {
    cards.groupBy { it.id }.filterValues { it.size > 1 }.keys
        .forEach { add("duplicate id: $it") }
    cards.groupBy { it.word.trim().lowercase() }.filterValues { it.size > 1 }.keys
        .forEach { add("duplicate word: $it") }
    cards.forEach { card ->
        if (card.id.isBlank() || card.word.isBlank() || card.definition.isBlank()) {
            add("empty field in card '${card.id}'")
        } else if (card.definition.contains(card.word.trim(), ignoreCase = true)) {
            add("definition contains its word in card '${card.id}'")
        }
        if (card.definition.length > config.maxDefinitionLength) {
            add("definition too long in card '${card.id}'")
        }
    }
}
