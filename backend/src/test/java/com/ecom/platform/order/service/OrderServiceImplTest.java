package com.ecom.platform.order.service;

import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.order.dto.OrderItemRequest;
import com.ecom.platform.order.dto.OrderRequest;
import com.ecom.platform.order.dto.OrderResponse;
import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.event.OrderEventProducer;
import com.ecom.platform.order.event.OrderPlacedEvent;
import com.ecom.platform.order.metrics.OrderMetrics;
import com.ecom.platform.order.repository.OrderRepository;
import com.ecom.platform.order.service.impl.OrderServiceImpl;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.product.service.ProductService;
import com.ecom.platform.user.entity.User;
import com.ecom.platform.user.repository.UserRepository;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderServiceImpl unit tests")
class OrderServiceImplTest {

    @Mock private OrderRepository orderRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ProductService productService;
    @Mock private UserRepository userRepository;
    @Mock private OrderEventProducer orderEventProducer;

    @Captor
    private ArgumentCaptor<OrderPlacedEvent> eventCaptor;

    private OrderServiceImpl orderService;

    private User user;
    private Product product;

    @BeforeEach
    void setUp() {
        // WHY construct manually here instead of @InjectMocks: OrderServiceImpl
        // has FIVE constructor dependencies - @InjectMocks works fine for
        // this, but being explicit keeps the test readable about exactly
        // which mocks are wired in, especially useful once a class has
        // enough dependencies that @InjectMocks's field-matching becomes
        // less obviously correct at a glance.
    	System.out.println("Before Each");
    	OrderMetrics orderMetrics = new OrderMetrics(new SimpleMeterRegistry());
    	orderService = new OrderServiceImpl(orderRepository, productRepository, productService, userRepository, orderEventProducer, orderMetrics);
        
        user = User.builder().id(1L).email("test@example.com").name("Test User").build();
        product = Product.builder().id(100L).name("Widget").price(BigDecimal.valueOf(20)).stockQty(10).build();
    }

    @Test
    @DisplayName("placeOrder calculates total correctly across multiple items")
    void placeOrder_calculatesTotalCorrectly() {
        Product secondProduct = Product.builder().id(200L).name("Gadget").price(BigDecimal.valueOf(15)).stockQty(5).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(100L)).thenReturn(Optional.of(product));
        when(productRepository.findById(200L)).thenReturn(Optional.of(secondProduct));
        // WHY answer with its own argument (i -> i.getArgument(0)) instead
        // of returning a hardcoded Order: mirrors what a REAL save() call
        // does (returns the same, now-persisted entity) - lets us assert
        // on the actual Order object that was built and passed to save(),
        // not a stand-in fake.
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(100L, 2), // 2 x $20 = $40
                new OrderItemRequest(200L, 3)  // 3 x $15 = $45
        ));

        OrderResponse response = orderService.placeOrder(1L, request);

        // WHY assert the exact expected total ($85): this is the core
        // financial correctness of the whole checkout flow - a bug here
        // means customers are charged the wrong amount, the single most
        // consequential class of bug an e-commerce backend can have.
        assertThat(response.totalAmount()).isEqualByComparingTo(BigDecimal.valueOf(85));
        verify(productService).decreaseStock(100L, 2);
        verify(productService).decreaseStock(200L, 3);
    }

    @Test
    @DisplayName("placeOrder throws BusinessRuleException when stock is insufficient")
    void placeOrder_throwsWhenInsufficientStock() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(100L)).thenReturn(Optional.of(product)); // stock = 10

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(100L, 999)));

        assertThatThrownBy(() -> orderService.placeOrder(1L, request))
                .isInstanceOf(BusinessRuleException.class);

        // WHY verify save() and the Kafka publish NEVER happened: proves
        // the failure occurs BEFORE any side effect - no order gets
        // persisted and no "order placed" event fires for an order that
        // never actually succeeded. This is the exact atomicity property
        // discussed as a WHY-comment in OrderServiceImpl itself.
        verify(orderRepository, never()).save(any());
        verify(orderEventProducer, never()).publishOrderPlaced(any());
    }

    @Test
    @DisplayName("placeOrder publishes an OrderPlacedEvent with correct order details")
    void placeOrder_publishesEventWithCorrectDetails() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(100L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            // WHY manually assign an ID here: a real save() would populate
            // the auto-generated ID; our fake answer must replicate that,
            // since the event published afterward needs a real orderId.
            order.setId(555L);
            return order;
        });

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(100L, 1)));
        orderService.placeOrder(1L, request);

        // WHY ArgumentCaptor instead of verify(...).publishOrderPlaced(eq(...)):
        // lets us inspect and assert on MULTIPLE fields of the actual
        // event object that was passed, with clear per-field failure
        // messages, rather than constructing an exact expected object to
        // compare equality against (which is brittle if the record gains
        // an unrelated field later).
        verify(orderEventProducer).publishOrderPlaced(eventCaptor.capture());
        OrderPlacedEvent capturedEvent = eventCaptor.getValue();

        assertThat(capturedEvent.orderId()).isEqualTo(555L);
        assertThat(capturedEvent.userId()).isEqualTo(1L);
        assertThat(capturedEvent.userEmail()).isEqualTo("test@example.com");
        assertThat(capturedEvent.totalAmount()).isEqualByComparingTo(BigDecimal.valueOf(20));
    }
}