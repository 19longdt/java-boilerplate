/**
 * BUSINESS LOGIC layer — application services, commands, and results.
 *
 * <p>This is the only layer where {@code @Transactional} is allowed (ArchUnit R9). Services are
 * stateless singletons called concurrently from REST, gRPC, and MQ consumers simultaneously — all
 * fields MUST be {@code final} (ArchUnit R12).
 *
 * <p>Services depend only on {@code repository} interfaces, never on {@code persistence}
 * implementations (ArchUnit R2).
 */
package com.company.boilerplate.service;
