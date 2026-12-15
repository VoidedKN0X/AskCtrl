package com.vknxworks.askctrl.data.core

/** Small text helpers that behave like Rust's, so the ports give the same results as AskCtrl for Linux. */
internal object Txt {
    /** Rust's char::is_whitespace (Unicode White_Space): thin and no-break spaces too. */
    fun isWs(c: Char): Boolean = Character.isWhitespace(c) || Character.isSpaceChar(c)

    /** Rust's char::is_alphanumeric: letters and any kind of number (², ½…). */
    fun isAlnum(c: Char): Boolean = Character.isLetter(c) || when (Character.getType(c).toByte()) {
        Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
        else -> false
    }

    /** Rust's split_whitespace. */
    fun words(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (c in s) {
            if (isWs(c)) {
                if (cur.isNotEmpty()) {
                    out += cur.toString()
                    cur.clear()
                }
            } else {
                cur.append(c)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }
}
