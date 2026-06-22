package com.company.boilerplate.config.tenant;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import com.company.boilerplate.infrastructure.tenant.TenantContext;

import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;

/**
 * gRPC {@link ServerInterceptor} that reads the {@code x-tenant-id} metadata header and sets {@link
 * TenantContext} for the duration of the server call.
 *
 * <p>Clears the context in {@link io.grpc.ServerCall.Listener#onComplete()} and {@link
 * io.grpc.ServerCall.Listener#onCancel()} to prevent ThreadLocal leaks across gRPC thread pools
 * (ADR-0201).
 *
 * <p>Registration: annotate with {@code @GrpcGlobalServerInterceptor} ({@code
 * net.devh.boot.grpc.server.interceptor}) once the protobuf plugin is fully wired.
 * {@code @Component} is used here as a placeholder.
 */
@Component
public class TenantGrpcInterceptor implements ServerInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(TenantGrpcInterceptor.class);
    private static final Metadata.Key<String> TENANT_KEY =
            Metadata.Key.of("x-tenant-id", Metadata.ASCII_STRING_MARSHALLER);
    private static final String DEFAULT_TENANT = "mssql";
    private static final String MDC_KEY = "tenant";

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        String tenant = Optional.ofNullable(headers.get(TENANT_KEY)).orElse(DEFAULT_TENANT);
        TenantContext.set(tenant);
        MDC.put(MDC_KEY, tenant);
        LOG.debug("gRPC tenant resolved: {}", tenant);
        ServerCall.Listener<ReqT> delegate = next.startCall(call, headers);
        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(delegate) {
            @Override
            public void onComplete() {
                try {
                    super.onComplete();
                } finally {
                    TenantContext.clear();
                    MDC.remove(MDC_KEY);
                }
            }

            @Override
            public void onCancel() {
                try {
                    super.onCancel();
                } finally {
                    TenantContext.clear();
                    MDC.remove(MDC_KEY);
                }
            }
        };
    }
}
