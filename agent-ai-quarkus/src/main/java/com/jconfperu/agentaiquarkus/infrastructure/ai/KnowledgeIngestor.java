package com.jconfperu.agentaiquarkus.infrastructure.ai;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import io.agroal.api.AgroalDataSource;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

/**
 * Ingesta del corpus RAG en pgvector. Se ejecuta al arrancar y es <b>idempotente</b>:
 * si la tabla ya tiene embeddings no vuelve a llamar al modelo (evita coste y
 * latencia en cada cold start). Implementación propia para que la imagen native
 * no dependa de EasyRAG/Tika.
 */
@ApplicationScoped
@Slf4j
public class KnowledgeIngestor {

    /** Documentos del corpus, en orden. Deben existir en src/main/resources/documents. */
    private static final List<String> DOCUMENTS = List.of(
            "01-pods-y-fases.md",
            "02-workloads-deployments.md",
            "03-services-y-networking.md",
            "04-crashloopbackoff.md",
            "05-imagepullbackoff.md",
            "06-oomkilled.md",
            "07-pending-scheduling.md",
            "08-guia-diagnostico-agente.md");

    private final EmbeddingStore<TextSegment> embeddingStore;
    private final EmbeddingModel embeddingModel;
    private final AgroalDataSource dataSource;
    private final int segmentSize;
    private final int segmentOverlap;

    @Inject
    public KnowledgeIngestor(EmbeddingStore<TextSegment> embeddingStore,
                             EmbeddingModel embeddingModel,
                             AgroalDataSource dataSource,
                             @ConfigProperty(name = "app.rag.segment-size", defaultValue = "300") int segmentSize,
                             @ConfigProperty(name = "app.rag.segment-overlap", defaultValue = "30") int segmentOverlap) {
        this.embeddingStore = embeddingStore;
        this.embeddingModel = embeddingModel;
        this.dataSource = dataSource;
        this.segmentSize = segmentSize;
        this.segmentOverlap = segmentOverlap;
    }

    /**
     * Ingesta el corpus si el store está vacío.
     *
     * @param event evento de arranque
     */
    void onStart(@Observes StartupEvent event) {
        try {
            long existing = countEmbeddings();
            if (existing > 0) {
                log.info("RAG: {} embeddings ya presentes; no se re-ingesta el corpus", existing);
                return;
            }
            ingest();
        } catch (Exception e) {
            log.warn("RAG: no se pudo ingestar el corpus: {}", e.toString());
        }
    }

    private void ingest() throws Exception {
        DocumentSplitter splitter = DocumentSplitters.recursive(segmentSize, segmentOverlap);
        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .documentSplitter(splitter)
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .build();

        int files = 0;
        for (String name : DOCUMENTS) {
            try (InputStream in = getClass().getClassLoader().getResourceAsStream("documents/" + name)) {
                if (in == null) {
                    log.warn("RAG: documento no encontrado en el classpath: documents/{}", name);
                    continue;
                }
                String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                ingestor.ingest(Document.from(text));
                files++;
            }
        }
        log.info("RAG: corpus ingestado ({} documentos, segmentos de {}/{})",
                files, segmentSize, segmentOverlap);
    }

    private long countEmbeddings() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select count(*) from kb_embeddings")) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        }
    }
}
