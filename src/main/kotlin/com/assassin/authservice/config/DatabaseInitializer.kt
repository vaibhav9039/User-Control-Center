package com.assassin.authservice.config

import com.assassin.authservice.identity.repository.TenantRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class DatabaseInitializer(
    private val tenantRepository: TenantRepository,
    private val databaseBootstrap: DatabaseBootstrap,
    private val serviceClientBootstrapProperties: ServiceClientBootstrapProperties
) : ApplicationRunner {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        logger.info("🔧 Checking database initialization...")

        if (!tenantRepository.existsById("*")) {
            logger.warn("⚠️  Wildcard tenant not found. Initializing database...")
            databaseBootstrap.initializeWildcardTenant()
            databaseBootstrap.initializeResourceTypes()
            databaseBootstrap.initializeSuperAdminRole()
            val adminUserId = databaseBootstrap.initializeSuperAdminUser()
            databaseBootstrap.assignSuperAdminRole(adminUserId)
            databaseBootstrap.initializeExpenseServiceRole()
            logger.info("✅ Database initialized successfully")
        } else {
            // Idempotent — safe to call every time: will no-op if role already exists
            databaseBootstrap.initializeExpenseServiceRole()
            logger.info("✅ Wildcard tenant exists. Skipping full initialization.")
        }

        if (serviceClientBootstrapProperties.enabled) {
            databaseBootstrap.bootstrapConfiguredServiceClients(serviceClientBootstrapProperties)
        }
    }
}
