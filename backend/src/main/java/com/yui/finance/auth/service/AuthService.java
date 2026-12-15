package com.yui.finance.auth.service;

import com.yui.finance.auth.domain.Role;
import com.yui.finance.auth.domain.User;
import com.yui.finance.auth.dto.AuthResponse;
import com.yui.finance.auth.dto.LoginRequest;
import com.yui.finance.auth.dto.RegisterRequest;
import com.yui.finance.auth.repository.UserRepository;
import com.yui.finance.auth.security.AuthenticatedUser;
import com.yui.finance.auth.security.JwtService;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.repository.CustomerRepository;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user authentication, customer self-registration, and current-session inspection.
 */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityUtils securityUtils;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            SecurityUtils securityUtils
    ) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.securityUtils = securityUtils;
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(Locale.ROOT), request.password())
        );
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        return toAuthResponse(principal);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                || customerRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Bu e-posta adresi zaten kayitli.");
        }
        if (customerRepository.existsByNationalId(request.nationalId().trim())) {
            throw new BusinessException(HttpStatus.CONFLICT, "NATIONAL_ID_ALREADY_EXISTS", "Bu T.C. kimlik numarasi zaten kayitli.");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CUSTOMER);
        user.setEnabled(true);
        user = userRepository.save(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setCustomerNo(generateCustomerNo());
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setNationalId(request.nationalId().trim());
        customer.setEmail(normalizedEmail);
        customer.setPhone(request.phone().trim());
        customer = customerRepository.save(customer);

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(),
                customer.getId(),
                user.getEmail(),
                customer.getFirstName() + " " + customer.getLastName(),
                user.getPasswordHash(),
                user.getRole(),
                user.isEnabled()
        );
        return toAuthResponse(principal);
    }

    public AuthResponse currentSession() {
        AuthenticatedUser currentUser = securityUtils.getCurrentUser();
        return new AuthResponse(
                null,
                "Bearer",
                jwtService.getExpirationMs(),
                currentUser.getUserId(),
                currentUser.getCustomerId(),
                currentUser.getEmail(),
                currentUser.getFullName(),
                currentUser.getRole()
        );
    }

    private AuthResponse toAuthResponse(AuthenticatedUser principal) {
        String token = jwtService.generateToken(principal);
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                principal.getUserId(),
                principal.getCustomerId(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getRole()
        );
    }

    private String generateCustomerNo() {
        int randomPart = ThreadLocalRandom.current().nextInt(100000, 999999);
        return "CUS-" + (System.currentTimeMillis() % 100000) + randomPart;
    }
}
