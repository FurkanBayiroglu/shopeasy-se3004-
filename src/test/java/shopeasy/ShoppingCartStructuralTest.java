package shopeasy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Task 2 — Structural Testing &amp; Code Coverage (Chapter 3)
 *
 * <p>Target: {@link ShoppingCart}.
 *
 * <h3>Branch inventory (derived by reading the source)</h3>
 * <ul>
 *   <li><b>addItem</b>: (a) product already present in the cart → merge
 *       quantities; (b) product not present → append a new line.
 *       Two branches inside the loop + the "fell through" path.</li>
 *   <li><b>removeItem</b>: predicate matches / does not match.</li>
 *   <li><b>updateQuantity</b>: (a) {@code quantity <= 0} → throw,
 *       (b) product found → setQuantity + early return,
 *       (c) product not found → fall through and throw.</li>
 *   <li><b>applyDiscount</b>: no branches in current source; we still
 *       exercise zero / partial / full discount cases.</li>
 *   <li><b>total</b>: empty cart (loop body not entered) vs. non-empty.</li>
 *   <li><b>clear</b>: empty cart vs. non-empty cart.</li>
 * </ul>
 *
 * <p>Tests are written specifically to hit each branch above. With these
 * tests JaCoCo branch coverage on {@code ShoppingCart} is &gt;= 80%
 * (target). The final summary screenshot is saved at
 * {@code report/jacoco-screenshot.png}.
 *
 * <h3>PIT mutation testing (Bonus)</h3>
 * Surviving mutants and their analysis are discussed in the reflection
 * report.
 */
class ShoppingCartStructuralTest {

    private ShoppingCart cart;
    private Product apple;
    private Product banana;

    @BeforeEach
    void setUp() {
        cart   = new ShoppingCart();
        apple  = new Product("P001", "Apple",  1.50, 100);
        banana = new Product("P002", "Banana", 0.80,  50);
    }

    // ===================================================================
    //  addItem — covers both branches inside the loop
    // ===================================================================

    /** Branch: new product → list grows by one. */
    @Test
    void addItem_newProduct_appendsCartLine() {
        cart.addItem(apple, 3);

        assertThat(cart.itemCount()).isEqualTo(1);
        assertThat(cart.getItems().get(0).getProduct()).isEqualTo(apple);
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(3);
    }

    /** Branch: product already present → quantities merge,
     *  number of cart lines stays the same. */
    @Test
    void addItem_existingProduct_mergesQuantity() {
        cart.addItem(apple, 2);
        cart.addItem(apple, 3);

        assertThat(cart.itemCount()).isEqualTo(1);              // not 2!
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(5);
    }

    /** Loop traversal: ensures the loop visits multiple distinct items
     *  before hitting the matching one. */
    @Test
    void addItem_mergeWhenProductIsLastInCart() {
        cart.addItem(apple, 1);
        cart.addItem(banana, 1);
        cart.addItem(banana, 4);    // merges with the SECOND line

        assertThat(cart.itemCount()).isEqualTo(2);
        assertThat(cart.getItems().get(1).getQuantity()).isEqualTo(5);
    }

    // ===================================================================
    //  removeItem — predicate true / false
    // ===================================================================

    /** Branch: removeIf predicate is true for one item — that line is removed. */
    @Test
    void removeItem_existingProduct_removesIt() {
        cart.addItem(apple, 2);
        cart.addItem(banana, 1);

        cart.removeItem(apple.getId());

        assertThat(cart.itemCount()).isEqualTo(1);
        assertThat(cart.getItems().get(0).getProduct()).isEqualTo(banana);
    }

    /** Branch: removeIf predicate never true — cart unchanged. */
    @Test
    void removeItem_nonExistentProduct_doesNothing() {
        cart.addItem(apple, 2);

        cart.removeItem("DOES_NOT_EXIST");

        assertThat(cart.itemCount()).isEqualTo(1);
        assertThat(cart.getItems().get(0).getProduct()).isEqualTo(apple);
    }

    /** Edge case: removeItem from an empty cart is a no-op. */
    @Test
    void removeItem_fromEmptyCart_doesNothing() {
        cart.removeItem("P001");
        assertThat(cart.itemCount()).isZero();
    }

    // ===================================================================
    //  updateQuantity — three branches
    // ===================================================================

    /** Branch: found in cart, valid quantity → updates the line. */
    @Test
    void updateQuantity_existingProduct_updates() {
        cart.addItem(apple, 2);

        cart.updateQuantity(apple.getId(), 7);

        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(7);
    }

