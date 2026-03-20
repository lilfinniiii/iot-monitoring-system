package com.iot.ingestion.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public Queue jsonQueue() {
        return new Queue("sensor.json.queue", true);
    }

    @Bean
    public Queue protoQueue() {
        return new Queue("sensor.proto.queue", true);
    }

    @Bean
    public Queue databaseQueue() {
        return new Queue("sensor.queue", true);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new SimpleMessageConverter();
    }

    @Bean
    public Queue alertsQueue() {
        return new Queue("alerts.queue", true);
    }
}