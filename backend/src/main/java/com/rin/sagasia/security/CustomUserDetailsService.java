package com.rin.sagasia.security;

import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Accepts an email address (any letter case) or a name/username.
     * A name or username signs in only when exactly one user has it; when two users share
     * a name, they must use their email instead. Inactive users are refused.
     */
    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String id = identifier == null ? "" : identifier.trim();
        Optional<User> user = id.contains("@")
                ? single(userRepository.findAllByEmailIgnoreCase(id))
                : single(userRepository.findAllByNameIgnoreCase(id))
                        .or(() -> single(userRepository.findAllByUsernameIgnoreCase(id)))
                        .or(() -> single(userRepository.findAllByEmailIgnoreCase(id)));
        return user
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .map(UserPrincipal::fromUser)
                .orElseThrow(() -> new UsernameNotFoundException("No single active user matches the identifier"));
    }

    private static Optional<User> single(List<User> matches) {
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }
}
