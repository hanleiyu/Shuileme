package com.shuileme.app.ui.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RoleColorsTest {
    @Test
    fun leiIsYellow_andMiIsBlue() {
        assertThat(roleColor("蕾")).isEqualTo(Yellow)
        assertThat(roleColor("米")).isEqualTo(Sky)
    }

    @Test
    fun customNameTakesOppositeOfKnownCounterpart() {
        assertThat(roleColor("阿树", "蕾")).isEqualTo(Sky)
        assertThat(roleColor("阿树", "米")).isEqualTo(Yellow)
    }
}
