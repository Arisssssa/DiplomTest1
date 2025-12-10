package com.example.diplomtest1

data class SpinnerItem(val id: Int, val name: String) {
    override fun toString(): String = name // важно для отображения в Spinner
}