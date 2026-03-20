package com.iot.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SensorDataDTO implements Serializable {
    private String sensorId;
    private Double temperature;
    private Double humidity;
    private LocalDateTime timestamp;
}