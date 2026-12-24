package com.conphinity.bank.security;

import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;

    public CustomUserDetailsService(UserRepository userRepository, CustomerRepository customerRepository) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
    }

    /**
     * Used by AuthenticationManager during login. The generic message avoids account enumeration.
     * Not @Transactional: throwing from here would mark the login transaction rollback-only, which
     * turned an unknown email into a 500 and lost the audit row.
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return toPrincipal(user);
    }

    /** Used by JwtAuthenticationFilter on every authenticated request, so deactivated users are rejected. */
    @Transactional(readOnly = true)
    public Optional<UserPrincipal> findPrincipalById(Long userId) {
        return userRepository.findById(userId).map(this::toPrincipal);
    }

    private UserPrincipal toPrincipal(User user) {
        Long customerId = customerRepository.findByUser_UserId(user.getUserId())
                .map(Customer::getCustomerId)
                .orElse(null);
        return new UserPrincipal(
                user.getUserId(),
                customerId,
                user.getEmail(),
                user.getPasswordHash(),
                user.getRole(),
                user.isActive());
    }
}
