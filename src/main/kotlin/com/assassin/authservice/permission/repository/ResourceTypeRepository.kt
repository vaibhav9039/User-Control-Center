package com.assassin.authservice.permission.repository

import com.assassin.authservice.permission.entity.ResourceType
import org.springframework.data.jpa.repository.JpaRepository

interface ResourceTypeRepository : JpaRepository<ResourceType, Long> {
    fun findResourceTypeByName(name: String): ResourceType?
    fun findResourceTypeByNameAndScope(name: String, scope: String): ResourceType?
    fun findResourceTypeByNameIn(resourceTypes: Collection<String>): List<ResourceType>
}