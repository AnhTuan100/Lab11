package bookstore.order;

import org.salespointframework.order.Cart;
import org.salespointframework.order.Order;
import org.salespointframework.order.OrderManagement;
import org.salespointframework.payment.Cash;
import org.javamoney.moneta.Money;
import org.salespointframework.useraccount.UserAccount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CheckoutService {
    private final OrderManagement<Order> orders;
    private final TransactionTemplate transactions;

    public CheckoutService(OrderManagement<Order> orders, PlatformTransactionManager transactionManager) {
        this.orders = orders;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public synchronized Order checkout(Cart cart, UserAccount user) {
        if (cart.isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }
        return transactions.execute(status -> complete(cart, user));
    }

    private Order complete(Cart cart, UserAccount user) {
        var order = cart.createOrderFor(user.getId());
        order.addChargeLine(Money.of(0, "VND"), "Phí giao hàng (miễn phí)");
        order.setPaymentMethod(Cash.CASH);
        order = orders.save(order);
        if (!orders.payOrder(order)) {
            throw new IllegalStateException("Không thể xác nhận thanh toán mô phỏng.");
        }
        orders.completeOrder(order);
        return order;
    }
}
