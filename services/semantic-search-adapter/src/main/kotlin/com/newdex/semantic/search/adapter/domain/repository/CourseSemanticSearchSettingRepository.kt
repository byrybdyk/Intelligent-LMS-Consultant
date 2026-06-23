package com.newdex.semantic.search.adapter.domain.repository

import com.newdex.semantic.search.adapter.domain.entity.CourseSemanticSearchSettingEntity
import org.springframework.data.jpa.repository.JpaRepository

interface CourseSemanticSearchSettingRepository : JpaRepository<CourseSemanticSearchSettingEntity, Long>