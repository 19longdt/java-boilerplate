/**
 * PERSISTENCE ABSTRACTION — repository interfaces that the service layer depends on.
 *
 * <p>All interfaces MUST end with {@code Repository} (ArchUnit R4). Services only see this package
 * — never {@code persistence} implementations.
 *
 * <p>Interfaces accept Commands/primitives and return {@code Result} objects — JPA entities never
 * cross this boundary (see ADR-0002).
 */
package com.company.boilerplate.repository;
