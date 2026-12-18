package com.shelfswap.support;

import com.shelfswap.support.config.ShelfSwapProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ShelfSwapProperties.class)
public class ShelfSwapSupportApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShelfSwapSupportApplication.class, args);
    }
}
