package com.anatomi.app.domain

import com.anatomi.app.data.local.entity.FlashcardProgressEntity
import kotlin.math.max
import kotlin.math.roundToInt

enum class ReviewRating(val quality: Int, val labelTr: String) {
    AGAIN(1, "Tekrar"),
    HARD(3, "Zor"),
    GOOD(4, "İyi"),
    EASY(5, "Kolay")
}

object Sm2Scheduler {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun schedule(
        structureId: String,
        current: FlashcardProgressEntity?,
        rating: ReviewRating,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardProgressEntity {
        val prevEase = current?.easeFactor ?: 2.5f
        val prevInterval = current?.intervalDays ?: 0
        val prevReps = current?.repetitions ?: 0
        val q = rating.quality

        val (newReps, newInterval) = if (q < 3) {
            0 to 1
        } else {
            val reps = prevReps + 1
            val interval = when (reps) {
                1 -> if (rating == ReviewRating.EASY) 4 else 1
                2 -> if (rating == ReviewRating.HARD) 4 else if (rating == ReviewRating.EASY) 10 else 6
                else -> {
                    val modifier = when (rating) {
                        ReviewRating.HARD -> 0.8f
                        ReviewRating.EASY -> 1.3f
                        else -> 1.0f
                    }
                    max(1, (prevInterval * prevEase * modifier).roundToInt())
                }
            }
            reps to interval
        }

        val easeDelta = 0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)
        val newEase = max(1.3f, prevEase + easeDelta)

        return FlashcardProgressEntity(
            structureId = structureId,
            easeFactor = newEase,
            intervalDays = newInterval,
            repetitions = newReps,
            nextReviewAt = if (q < 3) nowMs + 10L * 60L * 1000L else nowMs + newInterval * DAY_MS,
            lastRating = q,
            updatedAt = nowMs
        )
    }

    fun isDue(progress: FlashcardProgressEntity?, nowMs: Long = System.currentTimeMillis()): Boolean {
        return progress == null || progress.nextReviewAt <= nowMs
    }
}
