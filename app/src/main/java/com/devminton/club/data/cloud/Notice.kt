package com.devminton.club.data.cloud

/** A toast that waits until the screen can show it; [onShown] runs after it did. */
class Notice(val text: String, val onShown: () -> Unit = {})
