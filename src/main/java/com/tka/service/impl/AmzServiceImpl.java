package com.tka.service.impl;

import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tka.entity.AmzUser;
import com.tka.exception.CustomerNotFoundException;
import com.tka.exception.InvalidLoginException;
import com.tka.exception.InvalidPasswordException;
import com.tka.repository.AmzRepository;
import com.tka.service.AmzService;

@Service
public class AmzServiceImpl implements AmzService {

    private static final Logger log = LoggerFactory.getLogger(AmzServiceImpl.class);

    /** at least 8 characters, with at least one letter and one digit */
    private static final Pattern PASSWORD_POLICY =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,}$");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[\\w.+\\-]+@[\\w\\-]+(\\.[\\w\\-]+)+$");

    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\d{10}$");

    private final AmzRepository amzRepository;
    private final PasswordEncoder passwordEncoder;

    public AmzServiceImpl(
            AmzRepository amzRepository,
            PasswordEncoder passwordEncoder) {

        this.amzRepository = amzRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public AmzUser registerUser(AmzUser user) {

        if (user.getName() == null || user.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Name is required");
        }

        if (user.getEmail() == null
                || !EMAIL_PATTERN.matcher(user.getEmail().trim()).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }

        validatePasswordPolicy(user.getPassword());

        String email = user.getEmail().trim().toLowerCase();

        if (amzRepository.existsByEmail(email)) {
            log.warn("Registration rejected, email already registered: {}", email);
            throw new IllegalArgumentException("Email already registered");
        }

        user.setName(user.getName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole("CUSTOMER");

        AmzUser saved = amzRepository.save(user);
        log.info("New customer registered: id={}, email={}", saved.getUserId(), email);
        return saved;
    }

    @Override
    public AmzUser loginUser(String email, String password) {

        String normalized = email == null ? "" : email.trim().toLowerCase();

        AmzUser user = amzRepository.findByEmail(normalized)
                .filter(u -> password != null
                        && passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(() -> {
                    log.warn("Failed login attempt for email: {}", normalized);
                    return new InvalidLoginException("Invalid email or password");
                });

        log.info("Customer logged in: id={}, role={}", user.getUserId(), user.getRole());
        return user;
    }

    @Override
    public AmzUser getUserById(Long userId) {

        return amzRepository.findById(userId)
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found with id " + userId));
    }

    @Override
    @Transactional
    public AmzUser updateCustomerProfile(Long userId, AmzUser user) {

        AmzUser existingUser = getUserById(userId);

        if (user.getName() == null || user.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty");
        }

        String phone = user.getPhone() == null ? "" : user.getPhone().trim();
        if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
            throw new IllegalArgumentException("Phone number must be exactly 10 digits");
        }

        existingUser.setName(user.getName().trim());
        existingUser.setPhone(phone.isEmpty() ? null : phone);
        existingUser.setAddress(user.getAddress() == null
                || user.getAddress().trim().isEmpty() ? null : user.getAddress().trim());

        return amzRepository.save(existingUser);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, String oldPassword,
            String newPassword, String confirmPassword) {

        AmzUser user = getUserById(userId);

        if (oldPassword == null
                || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new InvalidPasswordException("Old password is incorrect");
        }

        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new InvalidPasswordException(
                    "New password and confirm password do not match");
        }

        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new InvalidPasswordException(
                    "New password must be different from the old password");
        }

        validatePasswordPolicy(newPassword);

        user.setPassword(passwordEncoder.encode(newPassword));
        amzRepository.save(user);
    }

    private void validatePasswordPolicy(String password) {
        if (password == null || !PASSWORD_POLICY.matcher(password).matches()) {
            throw new InvalidPasswordException(
                    "Password must be at least 8 characters and contain a letter and a digit");
        }
    }
}
