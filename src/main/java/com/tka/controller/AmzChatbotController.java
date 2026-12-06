package com.tka.controller;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tka.dto.ChatResponse;
import com.tka.service.AmzChatbotService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

/** REST endpoint used by the floating chat widget on every page. */
@RestController
@RequestMapping("/chatbot")
public class AmzChatbotController {

    private static final Logger log = LoggerFactory.getLogger(AmzChatbotController.class);

    private final AmzChatbotService chatbotService;

    public AmzChatbotController(AmzChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping(value = "/ask",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ChatResponse ask(@RequestBody Map<String, String> body, HttpSession session) {

        String message = body.getOrDefault("message", "");

        if (message.length() > 500) {
            message = message.substring(0, 500);
        }

        try {
            return chatbotService.chat(SessionUtil.getUserId(session), message);

        } catch (Exception e) {
            log.error("Chatbot failed", e);
            return new ChatResponse(
                    "Sorry, I ran into a problem. Please try again in a moment.",
                    List.of(), List.of("Help"));
        }
    }
}
