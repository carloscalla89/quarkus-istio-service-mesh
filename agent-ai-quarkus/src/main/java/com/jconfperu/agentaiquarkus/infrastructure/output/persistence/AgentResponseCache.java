package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import com.jconfperu.agentaiquarkus.domain.service.ResponseCachePort;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Cache de respuestas del agente sobre PostgreSQL. Un hit evita por completo la
 * llamada al LLM (0 tokens). El TTL se controla en la lectura y se barre en cada
 * refresco del snapshot.
 */
@ApplicationScoped
@Slf4j
public class AgentResponseCache implements ResponseCachePort {

    private final AgentResponseCacheRepository repository;
    private final long ttlSeconds;

    @Inject
    public AgentResponseCache(AgentResponseCacheRepository repository,
                              @ConfigProperty(name = "app.response-cache.ttl-seconds", defaultValue = "60")
                              long ttlSeconds) {
        this.repository = repository;
        this.ttlSeconds = ttlSeconds;
    }

    /**
     * Busca una respuesta vigente para la clave.
     *
     * @param answerHash hash de la consulta
     * @return la respuesta si está dentro del TTL
     */
    public Optional<String> find(String answerHash) {
        OffsetDateTime threshold = OffsetDateTime.now().minusSeconds(ttlSeconds);
        return repository.findByIdOptional(answerHash)
                .filter(entity -> entity.createdAt.isAfter(threshold))
                .map(entity -> entity.answer);
    }

    /**
     * Guarda (o reemplaza) una respuesta en el cache.
     *
     * @param answerHash hash de la consulta
     * @param memoryId   memoria (usuario:conversación)
     * @param question   pregunta original
     * @param answer     respuesta del agente
     */
    public void save(String answerHash, String memoryId, String question, String answer) {
        QuarkusTransaction.requiringNew().run(() -> {
            AgentResponseCacheEntity entity = new AgentResponseCacheEntity();
            entity.answerHash = answerHash;
            entity.memoryId = memoryId;
            entity.question = question;
            entity.answer = answer;
            entity.createdAt = OffsetDateTime.now();
            repository.getEntityManager().merge(entity);
        });
    }

    /**
     * Vacía el cache. Se invoca tras una operación de escritura para que la
     * siguiente consulta refleje el clúster real.
     */
    public void clearAll() {
        QuarkusTransaction.requiringNew().run(() -> repository.deleteAll());
        log.info("Cache de respuestas invalidado tras una operación de escritura");
    }

    /**
     * Elimina las entradas vencidas.
     */
    public void purgeExpired() {
        OffsetDateTime threshold = OffsetDateTime.now().minusSeconds(ttlSeconds);
        QuarkusTransaction.requiringNew().run(() -> repository.delete("createdAt < ?1", threshold));
    }
}
