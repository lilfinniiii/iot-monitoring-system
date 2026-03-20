package com.iot.processor.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.MessageConverter;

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
    public Queue mainQueue() {
        return new Queue("sensor.queue", true);
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    @Bean
    public Queue alertsQueue() {
        return new Queue("alerts.queue", true);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);

        factory.setMessageConverter(new MessageConverter() {
            @Override
            public org.springframework.amqp.core.Message toMessage(Object object, org.springframework.amqp.core.MessageProperties messageProperties) {
                return null;
            }

            @Override
            public Object fromMessage(org.springframework.amqp.core.Message message) {
                return message.getBody();
            }
        });
        return factory;
    }
}