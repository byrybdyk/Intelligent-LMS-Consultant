package com.newdex.semantic.search.adapter.domain.entity

import com.newdex.semantic.search.adapter.domain.enums.IndexingStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime

@Entity
@Table(name = "course_semantic_search_settings")
class CourseSemanticSearchSettingEntity(
    @Id
    @Column(name = "course_id", nullable = false)
    var courseId: Long = 0,

    @Column(name = "is_enabled", nullable = false)
    var isEnabled: Boolean = false,

    @Enumerated(EnumType.STRING)
    @Column(name = "indexing_status", nullable = false, length = 32)
    var indexingStatus: IndexingStatus = IndexingStatus.NOT_INDEXED,

    @Column(name = "indexed_at")
    var indexedAt: LocalDateTime? = null,

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null,

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime? = null,
)
