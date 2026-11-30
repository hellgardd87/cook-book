package ru.kultishov.cookbook;

import org.springframework.boot.SpringApplication;

public class TestCookBookApplication {

    public static void main(String[] args) {
        SpringApplication.from(CookBookApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
