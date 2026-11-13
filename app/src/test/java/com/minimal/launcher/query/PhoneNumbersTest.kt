package com.minimal.launcher.query

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test fun israeliLocal() {
        assertEquals("972521234567", PhoneNumbers.toInternational("052-123-4567", "972"))
        assertEquals("972521234567", PhoneNumbers.toInternational("0521234567", "972"))
    }

    @Test fun alreadyInternational() {
        assertEquals("972521234567", PhoneNumbers.toInternational("+972 52 123 4567", "1"))
        assertEquals("972521234567", PhoneNumbers.toInternational("00972521234567", null))
    }

    @Test fun northAmerica() {
        assertEquals("12125551234", PhoneNumbers.toInternational("(212) 555-1234", "1"))
    }

    @Test fun tooShort() {
        assertNull(PhoneNumbers.toInternational("123", "972"))
    }

    @Test fun callingCode() {
        assertEquals("972", PhoneNumbers.callingCode("IL"))
        assertNull(PhoneNumbers.callingCode("zz"))
        assertNull(PhoneNumbers.callingCode(null))
    }
}
