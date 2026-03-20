package com.iot.ingestion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iot.common.dto.SensorDataDTO;
import com.iot.common.proto.SensorDataProto;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Random;

@Service
public class BenchmarkService {

    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private ObjectMapper objectMapper;

    private volatile boolean isRealTimeRunning = false;
    private final Random random = new Random();

    @Async
    public void runBenchmark() {
        int count = 1000;
        for (int i = 0; i < count; i++) {
            try {
                SensorDataDTO dto = new SensorDataDTO("BENCH-JSON", 25.0, 50.0, LocalDateTime.now());
                byte[] jsonBytes = objectMapper.writeValueAsBytes(dto);
                rabbitTemplate.convertAndSend("sensor.json.queue", jsonBytes, m -> {
                    m.getMessageProperties().setHeader("sent_at", System.currentTimeMillis());
                    return m;
                });

                SensorDataProto.SensorData proto = SensorDataProto.SensorData.newBuilder()
                        .setSensorId("BENCH-PROTO").setTemperature(25.0).setHumidity(50.0)
                        .setTimestamp(System.currentTimeMillis()).build();
                rabbitTemplate.convertAndSend("sensor.proto.queue", proto.toByteArray(), m -> {
                    m.getMessageProperties().setHeader("sent_at", System.currentTimeMillis());
                    return m;
                });
            } catch (Exception e) { e.printStackTrace(); }
        }
        System.out.println("Бенчмарк завершено!");
    }

    // Метод 2: Генерація в реальному часі (з паузами)
    @Async("taskExecutor")
    public void startRealTimeGeneration() {
        if (isRealTimeRunning) return;
        isRealTimeRunning = true;

        while (isRealTimeRunning) {
            try {
                // Випадкові дані для Smart City
                double t = 20 + random.nextDouble() * 20; // 20-40 градусів
                double h = 40 + random.nextDouble() * 50; // 40-90% вологість

                SensorDataDTO dto = new SensorDataDTO("SENSOR-REALTIME", t, h, LocalDateTime.now());
                byte[] bytes = objectMapper.writeValueAsBytes(dto);

                // Шлемо в чергу для БД та алертов
                rabbitTemplate.convertAndSend("sensor.queue", bytes);

                Thread.sleep(5000); // Кожні 2 секунди
            } catch (Exception e) {
                isRealTimeRunning = false;
            }
        }
    }

    public void stopRealTimeGeneration() {
        isRealTimeRunning = false;
    }
}