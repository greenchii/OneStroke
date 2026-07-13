package com.onestroke.onestroke;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.onestroke.onestroke.mapper")
@SpringBootApplication
public class OneStrokeApplication {

    public static void main(String[] args) {
        SpringApplication.run(OneStrokeApplication.class, args);
    }
}
