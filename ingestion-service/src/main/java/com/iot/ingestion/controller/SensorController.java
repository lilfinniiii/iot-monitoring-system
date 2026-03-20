package com.iot.ingestion.controller;

import com.iot.common.dto.SensorDataDTO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/sensors")
public class SensorController {

    private final RabbitTemplate rabbitTemplate;

    @Value("${iot.exchange.name}")
    private String exchange;

    @Value("${iot.routing.key}")
    private String routingKey;

    // Spring сам "впорскне" (Inject) RabbitTemplate сюди
    public SensorController(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @PostMapping("/data")
    public String receiveData(@RequestBody SensorDataDTO data) {
        // Додаємо час, якщо датчик його не прислав
        if (data.getTimestamp() == null) {
            data.setTimestamp(LocalDateTime.now());
        }

        System.out.println("Відправляю в RabbitMQ: " + data);

        // ВІДПРАВКА: Об'єкт автоматично конвертується в JSON і летить у чергу
        rabbitTemplate.convertAndSend(exchange, routingKey, data);

        return "Дані відправлено в чергу!";
    }
}