import com.assassin.authservice.identity.dto.UpdateUserProfileDTO
import com.assassin.authservice.identity.dto.UserProfileDTO
import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserProfile

fun UserProfile?.toUserProfileDto(user: User?): UserProfileDTO {
    return UserProfileDTO(
        lastName = this?.lastName,
        firstName = this?.firstName,
        address = this?.address,
        phoneNumber = this?.phoneNumber,
        email = user?.email
    )
}
fun UpdateUserProfileDTO?.toUserProfileDto(): UserProfileDTO {
    return UserProfileDTO(
        lastName = this?.lastName,
        firstName = this?.firstName,
        address = this?.address,
        phoneNumber = this?.phoneNumber,
        email = null
    )
}
fun UserProfileDTO.toUserProfile(user : User): UserProfile {
    return UserProfile(
        lastName = this.lastName,
        firstName = this.firstName,
        address = this.address,
        phoneNumber = this.phoneNumber,
        user = user,
    )
}