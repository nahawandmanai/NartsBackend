package com.narts.backend.book;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Inserts any of the sample books that are not in the database yet (matched by title). */
@Component
public class BookSeeder implements CommandLineRunner {

    private final BookRepository books;

    public BookSeeder(BookRepository books) {
        this.books = books;
    }

    @Override
    public void run(String... args) {
        List<Book> samples = List.of(
                new Book("Forêt magique", "40 pages d'arbres enchantés, de fées et d'animaux de la forêt.",
                        new BigDecimal("12.90"), null, 25),
                new Book("Rêves d'océan", "Plongez parmi les récifs de corail, les baleines et les trésors cachés.",
                        new BigDecimal("11.50"), null, 30),
                new Book("Mandalas zen", "Des mandalas relaxants pour adultes, imprimés sur papier épais.",
                        new BigDecimal("14.00"), null, 15),
                new Book("Couleurs de Tunisie", "Portes de Sidi Bou Saïd, mosaïques, souks et jasmin à colorier.",
                        new BigDecimal("13.50"), null, 20)
        );
        books.saveAll(samples.stream()
                .filter(book -> !books.existsByTitle(book.getTitle()))
                .toList());
    }
}
