package com.evgrid.common.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public record TokenRequest(@NotBlank String username, String password, String role) {}

    public record TokenResponse(
            String accessToken,
            String tokenType,
            String username,
            String role,
            Instant expiresAt
    ) {}

    @PostMapping("/token")
    public TokenResponse issueToken(@Valid @RequestBody TokenRequest request) {
        String normalizedUser = request.username().trim();
        String requestedRole = request.role() != null ? request.role().trim().toUpperCase() : "DRIVER";
        if (!requestedRole.equals("DRIVER") && !requestedRole.equals("OPERATOR")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be DRIVER or OPERATOR");
        }
        String token = jwtService.generateToken(normalizedUser, requestedRole);
        var claims = jwtService.validateAndParse(token).orElseThrow();
        return new TokenResponse(token, "Bearer", claims.subject(), claims.role(), claims.expiresAt());
    }

    @GetMapping("/demo-accounts")
    public List<Map<String, String>> demoAccounts() {
        return List.of(
                Map.of("username", "ev-driver-1", "role", "DRIVER", "label", "EV Driver"),
                Map.of("username", "operator-admin", "role", "OPERATOR", "label", "Network Operator")
        );
    }
}
