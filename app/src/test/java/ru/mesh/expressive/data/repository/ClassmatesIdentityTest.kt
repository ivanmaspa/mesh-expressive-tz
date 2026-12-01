package ru.mesh.expressive.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.PersonRatingItem

class ClassmatesIdentityTest {

    @Test
    fun `same firstName with different lastName and ids is not marked as current user`() {
        val currentUser = PersonRatingItem(
            profileId = 1001L,
            gamificationId = "GAMIF_ME",
            firstName = "Александр",
            lastName = "Иванов"
        )
        val namesakeByFirstName = PersonRatingItem(
            profileId = 1002L,
            gamificationId = "GAMIF_OTHER",
            firstName = "Александр",
            lastName = "Петров"
        )
        val fullNamesake = PersonRatingItem(
            profileId = 1003L,
            gamificationId = "GAMIF_FULL_NAMESAKE",
            firstName = "Александр",
            lastName = "Иванов"
        )

        assertTrue(
            isCurrentUserRatingItem(
                item = currentUser,
                myGamifId = "GAMIF_ME",
                myProfileId = 1001L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
        assertFalse(
            isCurrentUserRatingItem(
                item = namesakeByFirstName,
                myGamifId = "GAMIF_ME",
                myProfileId = 1001L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
        assertFalse(
            isCurrentUserRatingItem(
                item = fullNamesake,
                myGamifId = "GAMIF_ME",
                myProfileId = 1001L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
    }

    @Test
    fun `matches by profileId when gamificationId is blank`() {
        val currentUser = PersonRatingItem(
            profileId = 1001L,
            gamificationId = "GAMIF_ME",
            firstName = "Александр",
            lastName = "Иванов"
        )
        val namesake = PersonRatingItem(
            profileId = 1002L,
            gamificationId = "GAMIF_OTHER",
            firstName = "Александр",
            lastName = "Петров"
        )

        assertTrue(
            isCurrentUserRatingItem(
                item = currentUser,
                myGamifId = "",
                myProfileId = 1001L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
        assertFalse(
            isCurrentUserRatingItem(
                item = namesake,
                myGamifId = "",
                myProfileId = 1001L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
    }

    @Test
    fun `fallback to full name only when both ids are unavailable`() {
        val currentUser = PersonRatingItem(
            profileId = 1001L,
            gamificationId = "GAMIF_ME",
            firstName = "Александр",
            lastName = "Иванов"
        )
        val namesakeByFirstName = PersonRatingItem(
            profileId = 1002L,
            gamificationId = "GAMIF_OTHER",
            firstName = "Александр",
            lastName = "Петров"
        )

        assertTrue(
            isCurrentUserRatingItem(
                item = currentUser,
                myGamifId = "",
                myProfileId = 0L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
        assertFalse(
            isCurrentUserRatingItem(
                item = namesakeByFirstName,
                myGamifId = "",
                myProfileId = 0L,
                myFirstName = "Александр",
                myLastName = "Иванов"
            )
        )
    }
}
