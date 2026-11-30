package bookstore.config;

import bookstore.catalog.Book;
import bookstore.catalog.BookCatalog;
import org.salespointframework.core.DataInitializer;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Quantity;
import org.salespointframework.useraccount.Password.UnencryptedPassword;
import org.salespointframework.useraccount.Role;
import org.salespointframework.useraccount.UserAccountManagement;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@org.springframework.context.annotation.Configuration
public class Configuration {
    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/checkout", "/orders/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/cart", false).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/"))
                .build();
    }

    @Bean
    DataInitializer sampleData(BookCatalog catalog, UniqueInventory<UniqueInventoryItem> inventory,
                               UserAccountManagement accounts) {
        return () -> {
            if (accounts.findByUsername("student").isEmpty()) {
                accounts.create("student", UnencryptedPassword.of("Bookstore123!"), Role.of("CUSTOMER"));
                accounts.create("reader", UnencryptedPassword.of("Bookstore123!"), Role.of("CUSTOMER"));
            }
            if (catalog.count() == 0) {
                String[][] books = {
                        {"Lập trình Java cơ bản", "Nguyễn Minh", "9786040000001", "125000", "Nền tảng Java, lập trình hướng đối tượng và bài tập thực hành."},
                        {"Thiết kế phần mềm", "Trần Anh", "9786040000002", "165000", "Từ yêu cầu đến kiến trúc và thiết kế hệ thống."},
                        {"Cơ sở dữ liệu", "Lê Hà", "9786040000003", "145000", "Mô hình quan hệ, SQL và giao dịch dữ liệu."},
                        {"Cấu trúc dữ liệu", "Phạm Linh", "9786040000004", "135000", "Danh sách, cây, đồ thị và các thuật toán cơ bản."},
                        {"Kiểm thử phần mềm", "Hoàng Nam", "9786040000005", "155000", "Thiết kế ca kiểm thử và kiểm thử tích hợp."},
                        {"Nhập môn kiến trúc", "Vũ Mai", "9786040000006", "175000", "Phân chia thành phần và mô hình hóa ứng dụng."}
                };
                for (var row : books) {
                    var book = catalog.save(new Book(row[0], row[1], row[2], Long.parseLong(row[3]), row[4]));
                    inventory.save(new UniqueInventoryItem(book, Quantity.of(10)));
                }
            }
        };
    }
}
