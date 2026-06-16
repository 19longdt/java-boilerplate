/**
 * INPUT layer — thin adapters that parse/validate/map I/O then delegate to service.
 *
 * <p>Sub-packages: web (REST), grpc (gRPC), messaging (Kafka/RabbitMQ).
 *
 * <p>ArchUnit R1: classes here MUST NOT access {@code repository} or {@code persistence} directly.
 * ArchUnit R8: class names must end with Controller / GrpcService / Consumer.
 */
package com.company.boilerplate.api;
