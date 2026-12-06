package com.example

import app.socialpost.android.core.common.UrlValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UrlValidatorUnitTest {
    @Test
    fun acceptsValidHttpsUrls() {
        assertNull(UrlValidator.validateExternalUrl("https://youtube.com/@creator"))
        assertNull(UrlValidator.validateExternalUrl("https://www.tiktok.com/@za_creator"))
        assertNull(UrlValidator.validateExternalUrl("http://alysiumcorp.co.za/portfolio"))
    }

    @Test
    fun rejectsUnsafeSchemesAndLocalHosts() {
        assertNotNull(UrlValidator.validateExternalUrl("javascript:alert(1)"))
        assertNotNull(UrlValidator.validateExternalUrl("file:///etc/passwd"))
        assertNotNull(UrlValidator.validateExternalUrl("data:text/html,<script>"))
        assertNotNull(UrlValidator.validateExternalUrl("http://127.0.0.1:8080/admin"))
        assertNotNull(UrlValidator.validateExternalUrl("https://localhost/test"))
        assertNotNull(UrlValidator.validateExternalUrl("http://169.254.169.254/latest"))
    }
}
