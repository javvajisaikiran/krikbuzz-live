package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.ChatDtos.*;
import com.krikbuzz.live.security.CustomUserPrincipal;
import com.krikbuzz.live.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {
    private final ChatService chatService;
    public ChatController(ChatService chatService) { this.chatService = chatService; }
    @GetMapping public ChatHistoryResponse history(@PathVariable("id") String matchId) { return chatService.getHistory(matchId); }
    @PostMapping public ResponseEntity<ChatMessageDto> post(@PathVariable("id") String matchId, @AuthenticationPrincipal CustomUserPrincipal p, @Valid @RequestBody ChatRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.postMessage(matchId, p, req));
    }
}
