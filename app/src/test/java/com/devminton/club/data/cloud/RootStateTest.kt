package com.devminton.club.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class RootStateTest {
    private val me = Loaded<UserProfile?>(UserProfile("An"), fromServer = false)
    private val a = ClubInfo("a", "Alpha", "u", "AAAAAA", listOf("u"))
    private val b = ClubInfo("b", "Beta", "u", "BBBBBB", listOf("u"))

    private fun clubs(vararg c: ClubInfo, server: Boolean) = Loaded(c.toList(), server)
    private fun state(clubs: Loaded<List<ClubInfo>>?, selected: String? = null) = rootState(true, "u", me, clubs, selected)

    @Test fun signInComesFirst() {
        assertEquals(RootState.Loading, rootState(false, null, null, null, null))
        assertEquals(RootState.SignedOut, rootState(true, null, null, null, null))
        assertEquals(RootState.Loading, rootState(true, "u", null, null, null))
    }

    @Test fun missingProfileCountsOnlyWhenServerSaysSo() {
        assertEquals(RootState.Loading, rootState(true, "u", Loaded(null, false), null, null))
        assertEquals(RootState.NeedsProfile, rootState(true, "u", Loaded(null, true), null, null))
    }

    @Test fun noClubCountsOnlyWhenServerSaysSo() {
        assertEquals(RootState.Loading, state(null))
        assertEquals(RootState.Loading, state(clubs(server = false)))
        assertEquals(RootState.NoClub, state(clubs(server = true)))
    }

    @Test fun selectedClubOpensEvenOffline() {
        assertEquals(RootState.InClub("b"), state(clubs(a, b, server = false), "b"))
    }

    @Test fun lostClubFallsBackOnlyWhenServerSaysSo() {
        assertEquals(RootState.Loading, state(clubs(b, server = false), "a"))
        assertEquals(RootState.InClub("b"), state(clubs(b, server = true), "a"))
        assertEquals(RootState.NoClub, state(clubs(server = true), "a"))
    }

    @Test fun firstClubByNameWhenNothingSelected() {
        assertEquals(RootState.InClub("a"), state(clubs(b, a, server = false)))
    }

    @Test fun joiningAnotherClubDoesNotSwitch() {
        assertEquals(RootState.InClub("b"), state(clubs(a, b, server = true), "b"))
    }
}
