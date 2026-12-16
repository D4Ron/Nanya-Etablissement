package com.nanya.etablissement.tutor;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The tutor on Claude (Anthropic Messages API, official Java SDK). Active when an API key is
 * configured (nanya.tutor.anthropic-api-key, or ANTHROPIC_API_KEY in the environment); the
 * model is configurable (nanya.tutor.model). Low effort: short, quick answers for pupils.
 * Server-side refusal fallbacks are on.
 */
@Slf4j
@Component
public class ClaudeTutorClient implements TutorClient {

    private final AnthropicClient client;
    private final String model;

    public ClaudeTutorClient(@Value("${nanya.tutor.anthropic-api-key:${ANTHROPIC_API_KEY:}}") String apiKey,
                             @Value("${nanya.tutor.model:claude-opus-5-5}") String model) {
        this.client = apiKey == null || apiKey.isBlank() ? null : AnthropicOkHttpClient.builder().apiKey(apiKey).build();
        this.model = model;
    }

    @Override
    public boolean available() {
        return client != null;
    }

    @Override
    public String reply(String systemPrompt, List<Turn> conversation) {
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(4000L)
                .system(systemPrompt)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault();
        for (Turn t : conversation) {
            if (t.fromLearner()) {
                params.addUserMessage(t.text());
            } else {
                params.addAssistantMessage(t.text());
            }
        }
        BetaMessage response = client.beta().messages().create(params.build());
        if (response.stopReason().map(r -> r.equals(BetaStopReason.REFUSAL)).orElse(false)) {
            return "Je ne peux pas t'aider sur ce point. Revenons à ta leçon : sur quoi bloques-tu ?";
        }
        StringBuilder sb = new StringBuilder();
        response.content().forEach(block -> block.text().ifPresent(t -> sb.append(t.text())));
        return sb.toString().trim();
    }
}