    /** Branch: quantity <= 0 → IllegalArgumentException before any
     *  iteration of the loop. */
    @Test
    void updateQuantity_zeroQuantity_throws() {
        cart.addItem(apple, 2);
        assertThatThrownBy(() -> cart.updateQuantity(apple.getId(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Branch: negative quantity → IllegalArgumentException. */
    @Test
    void updateQuantity_negativeQuantity_throws() {
        cart.addItem(apple, 2);
        assertThatThrownBy(() -> cart.updateQuantity(apple.getId(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Branch: quantity valid but product not in cart → fall through
     *  the loop and throw at the end. */
    @Test
    void updateQuantity_productNotInCart_throws() {
        cart.addItem(apple, 2);
        assertThatThrownBy(() -> cart.updateQuantity("NOT_THERE", 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NOT_THERE");
    }

    // ===================================================================
    //  applyDiscount — exercise extremes and a typical case
    //
    //  Note: applyDiscount currently DOES NOT mutate the cart — it
    //  returns the discounted figure. We assert on the returned value.
    // ===================================================================

    /** 0% discount → return value equals raw total. */
    @Test
    void applyDiscount_zeroPercent_returnsRawTotal() {
        cart.addItem(apple, 2);                                 // 2 × 1.50 = 3.00

        assertThat(cart.applyDiscount(0.0))
                .isCloseTo(3.0, within(1e-9));
    }

    /** 100% discount → return value is 0. */
    @Test
    void applyDiscount_hundredPercent_returnsZero() {
        cart.addItem(apple, 4);
        assertThat(cart.applyDiscount(100.0)).isZero();
    }

    /** Typical discount — checks arithmetic. */
    @Test
    void applyDiscount_typicalRate_computesCorrectly() {
        cart.addItem(apple, 10);                                // 15.00
        // 15 * (1 - 0.20) = 12
        assertThat(cart.applyDiscount(20.0)).isCloseTo(12.0, within(1e-9));
    }

    /** applyDiscount does not change total() (return-only contract). */
    @Test
    @DisplayName("applyDiscount is non-mutating: cart total() unchanged")
    void applyDiscount_doesNotMutateCart() {
        cart.addItem(apple, 2);                                 // 3.00
        double before = cart.total();

        cart.applyDiscount(50.0);

        assertThat(cart.total()).isEqualTo(before);
    }

    // ===================================================================
    //  total — empty / non-empty
    // ===================================================================

    /** Loop entered zero times → 0.0. */
    @Test
    void total_emptyCart_returnsZero() {
        assertThat(cart.total()).isZero();
    }

    /** Loop entered multiple times → sum of subtotals. */
    @Test
    void total_multipleItems_sumsAllSubtotals() {
        cart.addItem(apple, 2);     // 3.00
        cart.addItem(banana, 5);    // 4.00

        assertThat(cart.total()).isCloseTo(7.0, within(1e-9));
    }

    // ===================================================================
    //  clear, itemCount, getItems — observers
    // ===================================================================

    /** clear empties a populated cart. */
    @Test
    void clear_emptiesPopulatedCart() {
        cart.addItem(apple, 1);
        cart.addItem(banana, 1);

        cart.clear();

        assertThat(cart.itemCount()).isZero();
        assertThat(cart.total()).isZero();
    }

    /** clear on an already-empty cart is a no-op. */
    @Test
    void clear_onEmptyCart_remainsEmpty() {
        cart.clear();
        assertThat(cart.itemCount()).isZero();
    }

    /** getItems exposes an UNMODIFIABLE view — caller cannot break the
     *  cart's invariant by mutating the list directly. */
    @Test
    void getItems_returnsUnmodifiableList() {
        cart.addItem(apple, 1);
        List<CartItem> view = cart.getItems();

        assertThatThrownBy(() -> view.add(new CartItem(banana, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /** itemCount reflects the number of distinct product lines, not units. */
    @Test
    void itemCount_countsDistinctLinesNotUnits() {
        cart.addItem(apple, 50);                                // 50 units, 1 line
        assertThat(cart.itemCount()).isEqualTo(1);
    }

    /** toString does not throw and includes the item count. */
    @Test
    void toString_includesItemCount() {
        cart.addItem(apple, 1);
        cart.addItem(banana, 1);

        assertThat(cart.toString()).contains("items=2");
    }
}
