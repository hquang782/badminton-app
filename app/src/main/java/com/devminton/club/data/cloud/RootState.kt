package com.devminton.club.data.cloud

/** A Firestore result; an empty one only proves something is missing when it came [fromServer]. */
data class Loaded<out T>(val value: T, val fromServer: Boolean)

/** Which part of the app to show. */
sealed interface RootState {
    data object Loading : RootState
    data object SignedOut : RootState
    data object NeedsProfile : RootState
    data object NoClub : RootState
    data class InClub(val clubId: String) : RootState
}

/** Null [profile] or [clubs] means nothing has arrived yet; [selected] is the club last opened on this phone. */
fun rootState(
    authReady: Boolean,
    uid: String?,
    profile: Loaded<UserProfile?>?,
    clubs: Loaded<List<ClubInfo>>?,
    selected: String?,
): RootState {
    if (!authReady) return RootState.Loading
    if (uid == null) return RootState.SignedOut
    if (profile == null) return RootState.Loading
    if (profile.value == null) return if (profile.fromServer) RootState.NeedsProfile else RootState.Loading
    if (clubs == null) return RootState.Loading
    clubs.value.firstOrNull { it.id == selected }?.let { return RootState.InClub(it.id) }
    if (selected != null && !clubs.fromServer) return RootState.Loading
    val first = clubs.value.minByOrNull { it.name }
        ?: return if (clubs.fromServer) RootState.NoClub else RootState.Loading
    return RootState.InClub(first.id)
}
