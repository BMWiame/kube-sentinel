@echo off
REM up.cmd - DRAFT, NOT VERIFIED until run from a clean cluster
REM Assumes: Docker Desktop is running, kind cluster "sentinel" exists,
REM Falco is already installed via Helm in namespace falco.

REM Go to the repo root (this file lives in scripts\)
cd /d %~dp0..

REM 1. Build the API image
docker build -t sentinel-api:0.1 sentinel-api

REM 2. Copy the image into the kind cluster
kind load docker-image sentinel-api:0.1 --name sentinel

REM 3. Namespace, database, API
kubectl apply -f k8s\sentinel\00-namespace.yaml
kubectl apply -f k8s\sentinel\postgres.yaml
kubectl apply -f k8s\sentinel\sentinel-api.yaml

REM 4. Point Falcosidekick at the in-cluster API
helm repo update
helm upgrade falco falcosecurity/falco -n falco --reuse-values --set falcosidekick.config.webhook.address=http://sentinel-api.sentinel.svc.cluster.local:8081/api/ingest/falco