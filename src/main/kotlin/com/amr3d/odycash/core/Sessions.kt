package com.amr3d.odycash.core

data class Segment(val minutes: Int, val ratePerHour: Long)

object Sessions {
    /** دراعين فردي، ومن threshold (افتراضي ٣) مالتي. */
    fun rate(controllers: Int, single: Long, multi: Long, threshold: Int = 3) =
        if (controllers >= threshold) multi else single
    /** لو عدد الدراعات اتغيّر في النص، الوقت بيتقسّم وكل جزء بسعره. */
    fun cost(segments: List<Segment>): Long = segments.sumOf { (it.ratePerHour * it.minutes + 30) / 60 }
    /** واحد مشي: الحساب لحد دلوقتي على عدد اللاعبين، والكسر على آخر واحد. */
    fun playerShares(total: Long, players: Int): List<Long> = Money.splitEqual(total, players)
}
