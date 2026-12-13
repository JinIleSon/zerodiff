package com.zerodiff.webhook;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookService webhookService;

    /** 토스페이먼츠 개발자센터에 등록하는 웹훅 URL. 200을 받지 못하면 PG가 최대 7회 재전송한다. */
    @PostMapping("/api/webhooks/toss")
    public ResponseEntity<Void> toss(@RequestBody String payload) {
        webhookService.receive(payload).ifPresent(webhookService::process);
        return ResponseEntity.ok().build();
    }
}
