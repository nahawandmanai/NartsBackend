package com.narts.backend.book;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Inserts a few sample books the first time the app starts on an empty database. */
@Component
public class BookSeeder implements CommandLineRunner {

    private final BookRepository books;

    public BookSeeder(BookRepository books) {
        this.books = books;
    }

    @Override
    public void run(String... args) {
        if (books.count() > 0) {
            return;
        }
        books.saveAll(List.of(
                new Book("Forêt magique", "40 pages d'arbres enchantés, de fées et d'animaux de la forêt.",
                        new BigDecimal("12.90"), null, 25),
                new Book("Rêves d'océan", "Plongez parmi les récifs de corail, les baleines et les trésors cachés.",
                        new BigDecimal("11.50"), null, 30),
                new Book("Mandalas zen", "Des mandalas relaxants pour adultes, imprimés sur papier épais.",
                        new BigDecimal("14.00"), null, 15)
        ));
    }
}
