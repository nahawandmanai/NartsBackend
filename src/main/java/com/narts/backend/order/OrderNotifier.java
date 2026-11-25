package com.narts.backend.order;

import com.narts.backend.order.OrderDtos.OrderItemResponse;
import com.narts.backend.order.OrderDtos.OrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.util.stream.Collectors;

/**
 * Tells the shop about each new order. Sends an e-mail when mail is configured (SPRING_MAIL_* environment
 * variables, see README); otherwise it only writes the order to the log.
 */
@Component
public class OrderNotifier {

    private static final Logger log = LoggerFactory.getLogger(OrderNotifier.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String shopEmail;
    private final String fromAddress;

    public OrderNotifier(ObjectProvider<JavaMailSender> mailSender,
                         @Value("${app.order.notify-email}") String shopEmail,
                         @Value("${spring.mail.username:}") String fromAddress) {
        this.mailSender = mailSender;
        this.shopEmail = shopEmail;
        this.fromAddress = fromAddress;
    }

    @Async
    @TransactionalEventListener
    public void onOrderPlaced(OrderPlacedEvent event) {
        OrderResponse order = event.order();
        String subject = "Nouvelle commande n°" + order.id() + " – " + money(order.total());
        String body = summary(order, event.customerEmail());

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || shopEmail.isBlank()) {
            log.info("{} (e-mail not configured, notification logged only)\n{}", subject, body);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            if (!fromAddress.isBlank()) {
                message.setFrom(fromAddress);
            }
            message.setTo(shopEmail);
            message.setReplyTo(event.customerEmail());
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
        } catch (RuntimeException e) {
            // The order is already saved: a mail failure must not affect the customer.
            log.warn("Could not e-mail order {}: {}\n{}", order.id(), e.getMessage(), body);
        }
    }

    private static String summary(OrderResponse order, String customerEmail) {
        String lines = order.items().stream()
                .map(OrderNotifier::line)
                .collect(Collectors.joining("\n"));
        return """
                Nouvelle commande n°%d (paiement à la livraison)

                Client : %s
                Téléphone : %s
                E-mail : %s
                Adresse : %s
                Note : %s

                %s

                Sous-total : %s
                Livraison : %s
                Total à encaisser : %s
                """.formatted(order.id(), order.customerName(), order.phone(), customerEmail, order.address(),
                order.note() == null ? "-" : order.note(), lines,
                money(order.subtotal()), money(order.deliveryFee()), money(order.total()));
    }

    private static String line(OrderItemResponse item) {
        return "- " + item.quantity() + " × " + item.title() + " (" + money(item.unitPrice()) + ") = "
                + money(item.lineTotal());
    }

    private static String money(BigDecimal amount) {
        return amount.setScale(2, java.math.RoundingMode.HALF_UP) + " TND";
    }
}
