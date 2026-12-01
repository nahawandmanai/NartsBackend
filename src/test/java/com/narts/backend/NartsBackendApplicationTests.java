package com.narts.backend;

import com.narts.backend.book.BookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Starts the whole application on an in-memory H2 database, so no PostgreSQL is needed to run the tests. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:narts;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class NartsBackendApplicationTests {

    @Autowired
    private BookRepository books;

    @Test
    void contextLoadsAndSeedsSampleBooks() {
        assertThat(books.count()).isPositive();
    }
}
