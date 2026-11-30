package com.bercam.courseplatform.telegram.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TelegramSourceRepository extends JpaRepository<TelegramSource, Long> {

    Optional<TelegramSource> findByChatId(Long chatId);

    boolean existsByChatId(Long chatId);
}
