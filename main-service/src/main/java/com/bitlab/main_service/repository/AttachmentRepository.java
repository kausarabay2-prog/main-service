package com.bitlab.main_service.repository;

import com.bitlab.main_service.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    /** Loads the whole chain attachment -> lesson -> chapter -> course in ONE query. */
    @Query("""
            select a from Attachment a
            join fetch a.lesson l
            join fetch l.chapter ch
            join fetch ch.course
            where a.id = :id
            """)
    Optional<Attachment> findWithCourseById(@Param("id") Long id);
}