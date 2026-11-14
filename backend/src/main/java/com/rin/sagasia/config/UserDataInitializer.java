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
            List<BusinessLine> defaultLines = List.of(
                    BusinessLine.builder()
                            .name("Healthcare")
                            .description("Healthcare sector, pharmaceutical institutions, clinical providers, and medical technology mandates.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(true)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Private Equity & Funds")
                            .description("Private equity firms, venture capital sponsors, LP networks, and special situation investment funds.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(true)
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
                            .name("Financial Advisory")
                            .description("Corporate finance, debt capital advisory, transaction structuring, and institutional valuation.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Networking & Partnerships")
                            .description("Cross-border syndicate groups, enterprise channel ecosystems, and bilateral business councils.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Technology & Digital")
                            .description("Enterprise software, digital transformation platforms, and technological infrastructure.")
                            .status(CommonStatus.ACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build(),
                    BusinessLine.builder()
                            .name("Infrastructure & Real Assets")
                            .description("Energy transition, transport corridors, logistics hubs, and core infrastructure development.")
                            .status(CommonStatus.INACTIVE)
                            .hasDealSide(false)
                            .createdByUser(admin)
                            .updatedByUser(admin)
                            .build()
            );
            businessLineRepository.saveAll(defaultLines);
            log.info("Default master business lines seeded (count: {})", defaultLines.size());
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
