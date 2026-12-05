package com.spacecompany.game

/**
 * Port of lz-string 1.4 (MIT, pieroxy), base64 flavour only: the web game exports and
 * imports its saves with LZString.compressToBase64 / decompressFromBase64.
 */
object LZString {
    private const val KEY = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/="

    fun compressToBase64(input: String): String {
        val res = compress(input, 6) { KEY[it] }
        return when (res.length % 4) {
            1 -> "$res==="
            2 -> "$res=="
            3 -> "$res="
            else -> res
        }
    }

    /** Null when the text is not a valid compressed string. */
    fun decompressFromBase64(input: String): String? {
        if (input.isEmpty()) return null
        return decompress(input.length, 32) { i -> KEY.indexOf(input[i]).let { if (it < 0) 0 else it } }
    }

    private class Writer(val bitsPerChar: Int, val charOf: (Int) -> Char) {
        val out = StringBuilder()
        var value = 0
        var position = 0

        fun bit(b: Int) {
            value = (value shl 1) or b
            if (position == bitsPerChar - 1) {
                position = 0
                out.append(charOf(value))
                value = 0
            } else {
                position++
            }
        }

        /** Writes [count] bits of [v], least significant first. */
        fun bits(v: Int, count: Int) {
            var x = v
            repeat(count) {
                bit(x and 1)
                x = x shr 1
            }
        }
    }

    private fun compress(input: String, bitsPerChar: Int, charOf: (Int) -> Char): String {
        val dictionary = HashMap<String, Int>()
        val toCreate = HashSet<String>()
        var w = ""
        var enlargeIn = 2
        var dictSize = 3
        var numBits = 2
        val wr = Writer(bitsPerChar, charOf)

        fun emit(word: String) {
            if (word in toCreate) {
                val code = word[0].code
                if (code < 256) {
                    wr.bits(0, numBits)
                    wr.bits(code, 8)
                } else {
                    wr.bits(1, numBits)
                    wr.bits(code, 16)
                }
                enlargeIn--
                if (enlargeIn == 0) {
                    enlargeIn = 1 shl numBits
                    numBits++
                }
                toCreate.remove(word)
            } else {
                wr.bits(dictionary.getValue(word), numBits)
            }
            enlargeIn--
            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
        }

        for (ch in input) {
            val c = ch.toString()
            if (c !in dictionary) {
                dictionary[c] = dictSize++
                toCreate += c
            }
            val wc = w + c
            if (wc in dictionary) {
                w = wc
            } else {
                emit(w)
                dictionary[wc] = dictSize++
                w = c
            }
        }
        if (w.isNotEmpty()) emit(w)

        wr.bits(2, numBits)
        while (true) {
            wr.value = wr.value shl 1
            if (wr.position == bitsPerChar - 1) {
                wr.out.append(charOf(wr.value))
                break
            }
            wr.position++
        }
        return wr.out.toString()
    }

    private fun decompress(length: Int, resetValue: Int, next: (Int) -> Int): String? {
        val dictionary = ArrayList<String>()
        var enlargeIn = 4
        var dictSize = 4
        var numBits = 3
        val result = StringBuilder()
        var value = next(0)
        var position = resetValue
        var index = 1

        fun read(n: Int): Int {
            var bits = 0
            var power = 1
            repeat(n) {
                val resb = value and position
                position = position shr 1
                if (position == 0) {
                    position = resetValue
                    value = if (index < length) next(index) else 0
                    index++
                }
                if (resb > 0) bits = bits or power
                power = power shl 1
            }
            return bits
        }

        repeat(3) { dictionary += "" }
        val first = when (read(2)) {
            0 -> read(8).toChar().toString()
            1 -> read(16).toChar().toString()
            else -> return ""
        }
        dictionary += first
        var w = first
        result.append(first)
        while (true) {
            if (index > length) return ""
            var c = read(numBits)
            when (c) {
                0, 1 -> {
                    dictionary += read(if (c == 0) 8 else 16).toChar().toString()
                    dictSize++
                    c = dictSize - 1
                    enlargeIn--
                }
                2 -> return result.toString()
            }
            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
            val entry = when {
                c < dictionary.size && dictionary[c].isNotEmpty() -> dictionary[c]
                c == dictSize -> w + w[0]
                else -> return null
            }
            result.append(entry)
            dictionary += w + entry[0]
            dictSize++
            enlargeIn--
            w = entry
            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
        }
    }
}
