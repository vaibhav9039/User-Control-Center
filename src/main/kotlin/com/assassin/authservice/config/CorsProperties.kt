package com.assassin.authservice.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "app.cors")
class CorsProperties {
    var allowedOriginPatterns: MutableList<String> = mutableListOf(
        "http://localhost:*",
        "http://127.0.0.1:*",
        "https://*.amplifyapp.com"
    )
}
