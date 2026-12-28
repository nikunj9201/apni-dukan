package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.config.AdminBootstrapRunner;
import com.apnidukan.apnidukan.entity.Role;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.repository.RoleRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminBootstrapRunnerTests {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final RoleRepository roleRepository = mock(RoleRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final Role adminRole = role("ADMIN");

    @Test
    void createsAnActiveVerifiedAdminWithEncodedPassword() {
        when(roleRepository.findByRoleName("ADMIN")).thenReturn(Optional.of(adminRole));
        when(userRepository.findByEmail("nikunjpatidar8888@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("test-password")).thenReturn("bcrypt-hash");

        runner().run(new DefaultApplicationArguments(new String[0]));

        var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User created = userCaptor.getValue();
        assertThat(created.getEmail()).isEqualTo("nikunjpatidar8888@gmail.com");
        assertThat(created.getFullName()).isEqualTo("Administrator");
        assertThat(created.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(created.getAccountStatus()).isEqualTo("ACTIVE");
        assertThat(created.isEmailVerified()).isTrue();
        assertThat(created.getRoles()).containsExactly(adminRole);
        verify(passwordEncoder).encode("test-password");
    }

    @Test
    void upgradesExistingUserWithoutRemovingTheirOtherRoles() {
        Role customerRole = role("CUSTOMER");
        User existing = new User();
        existing.setId(7L);
        existing.setEmail("nikunjpatidar8888@gmail.com");
        existing.setRoles(new HashSet<>(Set.of(customerRole)));
        when(roleRepository.findByRoleName("ADMIN")).thenReturn(Optional.of(adminRole));
        when(userRepository.findByEmail("nikunjpatidar8888@gmail.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.encode("test-password")).thenReturn("bcrypt-hash");

        runner().run(new DefaultApplicationArguments(new String[0]));

        assertThat(existing.getRoles()).containsExactlyInAnyOrder(customerRole, adminRole);
        assertThat(existing.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(existing.getAccountStatus()).isEqualTo("ACTIVE");
        assertThat(existing.isEmailVerified()).isTrue();
        verify(userRepository).saveAndFlush(existing);
    }

    private AdminBootstrapRunner runner() {
        return new AdminBootstrapRunner(userRepository, roleRepository, passwordEncoder,
                " NikunjPatidar8888@Gmail.com ", "test-password", "Administrator");
    }

    private Role role(String name) {
        Role role = new Role();
        role.setId(name.equals("ADMIN") ? 1L : 2L);
        role.setRoleName(name);
        return role;
    }
}
