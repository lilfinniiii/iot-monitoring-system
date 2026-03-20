package com.iot.bot.repository;

import com.iot.bot.entity.BotUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BotUserRepository extends JpaRepository<BotUser, Long> {

    Optional<BotUser> findByChatId(Long chatId);

    Optional<BotUser> findByUsernameIgnoreCase(String username);
}