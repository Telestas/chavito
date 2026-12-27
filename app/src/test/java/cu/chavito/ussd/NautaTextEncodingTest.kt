package cu.chavito.ussd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NautaTextEncodingTest {
    @Test fun encodesTextAndDigitsUsingApkDictionary() {
        assertEquals("59008964", NautaTextEncoding.encode("ab1@"))
        assertEquals("89371537", NautaTextEncoding.encode("10.0"))
        assertEquals("", NautaTextEncoding.encode(""))
    }

    @Test fun rejectsUnsupportedCharacters() {
        assertNull(NautaTextEncoding.encode("usuario+1"))
    }
}
