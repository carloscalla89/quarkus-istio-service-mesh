package com.jconfperu.agentaiquarkus.infrastructure.filter;

/**
 * Claves del MDC usadas para la trazabilidad. Se centralizan aquí para que el
 * filtro y el formato de log de {@code application.properties} no se desalineen.
 */
public final class TraceMdcKeys {

    public static final String TRACE_ID = "trace_id";
    public static final String SPAN_ID = "span_id";
    public static final String PARENT_ID = "parent_id";

    private TraceMdcKeys() {
    }
}
