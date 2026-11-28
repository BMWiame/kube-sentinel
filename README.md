# Kube Sentinel

Kube Sentinel watches a Kubernetes cluster for attacks, rates each alert, shows it live on a dashboard, and can cut a compromised pod off from the network. It is the response side of a team project on a self-defending Kubernetes platform.

Stack: Java 25, Spring Boot 4.1.2, PostgreSQL, Falco, Falcosidekick, kind, fabric8 (Kubernetes client), WebSocket (STOMP), Thymeleaf.

## The problem

A Kubernetes cluster is permissive by default, and security alerts usually arrive with nobody reacting to them. Kube Sentinel turns a raw Falco alert into a rated, stored, visible incident, and gives a safe, reversible way to isolate the pod behind it.

## How it works

```mermaid
flowchart LR
    F["Falco"] --> S["Falcosidekick"]
    S -->|"POST /api/ingest/falco"| A["Adapter"]
    A --> D["Dedupe (30 s)"]
    D --> R["Severity rating (Strategy)"]
    R --> E["Event subject (Observer)"]
    E --> P["Persist: PostgreSQL + incident"]
    E --> B["Broadcast: WebSocket"]
    E --> L["Log"]
    B --> UI["Live dashboard"]
    UI -. "manual call" .-> Q["Quarantine command"]
    Q --> K["Kubernetes: label + NetworkPolicy"]
```

1. Falco detects suspicious behaviour inside a pod (a shell opened, a sensitive file read).
2. Falcosidekick forwards the alert to the app.
3. The adapter converts Falco's JSON into the app's own format. Alerts from other Docker containers on the host (no namespace) are ignored.
4. A duplicate filter drops the same rule on the same pod within 30 seconds.
5. A severity strategy rates the alert LOW, MEDIUM, HIGH or CRITICAL: by rule name, by namespace, or the highest of both. It can be switched at runtime from the dashboard.
6. Listeners react to the rated event: one saves it in PostgreSQL (with the raw JSON), one logs it, one broadcasts it to the dashboard. HIGH and CRITICAL events also create an incident.
7. A call to the respond endpoint quarantines the incident's pod: the app labels the pod and creates a NetworkPolicy that blocks all its traffic, in both directions. The pod keeps running, so it can still be investigated.

## Quick start (no cluster needed)

Requirements: Docker Desktop and JDK 25.

```
docker compose up -d
cd sentinel-api
mvnw.cmd spring-boot:run
```

Open http://localhost:8081 and click "Replay recorded attack". The replay uses saved alerts: one is a real captured Falco alert, the other three are hand-edited copies of it. The app listens on port 8081.

## Run it against a real cluster

Requirements: kubectl, kind and Helm in addition to the above.

1. Create a kind cluster named `sentinel`, then the target pod:
   ```
   kubectl create namespace demo
   kubectl apply -f k8s\victim-pod.yaml
   ```
2. Install Falco with Falcosidekick through Helm, with the webhook set to `http://host.docker.internal:8081/api/ingest/falco`. (Put your exact Helm command here.)
3. Start the app as above, then attack the target:
   ```
   kubectl exec -it -n demo victim -- sh
   ```
   A HIGH row appears on the dashboard. Inside the pod, `cat /etc/shadow` raises a CRITICAL one. Wait 30 seconds between attacks on the same pod.

## Quarantine a pod

Find the incident, then call the app (replace 85 with your incident id):

```
docker exec -it sentinel-db psql -U sentinel -d sentinel -c "select id, event_id, severity, status from incidents order by id desc limit 3;"
curl -X POST "http://localhost:8081/api/incidents/85/respond?action=quarantine"
kubectl get networkpolicy -n demo
kubectl exec -n demo victim -- curl -m 3 -sI http://example.com
```

The last command times out (exit code 28) while the pod is quarantined, whereas it answers 200 OK beforehand.

<!-- keep this block only after you have seen undo work
To undo:
```
curl -X POST "http://localhost:8081/api/incidents/85/respond?action=undo"
```
-->

## API

| Method and path | What it does |
|---|---|
| `GET /` | Live dashboard |
| `GET /api/health` | Health check |
| `GET /api/events` | List stored events |
| `POST /api/events` | Add a validated event |
| `POST /api/ingest/falco` | Receive a Falco alert (returns 202) |
| `POST /api/simulate` | Replay one of the saved alerts |
| `POST /api/config/scoring-mode` | Switch the rating strategy: rule, namespace or highest |
| `POST /api/incidents/{id}/respond?action=quarantine` | Quarantine the incident's pod (`undo` is the reverse action) |

Live updates travel over STOMP on `/ws`, topic `/topic/events`.

## Design patterns

| Pattern | Where | Problem it solves |
|---|---|---|
| Adapter | `adapter/FalcoAlertAdapter` | Converts Falco's JSON into one internal format |
| Observer | `observer/EventSubject`, `PersistObserver`, `BroadcastObserver`, `LogObserver` | Saves, logs and broadcasts an event without the ingest code knowing about any of them |
| Singleton | `config/SentinelConfig` | One shared place for the rating mode and the namespaces the app may act on |
| Strategy | `scoring/` | Rates severity by rule, by namespace or by the highest of both, swappable at runtime |
| Command | `response/QuarantinePodCommand` | Wraps a response with `execute` and `undo`, so it can be reversed |
| MVC | `DashboardController`, `templates/dashboard.html`, entities | Separates data, screens and request handling |
| WebSocket middleware | `WebSocketConfig`, `LoggingInterceptor` | Every live message passes a layer that logs it and drops subscriptions outside `/topic/` |

The command only knows a `ClusterGateway` interface. Only `FabricGateway` knows the fabric8 library, so the Command pattern can be tested with a mock and no cluster.

## Project layout

```
kube-sentinel/
  docker-compose.yml        PostgreSQL
  k8s/                      target pod and example quarantine policy
  sentinel-api/
    src/main/java/dev/wiame/sentinel_api/
      adapter/  config/  controller/  dto/  entity/
      model/  observer/  repository/  response/  scoring/  service/
    src/main/resources/     dashboard template, saved sample alerts
```

## Tests

```
cd sentinel-api
mvnw.cmd clean test
```

Unit tests cover the adapter, the three scorers, the duplicate filter (with Mockito), the observers, the Singleton and the quarantine command. The generated Spring Boot test starts the whole application, so the database container must be running.

## Current limits

- Quarantine is triggered by hand. Automatic quarantine is planned, not built.
- The app runs on my laptop and uses my own kubeconfig (admin access). It does not follow least privilege yet.
- The quarantine uses a standard NetworkPolicy, which only adds allowed traffic. It cuts a pod only if no other policy allows it. A deny-based design is planned.
- Quarantine does not recall secrets the attacker already read. Rotating them is outside this project.
- Only the shell and sensitive-file alerts were tested against the real cluster. The other saved alerts are replays.
- The `/etc/shadow` alert depends on the target pod running as root.

## Roadmap

- [ ] Automatic quarantine for CRITICAL alerts, with an exclusion list, a dry-run mode and a rate limit
- [ ] Audit log of every response action
- [ ] Run the app inside the cluster with a dedicated ServiceAccount and minimal permissions
- [ ] Authenticate the Falcosidekick webhook
- [ ] Quarantine by label with a deny rule, once the team cluster uses Cilium

