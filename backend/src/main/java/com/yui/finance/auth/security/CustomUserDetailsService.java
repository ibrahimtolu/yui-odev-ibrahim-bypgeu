package com.yui.finance.auth.security;

import com.yui.finance.auth.domain.User;
import com.yui.finance.auth.repository.UserRepository;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.repository.CustomerRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads {@link AuthenticatedUser} principals by email address together with any linked customer profile.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;

    public CustomUserDetailsService(UserRepository userRepository, CustomerRepository customerRepository) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUser loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Kullanici bulunamadi: " + email));

        Customer customer = customerRepository.findByUserId(user.getId()).orElse(null);
        Long customerId = customer != null ? customer.getId() : null;
        String fullName = customer != null
                ? customer.getFirstName() + " " + customer.getLastName()
                : "System Admin";

        return new AuthenticatedUser(
                user.getId(),
                customerId,
                user.getEmail(),
                fullName,
                user.getPasswordHash(),
                user.getRole(),
                user.isEnabled()
        );
    }
}
