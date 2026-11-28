package dev.wiame.sentinel_api.response;

public class QuarantinePodCommand implements ResponseCommand {

    private final ClusterGateway gateway;
    private final String namespace;
    private final String pod;

    public QuarantinePodCommand(ClusterGateway gateway, String namespace, String pod) {
        this.gateway = gateway;
        this.namespace = namespace;
        this.pod = pod;
    }

    @Override
    public void execute() {
        gateway.quarantine(namespace, pod);
    }

    @Override
    public void undo() {
        gateway.release(namespace, pod);
    }
}