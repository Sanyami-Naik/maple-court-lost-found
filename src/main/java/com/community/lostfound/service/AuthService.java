package com.community.lostfound.service;

import com.community.lostfound.dto.RegisterRequest;
import com.community.lostfound.dto.UserResponse;
import com.community.lostfound.entity.AppUser;
import com.community.lostfound.repository.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AuthService(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public String findNameByEmail(String email) {
        return users.findByEmailIgnoreCase(email).map(AppUser::getName).orElse(null);
    }

    public UserResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 bytes");
        }
        rejectDuplicate(request.email());

        AppUser user = new AppUser(request.name(), request.email(),
                encoder.encode(request.password()), AppUser.Role.RESIDENT);
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            // Another signup may have committed between the lookup and insert.
            rejectDuplicate(request.email());
            throw ex;
        }
    }

    private void rejectDuplicate(String email) {
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
    }
}
