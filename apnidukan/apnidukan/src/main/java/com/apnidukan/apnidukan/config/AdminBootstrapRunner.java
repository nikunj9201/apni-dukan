package com.apnidukan.apnidukan.config;

import com.apnidukan.apnidukan.entity.Role;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.repository.RoleRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Component
@ConditionalOnProperty(prefix = "app.admin-bootstrap", name = "enabled", havingValue = "true")
public class AdminBootstrapRunner implements ApplicationRunner {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String fullName;

    public AdminBootstrapRunner(UserRepository userRepository,
                                RoleRepository roleRepository,
                                PasswordEncoder passwordEncoder,
                                @Value("${app.admin-bootstrap.email:}") String email,
                                @Value("${app.admin-bootstrap.password:}") String password,
                                @Value("${app.admin-bootstrap.full-name:Administrator}") String fullName) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD are required when admin bootstrap is enabled");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Admin bootstrap password must not exceed 72 UTF-8 bytes");
        }

        Role adminRole = roleRepository.findByRoleName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("Required ADMIN role is not configured"));
        User user = userRepository.findByEmail(normalizedEmail).orElseGet(User::new);
        if (user.getId() == null) {
            user.setEmail(normalizedEmail);
            user.setFullName(fullName.trim());
            user.setMobileVerified(false);
            user.setRoles(new HashSet<>());
        }

        user.setPasswordHash(passwordEncoder.encode(password));
        user.setAccountStatus("ACTIVE");
        user.setEmailVerified(true);
        Set<Role> roles = user.getRoles();
        roles.add(adminRole);
        userRepository.saveAndFlush(user);
    }
}
