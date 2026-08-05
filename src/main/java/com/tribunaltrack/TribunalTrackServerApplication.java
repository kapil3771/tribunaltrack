package com.tribunaltrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling // <-- ADD THIS
public class TribunalTrackServerApplication {
	public static void main(String[] args) {
		SpringApplication.run(TribunalTrackServerApplication.class, args);
	}
}