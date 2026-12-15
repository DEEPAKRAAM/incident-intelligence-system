package com.incidentintel.common.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the Kafka topics this app needs.
 *
 * <p>Spring Boot's {@code KafkaAdmin} sees every {@link NewTopic} bean at startup and creates the
 * topic if it doesn't exist (existing topics are left alone). Auto-creation is disabled on the
 * broker, so a typo in a topic name fails loudly instead of silently creating a new topic.
 */
@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic applicationLogsTopic(KafkaTopicsProperties props) {
        return TopicBuilder.name(props.logsTopic())
                .partitions(props.partitions())
                .replicas(props.replicationFactor())
                .build();
    }

    /**
     * Dead Letter Topic: messages that still fail after retries are parked here.
     * Same partition count as the main topic, so a failed record can keep its original partition.
     */
    @Bean
    public NewTopic applicationLogsDeadLetterTopic(KafkaTopicsProperties props) {
        return TopicBuilder.name(props.deadLetterTopic())
                .partitions(props.partitions())
                .replicas(props.replicationFactor())
                .build();
    }
}
