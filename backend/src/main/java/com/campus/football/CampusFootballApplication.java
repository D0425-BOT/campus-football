package com.campus.football;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.campus.football.mapper")
public class CampusFootballApplication {
    public static void main(String[] args) {
        SpringApplication.run(CampusFootballApplication.class, args);
    }
}
