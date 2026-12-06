package com.tka.dto;

import java.util.List;

/** Response returned by the chatbot REST endpoint. */
public record ChatResponse(String reply,
                           List<ProductLink> products,
                           List<String> suggestions) {

    /** A product the assistant wants to show as a clickable link. */
    public record ProductLink(Long id, String name, String price, String url) {
    }
}
