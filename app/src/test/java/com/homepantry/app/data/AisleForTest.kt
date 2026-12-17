package com.homepantry.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-JVM tests for the keyword-based aisle guesser used when adding grocery items. */
class AisleForTest {

    @Test
    fun `dairy keywords land in Dairy`() {
        for (name in listOf("Milk", "Butter", "Cream", "Paneer", "Curd", "Yogurt", "Cheese", "Ghee")) {
            assertEquals("Dairy", aisleFor(name))
        }
    }

    @Test
    fun `produce keywords land in Produce`() {
        for (name in listOf("Onion", "Tomato", "Ginger", "Garlic", "Coriander", "Potato",
                "Carrot", "Peas", "Spinach", "Cauliflower", "Capsicum", "Cucumber", "Lemon")) {
            assertEquals("Produce", aisleFor(name))
        }
    }

    @Test
    fun `unknown names fall back to Pantry`() {
        for (name in listOf("Basmati rice", "Toor dal", "Cumin seeds", "Garam masala", "Salt")) {
            assertEquals("Pantry", aisleFor(name))
        }
    }

    @Test
    fun `matching is case insensitive`() {
        assertEquals("Dairy", aisleFor("PANEER"))
        assertEquals("Produce", aisleFor("oNiOnS"))
        assertEquals("Pantry", aisleFor("RICE"))
    }

    @Test
    fun `keyword can appear anywhere in the name`() {
        // "Fresh cream" contains "cream", "Chilli powder" contains "chilli".
        assertEquals("Dairy", aisleFor("Fresh cream"))
        assertEquals("Produce", aisleFor("Chilli powder"))
        assertEquals("Produce", aisleFor("Curry leaves"))
    }

    @Test
    fun `spelling variants are covered`() {
        assertEquals("Produce", aisleFor("Green chili"))
        assertEquals("Dairy", aisleFor("Greek yoghurt"))
    }

    @Test
    fun `empty and odd input falls back to Pantry`() {
        assertEquals("Pantry", aisleFor(""))
        assertEquals("Pantry", aisleFor("   "))
        assertEquals("Pantry", aisleFor("123"))
    }
}
