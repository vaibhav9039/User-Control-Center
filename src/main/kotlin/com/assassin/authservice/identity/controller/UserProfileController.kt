package com.assassin.authservice.identity.controller

import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import com.assassin.authservice.identity.dto.UpdateUserProfileDTO
import com.assassin.authservice.identity.dto.UserProfileDTO
import com.assassin.authservice.identity.service.UserProfileService
import com.assassin.authservice.security.RequiresPermission
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/profile")
@Tag(name = "User Profile", description = "Manage current user's profile and view own information")
class UserProfileController(val userProfileService: UserProfileService) {

    @PutMapping("/{userId}")
    @RequiresPermission(permissionSlug = "app:user:update", resourceIdParam = "userId")
    fun upsetUserProfile(@Valid @RequestBody userProfileDTO: UpdateUserProfileDTO, @Valid  @PathVariable userId: UUID): ResponseEntity<UserProfileDTO> {
        val userProfile=userProfileService.updateProfile(userId, userProfileDTO)
        return ResponseEntity.ok(userProfile)

    }
    @GetMapping("/{userId}")
    @RequiresPermission(permissionSlug = "app:user:read", resourceIdParam = "userId")
    fun getUserProfile(@PathVariable userId: UUID): ResponseEntity<UserProfileDTO> {
        val userProfile=  userProfileService.getUserProfile(userId)
        return ResponseEntity.ok(userProfile)
    }


    @RequiresPermission(permissionSlug = "app:user:invite")
    @GetMapping("/lookup")
    fun lookupByEmail(@RequestParam email: String): ResponseEntity<UserProfileDTO> {
        val userProfile = userProfileService.lookupByEmail(email)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(userProfile)
    }
}