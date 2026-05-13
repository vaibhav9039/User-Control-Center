package com.assassin.authservice.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder

@Configuration
class SecurityConfig {
    @Value("\${jwt.private-key-path:classpath:user-service-private-key.pem}")
    lateinit var jwtPrivateKeyPath: String

    @Value("\${jwt.expirationMs:3600000}")
    var jwtExpirationMs: Long = 0

    @Value("\${jwt.refresh-expiration:604800000}")
    var refreshTokenExpirationMs: Long = 0

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder()
    }

}
