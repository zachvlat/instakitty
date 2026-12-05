package com.zachvlat.instakitty

import com.zachvlat.instakitty.util.InstanceUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstanceUrlTest {

    @Test
    fun acceptsHttpAndHttps() {
        assertEquals("https://kitty.example", InstanceUrl.normalize("kitty.example"))
        assertEquals("https://kitty.example", InstanceUrl.normalize("https://kitty.example/"))
        assertEquals("http://kitty.example", InstanceUrl.normalize("http://kitty.example/"))
        assertEquals(
            "http://kitty.example:8080",
            InstanceUrl.normalize(" http://kitty.example:8080 ")
        )
    }

    @Test
    fun rejectsInvalidAndBlank() {
        assertNull(InstanceUrl.normalize("ftp://kitty.example"))
        assertNull(InstanceUrl.normalize("https://"))
        assertNull(InstanceUrl.normalize(""))
        assertNull(InstanceUrl.normalize("   "))
    }
}
