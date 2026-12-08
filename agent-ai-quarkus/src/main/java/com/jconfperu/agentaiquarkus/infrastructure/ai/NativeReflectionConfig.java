package com.jconfperu.agentaiquarkus.infrastructure.ai;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * Registro de reflexión para la serialización/deserialización de los DTOs de
 * Gemini (chat y embeddings) en la imagen native. Sin esto, Jackson no ve las
 * propiedades (p. ej. enviaba un {@code EmbedContentRequest} sin {@code content}).
 * Varias clases anidadas son package-private, por eso se referencian por nombre.
 */
@RegisterForReflection(
        classNames = {
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse",
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse$GeminiEmbeddingRequest",
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse$GeminiEmbeddingResponse",
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse$GeminiEmbeddingResponse$GeminiEmbeddingResponseValues",
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse$GeminiBatchEmbeddingRequest",
                "dev.langchain4j.model.googleai.GeminiEmbeddingRequestResponse$GeminiBatchEmbeddingResponse",
                "dev.langchain4j.model.googleai.GeminiGenerateContentRequest",
                "dev.langchain4j.model.googleai.GeminiGenerateContentRequest$GeminiTool",
                "dev.langchain4j.model.googleai.GeminiGenerateContentRequest$GeminiToolConfig",
                "dev.langchain4j.model.googleai.GeminiGenerateContentResponse",
                "dev.langchain4j.model.googleai.GeminiGenerateContentResponse$GeminiCandidate",
                "dev.langchain4j.model.googleai.GeminiGenerateContentResponse$GeminiUsageMetadata",
                "dev.langchain4j.model.googleai.GeminiContent",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiBlob",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiFunctionCall",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiFunctionResponse",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiFileData",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiExecutableCode",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiExecutableCode$GeminiLanguage",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiCodeExecutionResult",
                "dev.langchain4j.model.googleai.GeminiContent$GeminiPart$GeminiCodeExecutionResult$GeminiOutcome",
                "dev.langchain4j.model.googleai.GeminiFunctionDeclaration",
                "dev.langchain4j.model.googleai.GeminiFunctionCallingConfig",
                "dev.langchain4j.model.googleai.GeminiCountTokensRequest",
                "dev.langchain4j.model.googleai.GeminiCountTokensResponse"
        },
        methods = true,
        fields = true)
public class NativeReflectionConfig {
}
