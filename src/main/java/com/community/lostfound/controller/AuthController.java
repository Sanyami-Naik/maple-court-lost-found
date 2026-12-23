package com.community.lostfound.controller;

import com.community.lostfound.dto.RegisterRequest;
import com.community.lostfound.dto.UserResponse;
import com.community.lostfound.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record SessionResponse(boolean authenticated, String name, String email, String role,
                                  String csrfToken, String csrfHeaderName) {}

    @GetMapping("/session")
    public ResponseEntity<SessionResponse> session(@AuthenticationPrincipal UserDetails user, CsrfToken csrf) {
        String role = user == null ? null : user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst().orElse(null);

        String email = user == null ? null : user.getUsername();
        String name = user == null ? null : authService.findNameByEmail(email);
        var body = new SessionResponse(user != null, name, email,
                role, csrf.getToken(), csrf.getHeaderName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse signup(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }
}

