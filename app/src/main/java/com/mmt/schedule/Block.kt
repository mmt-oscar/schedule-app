package com.mmt.schedule

data class Block(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val title: String,
    val notify: Boolean = true
)
