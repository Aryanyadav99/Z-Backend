package com.z;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ZBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(ZBackendApplication.class, args);
	}

}
