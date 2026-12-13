package com.movie.catalog_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class CatalogServiceApplication {

	public static void main(String[] args) {
		// Suất chiếu lưu theo giờ Việt Nam; container mặc định là UTC nên đặt cố định ở đây
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
		SpringApplication.run(CatalogServiceApplication.class, args);
	}

}
