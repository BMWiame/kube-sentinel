package dev.wiame.sentinel_api.config;

import java.util.Set;

public final class SentinelConfig {
    private static volatile SentinelConfig instance;
    private volatile String scoringMode = "highest";
    private final Set<String> allowedNamespaces = Set.of("demo");
    private final Set<String> excludedNamespaces =
            Set.of("kube-system", "kube-public", "kube-node-lease", "falco", "cilium", "argocd");
    private volatile boolean autoResponseEnabled = false;
    private volatile boolean dryRun = true;

    private SentinelConfig() {}

    public static SentinelConfig getInstance() {
        if (instance == null) {
            synchronized (SentinelConfig.class) {
                if (instance == null) {
                    instance = new SentinelConfig();
                }
            }
        }
        return instance;
    }

    public String getScoringMode() {
        return scoringMode;
    }

    public void setScoringMode(String scoringMode) {
        this.scoringMode = scoringMode;
    }

    public boolean mayActOn(String namespace) {
        if (namespace == null || namespace.isEmpty()) {
            return false;
        }
        return allowedNamespaces.contains(namespace) && !excludedNamespaces.contains(namespace);
    }

    public boolean isExcluded(String namespace) {
        return namespace != null && excludedNamespaces.contains(namespace);
    }

    public boolean isAutoResponseEnabled() {
        return autoResponseEnabled;
    }

    public void setAutoResponseEnabled(boolean autoResponseEnabled) {
        this.autoResponseEnabled = autoResponseEnabled;
    }

    public boolean isDryRun() {
        return dryRun;
    }

    public void setDryRun(boolean dryRun) {
        this.dryRun = dryRun;
    }
}