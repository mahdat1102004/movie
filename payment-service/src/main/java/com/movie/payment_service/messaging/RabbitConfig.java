package com.movie.payment_service.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitConfig {

    @Bean
    public MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        DefaultJackson2JavaTypeMapper mapper = new DefaultJackson2JavaTypeMapper();
        mapper.setTypePrecedence(DefaultJackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(mapper);
        return converter;
    }

    @Bean
    public TopicExchange paymentExchange() {
        return ExchangeBuilder.topicExchange(Messaging.PAYMENT_EXCHANGE).durable(true).build();
    }

    @Bean
    public TopicExchange bookingExchange() {
        return ExchangeBuilder.topicExchange(Messaging.BOOKING_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(Messaging.DEAD_LETTER_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue bookingEventsQueue() {
        return QueueBuilder.durable(Messaging.BOOKING_EVENTS_QUEUE)
                .deadLetterExchange(Messaging.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(Messaging.DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Queue paymentDeadLetterQueue() {
        return QueueBuilder.durable(Messaging.DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Queue bookingDeadLetterQueue() {
        return QueueBuilder.durable(Messaging.BOOKING_DLQ).build();
    }

    @Bean
    public Queue notificationDeadLetterQueue() {
        return QueueBuilder.durable(Messaging.NOTIFICATION_DLQ).build();
    }

    @Bean
    public Declarables paymentBindings(Queue bookingEventsQueue, TopicExchange bookingExchange, DirectExchange deadLetterExchange,
                                       Queue paymentDeadLetterQueue, Queue bookingDeadLetterQueue, Queue notificationDeadLetterQueue) {
        return new Declarables(
                BindingBuilder.bind(bookingEventsQueue).to(bookingExchange).with(Messaging.BOOKING_CONFIRMED),
                BindingBuilder.bind(bookingEventsQueue).to(bookingExchange).with(Messaging.BOOKING_REFUND_REQUESTED),
                BindingBuilder.bind(paymentDeadLetterQueue).to(deadLetterExchange).with(Messaging.DEAD_LETTER_QUEUE),
                BindingBuilder.bind(bookingDeadLetterQueue).to(deadLetterExchange).with(Messaging.BOOKING_DLQ),
                BindingBuilder.bind(notificationDeadLetterQueue).to(deadLetterExchange).with(Messaging.NOTIFICATION_DLQ));
    }

    @Bean
    public MessageRecoverer messageRecoverer(RabbitTemplate rabbitTemplate) {
        return new RepublishMessageRecoverer(rabbitTemplate, Messaging.DEAD_LETTER_EXCHANGE, Messaging.DEAD_LETTER_QUEUE) {
            @Override
            protected Map<? extends String, ?> additionalHeaders(Message message, Throwable cause) {
                Map<String, Object> headers = new HashMap<>();
                headers.put("x-source-queue", message.getMessageProperties().getConsumerQueue());
                headers.put("x-source-service", "payment-service");
                return headers;
            }
        };
    }
}
