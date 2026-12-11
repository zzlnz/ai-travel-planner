package com.travelplanner.ai;

import com.travelplanner.common.ApiException;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;

@Service
public class DeepSeekClient {

    private final String apiKey;
    private final String baseUrl;
    private final String modelId;

    public DeepSeekClient(
        @Value("${app.deepseek.api-key:}") String apiKey,
        @Value("${app.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
        @Value("${app.deepseek.model-id:deepseek-flash}") String modelId
    ) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.modelId = modelId;
    }

    public String chat(String prompt) {
        if (!StringUtils.hasText(apiKey)) {
            throw new ApiException(400, "请先在.env填写DEEPSEEK_API_KEY");
        }

        OpenAiChatModel model = OpenAiChatModel.builder()
            .apiKey(apiKey)
            .baseUrl(baseUrl)
            .modelName(modelId)
            .temperature(0.2)
            .responseFormat(ResponseFormat.JSON)
            .timeout(Duration.ofSeconds(120))
            .build();
        return cleanJson(model.chat(prompt));
    }

    private static String cleanJson(String text) {
        String cleaned = text == null ? "" : text.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?", "").replaceFirst("```$", "").trim();
        }
        return cleaned;
    }
}
