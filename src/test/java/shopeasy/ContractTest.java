package shopeasy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * Task 3 — Design by Contract (Chapter 4)
 *
 * <p>Two parts:
 *
 * <h3>Part A — Contracts in production code (already added)</h3>
 * See the {@code assert} statements in
 * {@link PriceCalculator#calculate(double, double, double)},
 * {@link ShoppingCart#addItem(Product, int)} and
 * {@link ShoppingCart#applyDiscount(double)}.
 *
 * <h3>Part B — Tests below</h3>
 * For each contract we test BOTH directions:
 * <ul>
 *   <li><b>Happy path</b> — valid inputs do not throw.</li>
 *   <li><b>Violation</b> — invalid inputs cause an {@link AssertionError}.</li>
 * </ul>
 *
 * <p>The Maven Surefire configuration in {@code pom.xml} runs tests with
 * {@code -ea}, so asserts are enabled. The first test in this class is
 * a sanity check for that flag — if it fails, every other contract test
 * here is meaningless.
 */
class ContractTest {

    private ShoppingCart    cart;
    private PriceCalculator calculator;
    private Product         product;

    @BeforeEach
    void setUp() {
        cart       = new ShoppingCart();
        calculator = new PriceCalculator();
        product    = new Product("P001", "Widget", 10.0, 50);
    }

    // ===================================================================
    //  0. Sanity: assertions must be enabled (-ea)
    // ===================================================================

    /** Self-test: if this fails, all other contract violation tests would
     *  give false-positive passes because their {@code assert} statements
     *  would have been silently stripped. Always run with {@code -ea}. */
    @Test
    @DisplayName("sanity: JVM was started with -ea (assertions enabled)")
    void assertionsAreEnabled() {
        boolean flipped = false;
        assert flipped = true;          // assignment runs only when -ea is on
        assertThat(flipped)
                .as("Tests must be run with `-ea` — see pom.xml surefire <argLine>")
                .isTrue();
    }

    // ===================================================================
    //  1. PriceCalculator.calculate
    // ===================================================================

    /** Pre-conditions all satisfied → no AssertionError. */
    @Test
    void priceCalculator_validInputs_doNotThrow() {
        assertThatCode(() -> calculator.calculate(100.0, 20.0, 18.0))
                .doesNotThrowAnyException();
    }

    /** Pre: basePrice >= 0 — negative base must violate. */
    @Test
    void priceCalculator_negativeBase_violatesPrecondition() {
        assertThatThrownBy(() -> calculator.calculate(-1.0, 0.0, 0.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: discountRate >= 0 — negative discount violates. */
    @Test
    void priceCalculator_negativeDiscount_violatesPrecondition() {
        assertThatThrownBy(() -> calculator.calculate(100.0, -0.01, 0.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: discountRate <= 100 — over-100 discount violates. */
    @Test
    void priceCalculator_discountAbove100_violatesPrecondition() {
        assertThatThrownBy(() -> calculator.calculate(100.0, 100.01, 0.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: taxRate >= 0 — negative tax violates. */
    @Test
    void priceCalculator_negativeTax_violatesPrecondition() {
        assertThatThrownBy(() -> calculator.calculate(100.0, 0.0, -5.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: taxRate <= 100 — over-100 tax violates. */
    @Test
    void priceCalculator_taxAbove100_violatesPrecondition() {
        assertThatThrownBy(() -> calculator.calculate(100.0, 0.0, 150.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Post: result >= 0 for all valid input combinations. */
    @Test
    void priceCalculator_validInputs_alwaysReturnNonNegative() {
        double[][] cases = { {0, 0, 0}, {100, 0, 0}, {100, 100, 100},
                             {1, 50, 50}, {1_000_000, 5, 18} };
        for (double[] c : cases) {
            assertThat(calculator.calculate(c[0], c[1], c[2]))
                    .as("base=%s, disc=%s, tax=%s", c[0], c[1], c[2])
                    .isGreaterThanOrEqualTo(0.0);
        }
    }

    // ===================================================================
    //  2. ShoppingCart.addItem
    // ===================================================================

    /** Pre: product != null. */
    @Test
    void addItem_nullProduct_violatesPrecondition() {
        assertThatThrownBy(() -> cart.addItem(null, 1))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: quantity > 0 — zero quantity violates. */
    @Test
    void addItem_zeroQuantity_violatesPrecondition() {
        assertThatThrownBy(() -> cart.addItem(product, 0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: quantity > 0 — negative quantity violates. */
    @Test
    void addItem_negativeQuantity_violatesPrecondition() {
        assertThatThrownBy(() -> cart.addItem(product, -3))
                .isInstanceOf(AssertionError.class);
    }

    /** Happy path: contract holds; post-condition (append) observed. */
    @Test
    void addItem_validInput_satisfiesContract() {
        assertThatCode(() -> cart.addItem(product, 2)).doesNotThrowAnyException();
        assertThat(cart.itemCount()).isEqualTo(1);
    }

    /** Happy path: contract holds; post-condition (merge) observed. */
    @Test
    void addItem_validInput_mergeBranch_satisfiesContract() {
        cart.addItem(product, 2);
        assertThatCode(() -> cart.addItem(product, 5)).doesNotThrowAnyException();
        assertThat(cart.itemCount()).isEqualTo(1);                          // merged
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(7);
    }

    // ===================================================================
    //  3. ShoppingCart.applyDiscount
    // ===================================================================

    /** Pre: discountRate in [0,100] — negative rate violates. */
    @Test
    void applyDiscount_negativeRate_violatesPrecondition() {
        cart.addItem(product, 1);
        assertThatThrownBy(() -> cart.applyDiscount(-1.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Pre: discountRate in [0,100] — rate above 100 violates. */
    @Test
    void applyDiscount_rateAbove100_violatesPrecondition() {
        cart.addItem(product, 1);
        assertThatThrownBy(() -> cart.applyDiscount(101.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Post: discounted <= rawTotal for any valid rate. */
    @Test
    void applyDiscount_validRate_resultDoesNotExceedRawTotal() {
        cart.addItem(product, 3);                                            // total 30
        double raw = cart.total();
        assertThat(cart.applyDiscount(25.0)).isLessThanOrEqualTo(raw);
    }

    /** Boundary: rate=0 → discounted equals rawTotal exactly. */
    @Test
    void applyDiscount_zeroRate_equalsRawTotal() {
        cart.addItem(product, 3);
        assertThat(cart.applyDiscount(0.0)).isEqualTo(cart.total());
    }

    // ===================================================================
    //  4. Invariant — total() >= 0 after any sequence of valid operations
    // ===================================================================

    /** Invariant test: a longer sequence of operations preserves
     *  {@code total() >= 0}. */
    @Test
    @DisplayName("invariant: total() stays >= 0 after a sequence of valid operations")
    void invariant_totalStaysNonNegative_acrossOperations() {
        Product apple  = new Product("A", "Apple",  1.5, 100);
        Product banana = new Product("B", "Banana", 0.8,  50);

        cart.addItem(apple, 2);
        assertThat(cart.total()).isGreaterThanOrEqualTo(0);

        cart.addItem(banana, 4);
        assertThat(cart.total()).isGreaterThanOrEqualTo(0);

        cart.removeItem(apple.getId());
        assertThat(cart.total()).isGreaterThanOrEqualTo(0);

        cart.updateQuantity(banana.getId(), 1);
        assertThat(cart.total()).isGreaterThanOrEqualTo(0);

        cart.clear();
        assertThat(cart.total()).isGreaterThanOrEqualTo(0);
    }
}
