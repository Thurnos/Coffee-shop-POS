package com.brewpos.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Used by database/build-database.sh: start the application only long enough for Flyway to build or upgrade the
 * database (this happens while the application starts) and for the owner login to be created, then exit.
 * Active only with --brew.migrate-only=true.
 */
@Component
@Order(100)        // after OwnerBootstrap (order 10)
@ConditionalOnProperty(name = "brew.migrate-only", havingValue = "true")
public class MigrateOnlyRunner implements ApplicationRunner {
    private final ApplicationContext context;

    public MigrateOnlyRunner(ApplicationContext context) {
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        System.out.println("Database is up to date. Exiting (migrate-only mode).");
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}
