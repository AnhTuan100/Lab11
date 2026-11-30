package bookstore.catalog;

import jakarta.persistence.Entity;
import org.javamoney.moneta.Money;
import org.salespointframework.catalog.Product;

@Entity
public class Book extends Product {
    private String author;
    private String isbn;
    private String description;

    protected Book() {
    }

    public Book(String name, String author, String isbn, long price, String description) {
        super(name, Money.of(price, "VND"));
        this.author = author;
        this.isbn = isbn;
        this.description = description;
    }

    public String getAuthor() {
        return author;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getDescription() {
        return description;
    }
}
