package bookstore;

import bookstore.catalog.BookCatalog;
import bookstore.order.CheckoutService;
import jakarta.servlet.http.HttpSession;

import java.security.Principal;
import java.util.Locale;
import java.util.UUID;

import org.javamoney.moneta.Money;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.order.Cart;
import org.salespointframework.order.Order;
import org.salespointframework.order.Order.OrderIdentifier;
import org.salespointframework.order.OrderManagement;
import org.salespointframework.order.OrderCompletionFailure;
import org.salespointframework.useraccount.UserAccountManagement;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class StoreController {
    private final BookCatalog catalog;
    private final UniqueInventory<UniqueInventoryItem> inventory;
    private final CheckoutService checkout;
    private final UserAccountManagement accounts;
    private final OrderManagement<Order> orders;

    public StoreController(BookCatalog catalog, UniqueInventory<UniqueInventoryItem> inventory,
                           CheckoutService checkout, UserAccountManagement accounts, OrderManagement<Order> orders) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.checkout = checkout;
        this.accounts = accounts;
        this.orders = orders;
    }

    private Cart cart(HttpSession session) {
        var cart = (Cart) session.getAttribute("cart");
        if (cart == null) {
            cart = new Cart();
            session.setAttribute("cart", cart);
        }
        return cart;
    }

    @ModelAttribute("signedIn")
    boolean signedIn(Principal principal) {
        return principal != null;
    }

    @GetMapping("/")
    String catalog(@RequestParam(defaultValue = "") String q, Model model) {
        var query = q.strip().toLowerCase(Locale.ROOT);
        model.addAttribute("books", catalog.findAll().stream()
                .filter(book -> (book.getName() + " " + book.getAuthor()).toLowerCase(Locale.ROOT).contains(query))
                .toList());
        model.addAttribute("q", q);
        model.addAttribute("inventory", inventory);
        return "catalog";
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/books/{id}")
    String detail(@PathVariable String id, Model model) {
        var book = catalog.findById(ProductIdentifier.of(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("book", book);
        model.addAttribute("stock", inventory.findByProduct(book).orElseThrow().getQuantity());
        return "book";
    }

    @GetMapping("/cart")
    String showCart(HttpSession session, Model model) {
        synchronized (session) {
            var cart = cart(session);
            if (session.getAttribute("checkoutToken") == null) {
                session.setAttribute("checkoutToken", UUID.randomUUID().toString());
            }
            model.addAttribute("cart", cart);
            model.addAttribute("total", cart.isEmpty() ? Money.of(0, "VND") : cart.getPrice());
            model.addAttribute("token", session.getAttribute("checkoutToken"));
        }
        return "cart";
    }

    @PostMapping("/cart/add")
    String add(@RequestParam String id, HttpSession session) {
        var book = catalog.findById(ProductIdentifier.of(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        synchronized (session) {
            var cart = cart(session);
            if (cart.getQuantity(book).getAmount().intValue() >= 99) {
                throw new IllegalArgumentException("Mỗi sách được chọn tối đa 99 cuốn.");
            }
            cart.addOrUpdateItem(book, 1);
        }
        return "redirect:/cart";
    }

    @PostMapping("/cart/update")
    String update(@RequestParam String item, @RequestParam int quantity, HttpSession session) {
        if (quantity < 1 || quantity > 99) {
            throw new IllegalArgumentException("Số lượng phải từ 1 đến 99.");
        }
        synchronized (session) {
            var cart = cart(session);
            var line = cart.getItem(item).orElseThrow(() -> new IllegalArgumentException("Sách đã được xóa khỏi giỏ."));
            cart.addOrUpdateItem(line.getProduct(), quantity - line.getQuantity().getAmount().longValueExact());
        }
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    String remove(@RequestParam String item, HttpSession session) {
        synchronized (session) {
            cart(session).removeItem(item);
        }
        return "redirect:/cart";
    }

    @PostMapping("/checkout")
    String checkout(@RequestParam String token, HttpSession session, Principal principal, RedirectAttributes flash) {
        synchronized (session) {
            if (!token.equals(session.getAttribute("checkoutToken"))) {
                if (token.equals(session.getAttribute("lastToken"))) {
                    return "redirect:/orders/" + session.getAttribute("lastOrder");
                }
                flash.addFlashAttribute("error", "Phiên xác nhận đã thay đổi. Vui lòng thử lại.");
                return "redirect:/cart";
            }
            try {
                var user = accounts.findByUsername(principal.getName()).orElseThrow();
                var order = checkout.checkout(cart(session), user);
                cart(session).clear();
                session.setAttribute("lastToken", token);
                session.setAttribute("lastOrder", order.getId().toString());
                session.removeAttribute("checkoutToken");
                return "redirect:/orders/" + order.getId();
            } catch (OrderCompletionFailure failure) {
                flash.addFlashAttribute("error", "Không đủ tồn kho để đặt đơn. Vui lòng giảm số lượng.");
                return "redirect:/cart";
            }
        }
    }

    @GetMapping("/orders/{id}")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    String order(@PathVariable String id, Principal principal, Model model) {
        var order = orders.get(OrderIdentifier.of(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var user = accounts.findByUsername(principal.getName()).orElseThrow();
        if (!order.getUserAccountIdentifier().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("order", order);
        model.addAttribute("lines", order.getOrderLines().stream().toList());
        model.addAttribute("total", order.getTotal());
        return "order";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    String invalid(IllegalArgumentException error, RedirectAttributes flash) {
        flash.addFlashAttribute("error", error.getMessage());
        return "redirect:/cart";
    }
}
