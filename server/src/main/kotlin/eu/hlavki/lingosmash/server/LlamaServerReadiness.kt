package eu.hlavki.lingosmash.server

import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.health.HealthCheck
import org.eclipse.microprofile.health.HealthCheckResponse
import org.eclipse.microprofile.health.Readiness

/** /q/health/ready: the server is ready when its llama-server is up with its model loaded. */
@Readiness
@ApplicationScoped
class LlamaServerReadiness(private val backend: LlamaServerBackend) : HealthCheck {
    override fun call(): HealthCheckResponse = HealthCheckResponse.named("llama-server").status(backend.healthy()).build()
}
