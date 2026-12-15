package org.snippet.permission.permission

import org.slf4j.LoggerFactory
import org.snippet.permission.common.error.ConflictException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class PermissionService(
    private val repository: PermissionRepository,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun grant(
        snippetId: UUID,
        userId: String,
        role: Role,
    ) {
        if (repository.insertIfAbsent(snippetId, userId, role.name) == 0) {
            log.warn("Not granting {} on snippet {} to {}: they already have a permission on it", role, snippetId, userId)
            throw ConflictException("User $userId already has a permission on snippet $snippetId")
        }
        log.info("Granted {} on snippet {} to {}", role, snippetId, userId)
    }

    @Transactional(readOnly = true)
    fun check(
        snippetId: UUID,
        userId: String,
        action: Action,
    ): CheckResponse {
        val role = repository.find(snippetId, userId)?.role
        val allowed = role?.allows(action) ?: false
        if (allowed) {
            log.debug("{} may {} snippet {} (role {})", userId, action, snippetId, role)
        } else if (role == null) {
            log.info("{} may not {} snippet {}: they have no permission on it", userId, action, snippetId)
        } else {
            log.info("{} may not {} snippet {}: their role is {}, which doesn't allow it", userId, action, snippetId, role)
        }
        return CheckResponse(allowed = allowed, role = role)
    }

    @Transactional(readOnly = true)
    fun accessibleSnippets(
        userId: String,
        relation: Relation,
    ): List<Permission> =
        relation.role
            ?.let { repository.findByUserAndRole(userId, it) }
            ?: repository.findByUser(userId)

    @Transactional(readOnly = true)
    fun snippetPermissions(snippetId: UUID): List<Permission> = repository.findBySnippet(snippetId)

    @Transactional
    fun revokeAll(snippetId: UUID) {
        val removed = repository.deleteBySnippet(snippetId)
        log.info("Revoked the {} permissions on snippet {}", removed, snippetId)
    }
}
