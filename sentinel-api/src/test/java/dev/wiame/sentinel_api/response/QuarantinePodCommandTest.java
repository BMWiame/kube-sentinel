package dev.wiame.sentinel_api.response;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import dev.wiame.sentinel_api.response.ClusterGateway;
import dev.wiame.sentinel_api.response.QuarantinePodCommand;

class QuarantinePodCommandTest {

    @Test
    void executeQuarantinesConfiguredPod() {
        ClusterGateway gateway = Mockito.mock(ClusterGateway.class);
        QuarantinePodCommand command = new QuarantinePodCommand(gateway, "demo", "victim");

        command.execute();

        Mockito.verify(gateway).quarantine("demo", "victim");
    }

    @Test
    void undoReleasesConfiguredPod() {
        ClusterGateway gateway = Mockito.mock(ClusterGateway.class);
        QuarantinePodCommand command = new QuarantinePodCommand(gateway, "demo", "victim");

        command.undo();

        Mockito.verify(gateway).release("demo", "victim");
    }
}