package kg.savebite.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SaveBiteApplication {
    public static void main(String[] args) {
        SpringApplication.run(SaveBiteApplication.class, args);
    }
}
