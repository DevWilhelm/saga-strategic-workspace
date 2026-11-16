package com.rin.sagasia.config;

import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class UserDataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final BusinessLineRepository businessLineRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    @Override
    public void run(String... args) {
        String adminEmail = appProperties.getSecurity().getSeed().getAdmin().getEmail();
        String adminPassword = appProperties.getSecurity().getSeed().getAdmin().getPassword();

        User admin = null;
        if (adminEmail != null && !adminEmail.isBlank() && adminPassword != null && !adminPassword.isBlank()) {
            admin = userRepository.findByEmail(adminEmail.trim()).orElse(null);
            if (admin == null) {
                admin = User.builder()
                        .name("Administrator")
                        .code("ADM-001")
                        .displayName("Admin")
                        .username("admin")
                        .email(adminEmail.trim())
                        .password(passwordEncoder.encode(adminPassword))
                        // The bootstrap account is the Super Admin: the only role that can create Admins.
                        .role(Role.SUPER_ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build();
                admin = userRepository.save(admin);
                log.info("Super Admin user successfully initialized.");
            } else if (admin.getRole() == Role.ADMIN && !userRepository.existsByRole(Role.SUPER_ADMIN)) {
                // Databases seeded before this change have no Super Admin, so nobody could create Admins.
                // Promote the configured bootstrap account once; later runs find a Super Admin and skip this.
                admin.setRole(Role.SUPER_ADMIN);
                userRepository.save(admin);
                log.warn("Promoted the seed admin account ({}) to SUPER_ADMIN: no Super Admin existed.", adminEmail.trim());
            }
        }

        if (businessLineRepository.count() == 0) {
            // The client's services, as on sagasiaconsulting.com/services (shown as "Services" in the UI).
            // Only an empty table is seeded: existing databases keep their own list.
            List<BusinessLine> defaultLines = List.of(
                    BusinessLine.builder()
                            .name("Strategy & Growth")
                            .description("Growth strategy, opportunity prioritisation and market planning.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Financial / M&A")
                            .description("Strategic transactions and capital raising, from start to close.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(true)
                            .usesFaPipeline(true)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Digital Transformation")
                            .description("Digital business models, operations and customer experience.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Operational Transformation")
                            .description("Efficient, resilient and scalable operations.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Customized Services")
                            .description("Competitive, regulatory and market intelligence for high-stakes situations.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build()
            );
            businessLineRepository.saveAll(defaultLines);
            log.info("Default services seeded (count: {})", defaultLines.size());
        } else if (businessLineRepository.findByUsesFaPipelineTrue().isEmpty()) {
            final User creator = admin;
            businessLineRepository.findByNameIgnoreCase("Financial / M&A").ifPresentOrElse(
                    bl -> {
                        bl.setUsesFaPipeline(true);
                        bl.setHasDealSide(true);
                        businessLineRepository.save(bl);
                    },
                    () -> {
                        businessLineRepository.save(BusinessLine.builder()
                                .name("Financial / M&A")
                                .description("Strategic transactions and capital raising, from start to close.")
                                .status(CommonStatus.ACTIVE)
                                .hasDealSide(true)
                                .usesFaPipeline(true)
                                .createdByUser(creator)
                                .updatedByUser(creator)
                                .build());
                    }
            );
        }
    }
}
