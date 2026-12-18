package com.shelfswap.support;

import com.shelfswap.support.config.RunSettings;
import com.shelfswap.support.config.ShelfSwapProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(ShelfSwapProperties.class)
public class ShelfSwapSupportApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShelfSwapSupportApplication.class, args);
    }

    /** The switches in effect, starting from the command line / application.yml. */
    @Bean
    RunSettings runSettings(ShelfSwapProperties properties) {
        return new RunSettings(properties);
    }
}
