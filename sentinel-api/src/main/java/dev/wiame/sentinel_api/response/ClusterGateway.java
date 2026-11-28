package dev.wiame.sentinel_api.response;

public interface ClusterGateway {
    public void quarantine(String namespace, String pod);
    public void release(String namespace, String pod);
}
