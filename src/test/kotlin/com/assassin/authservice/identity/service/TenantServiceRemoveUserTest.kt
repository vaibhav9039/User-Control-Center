package com.assassin.authservice.identity.service

import com.assassin.authservice.config.exception.ResourceNotFoundException
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.permission.service.PrincipalService
import com.assassin.authservice.permission.service.RoleService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.util.UUID

@DisplayName("TenantService — removeUserFromTenant()")
class TenantServiceRemoveUserTest {

    private val tenantRepository     = mockk<TenantRepository>()
    private val userRepository       = mockk<UserRepository>(relaxed = true)
    private val userTenantRepository = mockk<UserTenantRepository>()
    private val roleService          = mockk<RoleService>(relaxed = true)
    private val principalService     = mockk<PrincipalService>(relaxed = true)

    private val tenantService = TenantService(
        tenantRepository, userRepository, userTenantRepository, roleService, principalService
    )

    private val tenantId = "tenant-abc"
    private val userId   = UUID.randomUUID()

    @Nested
    @DisplayName("Happy path")
    inner class HappyPath {

        @Test
        @DisplayName("calls deleteByUserIdAndTenantId when tenant exists")
        fun `calls deleteByUserIdAndTenantId when tenant exists`() {
            every { tenantRepository.existsById(tenantId) } returns true
            every { userTenantRepository.deleteByUserIdAndTenantId(userId, tenantId) } just runs

            tenantService.removeUserFromTenant(tenantId, userId)

            verify(exactly = 1) { userTenantRepository.deleteByUserIdAndTenantId(userId, tenantId) }
        }
    }

    @Nested
    @DisplayName("Tenant not found")
    inner class NotFound {

        @Test
        @DisplayName("throws ResourceNotFoundException when tenant does not exist")
        fun `throws ResourceNotFoundException when tenant does not exist`() {
            every { tenantRepository.existsById("unknown-tenant") } returns false

            assertThatThrownBy { tenantService.removeUserFromTenant("unknown-tenant", userId) }
                .isInstanceOf(ResourceNotFoundException::class.java)
                .hasMessageContaining("unknown-tenant")
        }

        @Test
        @DisplayName("does NOT call deleteByUserIdAndTenantId when tenant not found")
        fun `does NOT call deleteByUserIdAndTenantId when tenant not found`() {
            every { tenantRepository.existsById("unknown-tenant") } returns false

            try {
                tenantService.removeUserFromTenant("unknown-tenant", userId)
            } catch (_: ResourceNotFoundException) {}

            verify(exactly = 0) { userTenantRepository.deleteByUserIdAndTenantId(any(), any()) }
        }
    }
}
