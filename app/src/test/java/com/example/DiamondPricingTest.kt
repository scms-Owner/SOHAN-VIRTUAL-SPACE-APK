package com.example

import com.example.data.DiamondPackage
import org.junit.Assert.assertEquals
import org.junit.Test

class DiamondPricingTest {
    @Test
    fun `global margin applies when individual margin disabled`() {
        val pkg = DiamondPackage(
            id = "vb_134_1",
            name = "100 Diamonds",
            diamondQuantity = 100L,
            botxCustomerPriceBdt = 252L,
            useIndividualMargin = false,
            individualMarginBdt = 50L
        )
        assertEquals(20L, pkg.effectiveMarginBdt(globalMarginBdt = 20L))
        assertEquals(272L, pkg.computedFinalPriceBdt(globalMarginBdt = 20L))
    }

    @Test
    fun `individual margin overrides global margin when enabled`() {
        val pkg = DiamondPackage(
            id = "vb_134_2",
            name = "500 Diamonds",
            diamondQuantity = 500L,
            botxCustomerPriceBdt = 1200L,
            useIndividualMargin = true,
            individualMarginBdt = 65L
        )
        assertEquals(65L, pkg.effectiveMarginBdt(globalMarginBdt = 20L))
        assertEquals(1265L, pkg.computedFinalPriceBdt(globalMarginBdt = 20L))
    }

    @Test
    fun `negative margins are clamped to zero`() {
        val pkg = DiamondPackage(
            id = "vb_134_3",
            name = "10 Diamonds",
            diamondQuantity = 10L,
            botxCustomerPriceBdt = 25L,
            useIndividualMargin = true,
            individualMarginBdt = -10L
        )
        assertEquals(0L, pkg.effectiveMarginBdt(globalMarginBdt = -5L))
        assertEquals(25L, pkg.computedFinalPriceBdt(globalMarginBdt = -5L))
    }
}
