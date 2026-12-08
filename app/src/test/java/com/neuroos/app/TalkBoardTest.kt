package com.neuroos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkBoardTest {

    @Test
    fun allSevenLifeCategoriesArePopulatedAndUnlocked() {
        assertEquals(7, TalkBoardCatalog.categories.size)
        TalkBoardCatalog.categories.forEach { cat ->
            val cards = TalkBoardCatalog.cardsForCategory(cat.id, AppThemeMode.Kids)
            assertTrue("Category ${cat.id} should have at least 10 cards", cards.size >= 10)
            assertTrue("All AAC cards in ${cat.id} must be unlocked", cards.none { it.isPremium })
            assertTrue("All AAC cards in ${cat.id} need spoken phrases", cards.all { it.spokenPhrase.isNotBlank() })
        }
    }

    @Test
    fun topTenKidAndFamilyFoodAsksIncludeFavorites() {
        val foodWords = TalkBoardCatalog.topFoodCards.map { it.word }
        assertTrue("Expected at least 10 food asks", foodWords.size >= 10)
        listOf(
            "Goldfish Crackers",
            "Chips",
            "Mac and Cheese",
            "Hot Noodles",
            "Water",
            "Juice or Milk",
            "Chicken Nuggets",
            "Fruit / Apple",
            "Pizza",
            "Crackers / Pretzels"
        ).forEach { expected ->
            assertTrue("Missing food card: $expected", foodWords.contains(expected))
        }
        // Hot comfort foods show warm steam motion cue
        assertEquals(
            TalkMotionType.Steam,
            TalkBoardCatalog.topFoodCards.first { it.word == "Hot Noodles" }.motion
        )
        assertEquals(
            TalkMotionType.Steam,
            TalkBoardCatalog.topFoodCards.first { it.word == "Mac and Cheese" }.motion
        )
    }

    @Test
    fun askQuestionOpensCaregiverHelperWithFollowUpOptionsAndTopics() {
        val askCard = TalkBoardCatalog.quickCoreCards.first { it.id == "qc_question" }
        assertTrue(askCard.opensQuestions)
        assertEquals(TalkMotionType.Tilt, askCard.motion)
        assertTrue(TalkBoardCatalog.askQuestionCards.size >= 12)
        assertTrue(TalkBoardCatalog.questionTopics.size >= 6)

        val helpCard = TalkBoardCatalog.quickCoreCards.first { it.id == "qc_help" }
        assertEquals(TalkMotionType.Wave, helpCard.motion)
        assertFalse(helpCard.isPremium)
    }

    @Test
    fun repositoryExposesExpandedTalkCatalogAcrossModes() {
        val kidsCards = NeuroRepository.getTalkCards(AppThemeMode.Kids)
        val workCards = NeuroRepository.getTalkCards(AppThemeMode.Work)
        assertTrue(kidsCards.size >= 70)
        assertTrue(workCards.size > kidsCards.size)
        assertEquals(kidsCards.map { it.id }.distinct().size, kidsCards.size)
    }
}
