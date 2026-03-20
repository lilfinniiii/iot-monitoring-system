package com.iot.bot.listener;

import com.iot.bot.MonitoringBot;
import com.iot.bot.entity.BotUser;
import com.iot.bot.repository.BotUserRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;

import java.util.List;

@Service
public class AlertTelegramListener {

    private final MonitoringBot monitoringBot;
    private final BotUserRepository botUserRepository;

    @Value("${bot.admin.id}")
    private Long adminId;

    public AlertTelegramListener(MonitoringBot monitoringBot, BotUserRepository botUserRepository) {
        this.monitoringBot = monitoringBot;
        this.botUserRepository = botUserRepository;
    }

    @RabbitListener(queues = "alerts.queue")
    public void handleAlert(byte[] messageBytes) {
        try {
            String alertText = "УВАГА! КРИТИЧНІ ПОКАЗНИКИ:\n" + new String(messageBytes);

            List<BotUser> users = botUserRepository.findAll();

            sendToId(adminId, alertText);

            for (BotUser user : users) {
                if (user.getChatId() != null && user.getChatId() != 0 && !user.getChatId().equals(adminId)) {
                    sendToId(user.getChatId(), alertText);
                }
            }

            System.out.println("Алерти розіслано всім активним користувачам.");

        } catch (Exception e) {
            System.err.println("Помилка розсилки алерту: " + e.getMessage());
        }
    }

    private void sendToId(Long chatId, String text) {
        try {
            SendMessage message = SendMessage.builder()
                    .chatId(String.valueOf(chatId))
                    .text(text)
                    .parseMode("Markdown")
                    .build();
            monitoringBot.execute(message);
        } catch (Exception e) {
            System.err.println("Не вдалося надіслати повідомлення на ID " + chatId);
        }
    }
}