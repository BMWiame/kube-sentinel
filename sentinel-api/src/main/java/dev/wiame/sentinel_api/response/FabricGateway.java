package dev.wiame.sentinel_api.response;

import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodBuilder;
import io.fabric8.kubernetes.api.model.networking.v1.NetworkPolicy;
import io.fabric8.kubernetes.api.model.networking.v1.NetworkPolicyBuilder;
import org.springframework.stereotype.Component;

import io.fabric8.kubernetes.client.KubernetesClient;

@Component
public class FabricGateway implements ClusterGateway {
    private final KubernetesClient kubernetesClient;

    public FabricGateway(KubernetesClient kubernetesClient) {
        this.kubernetesClient = kubernetesClient;
    }

    @Override
    public void quarantine(String namespace, String pod) {
        Pod targetPod = kubernetesClient.pods()
                .inNamespace(namespace)
                .withName(pod)
                .get();
        if (targetPod == null) {
            throw new IllegalArgumentException("Pod not found: " + namespace + "/" + pod);
        }

        NetworkPolicy policy = new NetworkPolicyBuilder()
                .withNewMetadata()
                    .withName("quarantine-" + pod)
                    .withNamespace(namespace)
                .endMetadata()
                .withNewSpec()
                    .withNewPodSelector()
                        .addToMatchLabels("sentinel-quarantine", pod)
                    .endPodSelector()
                    .withPolicyTypes("Ingress", "Egress")
                .endSpec()
                .build();

        kubernetesClient.network()
                .v1()
                .networkPolicies()
                .inNamespace(namespace)
                .resource(policy)
                .createOrReplace();

        kubernetesClient.pods()
                .inNamespace(namespace)
                .withName(pod)
                .patch(new PodBuilder(targetPod)
                        .editMetadata()
                            .addToLabels("sentinel-quarantine", pod)
                        .endMetadata()
                        .build());
    }
        
    @Override
    public void release(String namespace, String pod) {
        kubernetesClient.network()
                .v1()
                .networkPolicies()
                .inNamespace(namespace)
                .withName("quarantine-" + pod)
                .delete();

        Pod targetPod = kubernetesClient.pods()
                .inNamespace(namespace)
                .withName(pod)
                .get();
        if (targetPod != null) {
            kubernetesClient.pods()
                    .inNamespace(namespace)
                    .withName(pod)
                    .patch(new PodBuilder(targetPod)
                            .editMetadata()
                                .removeFromLabels("sentinel-quarantine")
                            .endMetadata()
                            .build());
        }                 
    }
}
