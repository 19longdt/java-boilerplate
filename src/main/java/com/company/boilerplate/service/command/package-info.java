/**
 * Service input commands and queries — channel-neutral input objects for the service layer.
 *
 * <p>All types MUST be Java {@code record}s (ArchUnit R13). All input channels (REST, gRPC, MQ) map
 * their own DTOs into these commands before calling the service.
 */
package com.company.boilerplate.service.command;
