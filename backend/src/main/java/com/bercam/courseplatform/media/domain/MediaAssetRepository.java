package com.bercam.courseplatform.media.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {

    Optional<MediaAsset> findByLessonId(Long lessonId);

    @Query("SELECT m FROM MediaAsset m JOIN FETCH m.lesson l WHERE l.course.id = :courseId")
    List<MediaAsset> findByLessonCourseId(Long courseId);

    Optional<MediaAsset> findByStorageKey(String storageKey);

    boolean existsByStorageKey(String storageKey);

    @Query("SELECT m FROM MediaAsset m WHERE m.isOffline = false ORDER BY m.lastAccessedAt ASC")
    List<MediaAsset> findCacheEvictionCandidates();

    @Query("SELECT COALESCE(SUM(m.sizeBytes), 0) FROM MediaAsset m WHERE m.isOffline = false")
    Long getTotalCacheSizeBytes();
}
