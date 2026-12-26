package com.tomato.tomato_live.support;

import com.tomato.tomato_live.user.User;
import com.tomato.tomato_live.user.UserRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    private final SupportService supportService;
    private final UserRepository userRepository;

    public SupportController(
            SupportService supportService,
            UserRepository userRepository) {
        this.supportService = supportService;
        this.userRepository = userRepository;
    }

    @PostMapping("/ask")
    public ResponseEntity<SupportResponse> askQuestion(
            @RequestBody @Valid SupportRequest request,
            Authentication authentication) {

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        return ResponseEntity.ok(
                supportService.answerQuestion(request, user.getId())
        );
    }
}