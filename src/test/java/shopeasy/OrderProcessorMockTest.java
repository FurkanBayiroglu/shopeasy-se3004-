package shopeasy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Task 5 — Mocks &amp; Stubs (Chapter 6)
 *
 * <p>Target: {@link OrderProcessor}.
 *
 * <p>Both collaborators ({@link InventoryService}, {@link PaymentGateway})
 * are replaced by Mockito mocks. This isolates the processor's logic
 * from the real warehouse / payment provider — we can drive every
 * branch deterministically and verify call sequences.
 *
 * <h3>Required scenarios (all covered below)</h3>
 * <ol>
 *   <li>Happy path → non-null {@link Order}.</li>
 *   <li>Inventory failure → returns {@code null}; {@code charge()} never invoked.</li>
 *   <li>Payment failure → returns {@code null}.</li>
 *   <li>Partial availability (multi-item cart where one item is missing)
 *       → aborts before payment.</li>
 * </ol>
 *
 * <p>Two extra checks tighten the contract:
 * <ul>
 *   <li>Order of operations: inventory MUST be checked before payment.</li>
 *   <li>Empty cart: input validation runs first, with no collaborator calls.</li>
 * </ul>
 *
 * <h3>Trade-offs</h3>
 * Discussed in the reflection report (what mocking enables / prevents).
 */
@ExtendWith(MockitoExtension.class)
class OrderProcessorMockTest {

    @Mock  private InventoryService inventoryService;
    @Mock  private PaymentGateway   paymentGateway;

    @InjectMocks
    private OrderProcessor orderProcessor;

    private ShoppingCart cart;
    private Product      widget;
    private Product      gadget;

    @BeforeEach
    void setUp() {
        cart   = new ShoppingCart();
        widget = new Product("P001", "Widget", 25.0, 100);
        gadget = new Product("P002", "Gadget", 10.0,  50);
    }

    // ===================================================================
    //  1. Happy path
    // ===================================================================

    /** Inventory says yes, payment succeeds → an Order is returned with
     *  the correct customerId, total, and items. */
    @Test
    void process_happyPath_returnsOrderWithCorrectFields() {
        cart.addItem(widget, 2);                        // total = 50.0

        when(inventoryService.isAvailable(widget, 2)).thenReturn(true);
        when(paymentGateway.charge("cust-1", 50.0)).thenReturn(true);

        Order order = orderProcessor.process("cust-1", cart);

        assertThat(order).isNotNull();
        assertThat(order.getCustomerId()).isEqualTo("cust-1");
        assertThat(order.getTotal()).isEqualTo(50.0);
        assertThat(order.getItems()).hasSize(1);

        verify(paymentGateway).charge("cust-1", 50.0);
    }

    /** Multi-item happy path — both items pass inventory, payment goes
     *  through, and the returned Order snapshots both cart lines. */
    @Test
    void process_multipleItems_allAvailable_returnsOrder() {
        cart.addItem(widget, 2);                        // 50.0
        cart.addItem(gadget, 3);                        // 30.0  -> total 80.0

        when(inventoryService.isAvailable(widget, 2)).thenReturn(true);
        when(inventoryService.isAvailable(gadget, 3)).thenReturn(true);
        when(paymentGateway.charge("cust-1", 80.0)).thenReturn(true);

        Order order = orderProcessor.process("cust-1", cart);

        assertThat(order).isNotNull();
        assertThat(order.getTotal()).isEqualTo(80.0);
        assertThat(order.getItems()).hasSize(2);
    }

    // ===================================================================
    //  2. Inventory failure
    // ===================================================================

    /** First inventory check returns false → return null AND payment
     *  must never be attempted. */
    @Test
    @DisplayName("inventory unavailable -> null; charge() is never called")
    void process_inventoryUnavailable_returnsNullAndSkipsPayment() {
        cart.addItem(widget, 200);                       // more than stock

        when(inventoryService.isAvailable(widget, 200)).thenReturn(false);

        Order order = orderProcessor.process("cust-1", cart);

        assertThat(order).isNull();
        verify(paymentGateway, never()).charge(anyString(), anyDouble());
    }

    // ===================================================================
    //  3. Payment failure
    // ===================================================================

    /** Inventory OK but payment declines → null; charge() was attempted
     *  exactly once. */
    @Test
    void process_paymentDeclined_returnsNullButChargeWasAttempted() {
        cart.addItem(widget, 1);                         // 25.0

        when(inventoryService.isAvailable(widget, 1)).thenReturn(true);
        when(paymentGateway.charge("cust-1", 25.0)).thenReturn(false);

        Order order = orderProcessor.process("cust-1", cart);

        assertThat(order).isNull();
        verify(paymentGateway, times(1)).charge("cust-1", 25.0);
    }

    // ===================================================================
    //  4. Partial availability (multi-item cart)
    // ===================================================================

    /** Two items in the cart, the first is available but the second
     *  isn't → the whole order aborts and payment is NOT attempted.
     *  This codifies the "all-or-nothing" rule documented in
     *  OrderProcessor's Javadoc. */
    @Test
    @DisplayName("partial availability: second item missing -> abort, no charge")
    void process_partialAvailability_abortsBeforePayment() {
        cart.addItem(widget, 1);     // available
        cart.addItem(gadget, 5);     // NOT available

        when(inventoryService.isAvailable(widget, 1)).thenReturn(true);
        when(inventoryService.isAvailable(gadget, 5)).thenReturn(false);

        Order order = orderProcessor.process("cust-1", cart);

        assertThat(order).isNull();
        verify(inventoryService).isAvailable(widget, 1);    // first check ran
        verify(inventoryService).isAvailable(gadget, 5);    // second check ran
        verify(paymentGateway, never()).charge(anyString(), anyDouble());
    }

    // ===================================================================
    //  5. Call order: inventory MUST be checked before payment
    // ===================================================================

    /** Defensive ordering check — payment must not race ahead of the
     *  inventory verdict. Caught by Mockito's InOrder verifier. */
    @Test
    void process_inventoryIsCheckedBeforePayment() {
        cart.addItem(widget, 1);                         // 25.0

        when(inventoryService.isAvailable(widget, 1)).thenReturn(true);
        when(paymentGateway.charge("cust-1", 25.0)).thenReturn(true);

        orderProcessor.process("cust-1", cart);

        InOrder ordered = inOrder(inventoryService, paymentGateway);
        ordered.verify(inventoryService).isAvailable(widget, 1);
        ordered.verify(paymentGateway).charge("cust-1", 25.0);
    }

    // ===================================================================
    //  6. Input validation runs before any collaborator is touched
    // ===================================================================

    /** Empty cart → IllegalArgumentException with NO collaborator
     *  interaction. Confirms input validation is the first concern. */
    @Test
    void process_emptyCart_throwsAndDoesNotInteract() {
        assertThatThrownBy(() -> orderProcessor.process("cust-1", cart))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(inventoryService, paymentGateway);
    }
}
