package com.jarvis.ir.ui

object SpeakTurn {
    data class Decision(val stop: Boolean, val resetJump: Boolean, val armedPage: Int)

    fun onMove(armedPage: Int, from: Int, to: Int): Decision {
        if (armedPage == to) {
            return Decision(
                stop = false,
                resetJump = false,
                armedPage = if (from == to) -1 else armedPage,
            )
        }
        if (from != to) {
            return Decision(stop = true, resetJump = armedPage >= 0, armedPage = -1)
        }
        return Decision(stop = false, resetJump = false, armedPage = armedPage)
    }
}
