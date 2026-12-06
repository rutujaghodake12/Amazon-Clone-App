package com.tka.service;

import com.tka.dto.ChatResponse;

public interface AmzChatbotService {

    /**
     * Answers a customer question.
     *
     * @param userId logged-in customer id, or null for a visitor
     * @param message the text typed by the customer
     */
    ChatResponse chat(Long userId, String message);
}
