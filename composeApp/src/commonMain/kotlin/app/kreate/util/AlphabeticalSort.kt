package app.kreate.util

import java.text.Collator


/**
 * Sort by [selector] the way people expect from a dictionary: upper/lower case
 * and accents don't separate words ("Ábaco", "abeja", "Zoo"), and `ñ` goes after `n`
 * in languages that have it. Items without text go last.
 *
 * Plain [sortedBy] compares character codes, which puts "abeja" and "Ábaco" after "Zoo".
 */
fun <T> List<T>.sortedAlphabeticallyBy( selector: (T) -> String? ): List<T> {
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }

    // Keys are computed once per item, it's faster than comparing strings through collator
    return map { item ->
        val text = selector( item )?.trim().orEmpty()
        Triple(item, text.isEmpty(), collator.getCollationKey( text ))
    }.sortedWith(
        compareBy( { it.second }, { it.third } )
    ).map { it.first }
}
