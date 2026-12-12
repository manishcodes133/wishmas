package com.wishmas;

import org.springframework.boot.SpringApplication;

public class TestWishmasBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(WishmasBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
