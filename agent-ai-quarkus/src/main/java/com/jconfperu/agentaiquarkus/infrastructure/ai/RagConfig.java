package com.jconfperu.agentaiquarkus.infrastructure.ai;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Configura el pipeline de RAG con las piezas nativas de LangChain4j (sin la
 * extensión EasyRAG, que no soporta native): un {@link ContentRetriever} sobre
 * pgvector y un {@link RetrievalAugmentor} que Quarkus LangChain4j inyecta
 * automáticamente en los {@code @AiService} (ReadAgent y KnowledgeAgent).
 */
@ApplicationScoped
public class RagConfig {

    /**
     * Crea el augmentor que recupera los fragmentos más relevantes del corpus.
     *
     * @param embeddingStore store vectorial (pgvector)
     * @param embeddingModel modelo de embeddings (Gemini)
     * @param maxResults     número máximo de fragmentos por consulta
     * @return el augmentor que usarán los AI services
     */
    @Produces
    @ApplicationScoped
    public RetrievalAugmentor retrievalAugmentor(EmbeddingStore<TextSegment> embeddingStore,
                                                  EmbeddingModel embeddingModel,
                                                  @ConfigProperty(name = "app.rag.max-results",
                                                          defaultValue = "3") int maxResults) {
        ContentRetriever retriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(maxResults)
                .build();

        return DefaultRetrievalAugmentor.builder()
                .contentRetriever(retriever)
                .build();
    }
}
