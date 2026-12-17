package io.kiponos.examples.hierarchy;

/**
 * Three checkout reads after the hub has already flattened the parent chain.
 * This type does not walk factory, stage, or qa/base.
 */
public final class FeatureCheckout {
    /** What qa/feature-x reads when the chain in the README is in place. */
    public static final String FEATURE_HOST = "stage.db";
    public static final int FEATURE_PORT = 5433;
    public static final String FEATURE_LEVEL = "debug";

    private final String host;
    private final int port;
    private final String logLevel;

    private FeatureCheckout(String host, int port, String logLevel) {
        this.host = host;
        this.port = port;
        this.logLevel = logLevel;
    }

    public static FeatureCheckout of(String host, String port, String logLevel) {
        return new FeatureCheckout(
                blank(host) ? "localhost" : host.trim(),
                parsePort(port),
                blank(logLevel) ? "info" : logLevel.trim());
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    public String logLevel() {
        return logLevel;
    }

    private static int parsePort(String port) {
        if (blank(port)) {
            return 5432;
        }
        return Integer.parseInt(port.trim());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
