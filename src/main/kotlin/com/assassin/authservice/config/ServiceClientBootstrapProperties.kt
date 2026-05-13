package com.assassin.authservice.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "bootstrap.service-clients")
class ServiceClientBootstrapProperties {
    var enabled: Boolean = false
    var syncSecretsOnStartup: Boolean = false
    var createdBy: String = "system-bootstrap"
    var clients: MutableList<ServiceClientConfig> = mutableListOf()

    class ServiceClientConfig {
        var clientId: String = ""
        var clientSecret: String = ""
        var name: String = ""
        var description: String? = null
        var tenantId: String? = null
        var roles: MutableList<String> = mutableListOf()
    }
}