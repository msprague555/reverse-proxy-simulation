# Reverse Proxy Demo

This project demonstrates a reverse proxy built with Spring Cloud Gateway. It includes load balancing, health checks, a circuit breaker, and a built-in load simulator so you can watch everything work in real time.

## How it works

There are two services — a gateway and a backend.

The gateway runs on port 8080 and is the single entry point for all requests. When a request comes in, the gateway decides which backend instance to forward it to based on the path. Requests to `/api/v1/` go to the V1 backends, and requests to `/api/v2/` go to the V2 backends. Every request gets logged with the instance it was routed to, how long it took, and the response status.

The backend is a simple Spring Boot app that runs as five separate instances. Three instances handle V1 traffic on ports 8081, 8082, and 8083. Two instances handle V2 traffic on ports 8084 and 8085. V2 is intentionally faster and returns more detailed responses to simulate a newer version of an API.

Every 5 seconds the gateway pings the health endpoint on each backend instance. If an instance stops responding, the gateway automatically removes it from rotation and stops sending it traffic. When it comes back up, the gateway detects that too and adds it back.

The circuit breaker watches for consecutive failures on a route. If a backend is consistently failing, the circuit opens and the gateway returns an immediate error response instead of hammering a broken backend. After 15 seconds it tries again to see if things have recovered.

The load simulator fires requests at the gateway on a schedule so you can see traffic flowing without needing to run curl in a loop yourself.

## Getting started

```bash
docker-compose up --build
```

That starts all five backend instances and the gateway. Give it about 30 seconds for everything to come up.

## Demo walkthrough

### See routing in action

Hit the same V1 endpoint a few times and notice the instance ID rotating in the response — that's round-robin load balancing.

```bash
curl http://localhost:8080/api/v1/data
curl http://localhost:8080/api/v1/data
curl http://localhost:8080/api/v1/data
```

Hit V2 and notice the response is faster and has extra fields.

```bash
curl http://localhost:8080/api/v2/data
```

### Check what the gateway sees

```bash
curl http://localhost:8080/admin/status
curl http://localhost:8080/admin/instances
```

### Simulate load

Switch to burst mode and start the simulator — this fires 20 concurrent requests every 2 seconds.

```bash
curl -X POST http://localhost:8080/admin/simulation/profile/burst
curl -X POST http://localhost:8080/admin/simulation/start
```

Watch the request counts climb across instances.

```bash
curl http://localhost:8080/admin/status
```

Stop it when you're done.

```bash
curl -X POST http://localhost:8080/admin/simulation/stop
```

### Take an instance down and watch failover

Stop one of the V1 containers and within 5 seconds the health checker will detect it and pull it from rotation.

```bash
docker stop v1-instance-2
curl http://localhost:8080/admin/instances
```

Bring it back up and it rejoins automatically.

```bash
docker start v1-instance-2
```

### Switch load balancing strategies

```bash
# Default - evenly cycles through instances
curl -X POST http://localhost:8080/admin/strategy/round_robin

# Weighted - v2-instance-1 has double the weight so it gets twice the traffic
curl -X POST http://localhost:8080/admin/strategy/weighted

# Random
curl -X POST http://localhost:8080/admin/strategy/random
```

### Trip the circuit breaker

Take all three V1 instances down at once. After a few failed requests the circuit opens and the gateway starts returning 503 immediately instead of waiting for a timeout.

```bash
curl -X POST http://localhost:8080/admin/instances/v1-instance-1/down
curl -X POST http://localhost:8080/admin/instances/v1-instance-2/down
curl -X POST http://localhost:8080/admin/instances/v1-instance-3/down

curl http://localhost:8080/api/v1/data
```

After 15 seconds the circuit goes half-open and probes for recovery. Bring an instance back and it closes again.

```bash
curl -X POST http://localhost:8080/admin/instances/v1-instance-1/up
```

## Admin endpoints

These are all the controls available during a demo.

**GET /admin/status** — overall gateway health, instance counts, request distribution

**GET /admin/instances** — each instance with its health status, response time, and weight

**POST /admin/instances/{id}/down** — manually mark an instance unhealthy

**POST /admin/instances/{id}/up** — manually mark an instance healthy

**POST /admin/strategy/round_robin** — switch to round-robin balancing

**POST /admin/strategy/weighted** — switch to weighted balancing

**POST /admin/strategy/random** — switch to random balancing

**POST /admin/simulation/start** — start the load simulator

**POST /admin/simulation/stop** — stop the load simulator

**POST /admin/simulation/profile/normal** — 5 concurrent requests every 2 seconds

**POST /admin/simulation/profile/burst** — 20 concurrent requests every 2 seconds

**POST /admin/simulation/profile/slow** — 1 request every 2 seconds

**POST /admin/health/check** — trigger an immediate health check on all instances
