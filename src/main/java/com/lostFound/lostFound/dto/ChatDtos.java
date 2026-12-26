package com.lostFound.lostFound.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ChatDtos {
    public record ChatRequest(@NotBlank @Size(max=500) String message,
                              @Size(max=20) String topic, boolean useGemini) {}
    public record ChatResponse(String answer, String topic, boolean geminiAvailable, boolean generated) {}
}
