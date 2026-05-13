package com.assassin.authservice.identity.service

import mu.KotlinLogging
import jakarta.transaction.Transactional
import com.assassin.authservice.config.exception.ResourceNotFoundException
import com.assassin.authservice.identity.dto.UpdateUserProfileDTO
import com.assassin.authservice.identity.dto.UserProfileDTO
import com.assassin.authservice.identity.entity.UserProfile
import com.assassin.authservice.identity.repository.UserProfileRepository
import com.assassin.authservice.identity.repository.UserRepository
import org.springframework.stereotype.Service
import toUserProfile
import toUserProfileDto
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
class UserProfileService(
    private val userProfileRepository: UserProfileRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun updateProfile(userId:UUID, updateUserProfileDTO: UpdateUserProfileDTO): UserProfileDTO {
        val user=userRepository.findById(userId).orElseThrow{
            ResourceNotFoundException("User", userId.toString())
        }

        val updatedUserProfile=updateUserProfileDTO.toUserProfileDto().toUserProfile(user)

        val userProfile=userProfileRepository.findUserProfileByUser(user)
        updatedUserProfile.id=userProfile?.id?:updatedUserProfile.id
        return userProfileRepository.save(updatedUserProfile).toUserProfileDto(user)


    }
    fun getUserProfile(userId:UUID): UserProfileDTO {
        val user = userRepository.findById(userId).orElseThrow {
            ResourceNotFoundException("User", userId.toString())
        }
        return user.profile.toUserProfileDto(user = user)
    }

    fun lookupByEmail(email: String): UserProfileDTO? {
        val user = userRepository.findByEmail(email) ?: return null
        return user.profile.toUserProfileDto(user = user)
    }
}