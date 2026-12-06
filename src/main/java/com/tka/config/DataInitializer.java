package com.tka.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.tka.entity.AmzProduct;
import com.tka.entity.AmzUser;
import com.tka.repository.AmzProductRepository;
import com.tka.repository.AmzRepository;

/**
 * Runs once at start-up on an empty database:
 *  - creates the admin account (amz.admin.email / amz.admin.password),
 *  - inserts a few demo products so the search / filter / sort features can be tried.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AmzRepository userRepository;
    private final AmzProductRepository productRepository;
    private final PasswordEncoder passwordEncoder;

    private final String adminEmail;
    private final String adminPassword;

    public DataInitializer(
            AmzRepository userRepository,
            AmzProductRepository productRepository,
            PasswordEncoder passwordEncoder,
            @Value("${amz.admin.email:admin@amz.com}") String adminEmail,
            @Value("${amz.admin.password:Admin@123}") String adminPassword) {

        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {

        if (!userRepository.existsByEmail(adminEmail)) {
            AmzUser admin = new AmzUser();
            admin.setName("Administrator");
            admin.setEmail(adminEmail);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole("ADMIN");
            userRepository.save(admin);
            log.info("Admin account created: {}", adminEmail);
        }

        if (productRepository.count() == 0) {
            productRepository.saveAll(List.of(
                    product("Laptop", "15.6 inch laptop, 16 GB RAM, 512 GB SSD, ideal for work and study.",
                            54999, 10, "Electronics", "/images/laptop.jpg"),
                    product("Wireless Headphones", "Bluetooth over-ear headphones with deep bass and 30 hour battery.",
                            2999, 25, "Electronics", "/images/headphones.jpg"),
                    product("Smartphone", "6.5 inch AMOLED display, 128 GB storage, 50 MP camera.",
                            19999, 15, "Mobiles", "/images/mobile.jpg"),
                    product("Smart Watch", "Fitness tracking, heart-rate monitor and 7 day battery life.",
                            4999, 20, "Wearables", "/images/watch.jpg"),
                    product("Running Shoes", "Lightweight breathable running shoes with cushioned sole.",
                            1999, 30, "Footwear", "/images/shoes.jpg")));
            log.info("Demo products inserted");
        }
    }

    private AmzProduct product(String name, String description, double price,
            int quantity, String category, String imageUrl) {

        AmzProduct p = new AmzProduct();
        p.setProductName(name);
        p.setDescription(description);
        p.setPrice(price);
        p.setQuantity(quantity);
        p.setCategory(category);
        p.setImageUrl(imageUrl);
        return p;
    }
}
