package com.iot.processor.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iot.common.dto.SensorDataDTO;
import com.iot.common.proto.SensorDataProto;
import com.iot.processor.entity.SensorData;
import com.iot.processor.repository.SensorRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

@Service
public class SensorDataListener {

    private final SensorRepository sensorRepository;
    private final ObjectMapper objectMapper;
    private final RabbitTemplate rabbitTemplate; // Для відправки алертів

    public SensorDataListener(SensorRepository sensorRepository, ObjectMapper objectMapper, RabbitTemplate rabbitTemplate) {
        this.sensorRepository = sensorRepository;
        this.objectMapper = objectMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = "sensor.queue")
    public void processSensorData(byte[] messageBytes) {
        try {
            SensorDataDTO dto = objectMapper.readValue(messageBytes, SensorDataDTO.class);

            SensorData entity = new SensorData();
            entity.setSensorId(dto.getSensorId());
            entity.setTemperature(dto.getTemperature());
            entity.setHumidity(dto.getHumidity());
            entity.setTimestamp(dto.getTimestamp());
            sensorRepository.save(entity);

            if (dto.getTemperature() > 39.0) {
                String alert = String.format("ТЕМПЕРАТУРА КРИТИЧНА: %.1f°C (Датчик: %s)",
                        dto.getTemperature(), dto.getSensorId());
                rabbitTemplate.convertAndSend("alerts.queue", alert.getBytes());
            }
            if (dto.getHumidity() > 80.0) {
                String alert = String.format("ВОЛОГІСТЬ ВИСОКА: %.1f%% (Датчик: %s)",
                        dto.getHumidity(), dto.getSensorId());
                rabbitTemplate.convertAndSend("alerts.queue", alert.getBytes());
            }

        } catch (Exception e) {
            System.err.println("Помилка обробки даних: " + e.getMessage());
        }
    }

    // 2. Бенчмарк для Protobuf (тільки лог)
    @RabbitListener(queues = "sensor.proto.queue")
    public void receiveProto(byte[] messageBytes, @Header(value = "sent_at", required = false) Long sentAt) {
        try {
            SensorDataProto.SensorData protoData = SensorDataProto.SensorData.parseFrom(messageBytes);
            long latency = (sentAt != null) ? (System.currentTimeMillis() - sentAt) : 0;
            System.out.printf("[PROTO] Size: %d | Latency: %d ms | ID: %s%n",
                    messageBytes.length, latency, protoData.getSensorId());
        } catch (Exception e) {
            System.err.println("Помилка Protobuf: " + e.getMessage());
        }
    }

    @RabbitListener(queues = "sensor.json.queue")
    public void receiveJson(byte[] messageBytes, @Header(value = "sent_at", required = false) Long sentAt) {
        try {
            SensorDataDTO data = objectMapper.readValue(messageBytes, SensorDataDTO.class);
            long latency = (sentAt != null) ? (System.currentTimeMillis() - sentAt) : 0;
            System.out.printf("[JSON]  Size: %d | Latency: %d ms | ID: %s%n",
                    messageBytes.length, latency, data.getSensorId());
        } catch (Exception e) {
            System.err.println("Помилка JSON: " + e.getMessage());
        }
    }
}