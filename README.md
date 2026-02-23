# ampcode-connector-java

Minimal Java reimplementation scaffold of the original TypeScript/Bun project.

- Framework: Spring Boot (WebFlux)
- Build: Maven

Run:

```bash
mvn package
java -jar target/ampcode-connector-java-0.1.0.jar
```

The project includes a basic proxy controller for `/api/provider/{provider}/v1/**` that routes to local provider stubs or forwards to the upstream `amp.upstream.base-url`.
