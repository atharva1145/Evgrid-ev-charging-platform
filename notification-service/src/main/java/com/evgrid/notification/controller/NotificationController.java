package com.evgrid.notification.controller;

import com.evgrid.notification.domain.NotificationEntity;
import com.evgrid.notification.service.NotificationRelayService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "*")
public class NotificationController {

    private final NotificationRelayService relayService;

    public NotificationController(NotificationRelayService relayService) {
        this.relayService = relayService;
    }

    @GetMapping
    public List<NotificationEntity> listNotifications(@RequestParam(required = false) String userId) {
        return relayService.recentNotifications(userId);
    }
}
