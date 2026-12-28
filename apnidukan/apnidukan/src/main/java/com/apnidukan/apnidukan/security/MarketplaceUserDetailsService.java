package com.apnidukan.apnidukan.security;

import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

@Service
public class MarketplaceUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    public MarketplaceUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(username.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(),
                user.getAccountStatus(), user.isEmailVerified(),
                user.getRoles().stream().map(role -> role.getRoleName()).collect(Collectors.toSet()), null);
    }
}
