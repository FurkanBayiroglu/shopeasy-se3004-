package shopeasy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

/**
 * Task 1 — Specification-Based Testing (Chapter 2)
 *
 * <p>Target: {@link PriceCalculator#calculate(double, double, double)}.
 *
 * <h3>Domain analysis</h3>
 * The function under test has three input dimensions. For each one we
 * identify the equivalence partitions and the boundary values that lie
 * between them. Tests below are grouped by the dimension or interaction
 * they exercise, with a comment above every method stating which
 * partition / boundary it covers.
 *
 * <pre>
 *  basePrice     |  [ negative (invalid) | 0 (on-point) | (0, +inf) typical | very large ]
 *  discountRate  |  [ &lt; 0 (invalid) | 0 (on-point lower) | (0,100) typical | 100 (on-point upper) | &gt; 100 (invalid) ]
 *  taxRate       |  [ &lt; 0 (invalid) | 0 (on-point lower) | (0,100) typical | 100 (on-point upper) | &gt; 100 (invalid) ]
 * </pre>
 *
 * <p><em>Note on "invalid" partitions.</em> The production class does not
 * yet validate its inputs (Task 3 adds {@code assert}s later). For Task 1
 * we therefore characterise current behaviour — including the fact that
 * invalid inputs silently produce mathematically defined but
 * semantically wrong results. This itself is a bug, recorded in the
 * reflection report.
 */
class PriceCalculatorSpecTest {

    private static final double EPS = 1e-9;

    private PriceCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new PriceCalculator();
    }

    // ===================================================================
    //  basePrice partitions
    // ===================================================================

    /** Partition: basePrice == 0 (on-point lower bound).
     *  Expected: result is always 0, regardless of discount / tax. */
    @ParameterizedTest(name = "base=0, disc={0}, tax={1} => 0")
    @CsvSource({
            " 0,   0",
            "50,   0",
            " 0,  50",
            "100, 100",
            "25,  75"
    })
    void zeroBasePriceAlwaysReturnsZero(double discount, double tax) {
        assertThat(calculator.calculate(0.0, discount, tax))
                .isEqualTo(0.0);
    }

    /** Partition: very large basePrice (stress boundary).
     *  Expected: formula remains numerically stable. */
    @Test
    void veryLargeBasePriceComputesCorrectly() {
        // 1_000_000 * (1 - 0.10) = 900_000; * (1 + 0.20) = 1_080_000
        double result = calculator.calculate(1_000_000.0, 10.0, 20.0);
        assertThat(result).isCloseTo(1_080_000.0, within(0.001));
    }

    /** Partition: smallest positive basePrice (off-point above zero). */
    @Test
    void smallestPositiveBasePriceIsHandled() {
        // 0.01 * 0.5 = 0.005 ; * 1.20 = 0.006
        double result = calculator.calculate(0.01, 50.0, 20.0);
        assertThat(result).isCloseTo(0.006, within(1e-6));
    }

    // ===================================================================
    //  discountRate boundaries
    // ===================================================================

    /** Boundary: discountRate == 0 (on-point lower).
     *  Expected: no reduction; result equals base (when tax is also 0). */
    @Test
    void discountRateZeroLeavesBasePriceUnchanged() {
        assertThat(calculator.calculate(100.0, 0.0, 0.0))
                .isEqualTo(100.0);
    }

    /** Off-point: discountRate slightly above 0.
     *  Expected: result strictly less than base price but very close. */
    @Test
    void smallDiscountSlightlyReducesPrice() {
        double result = calculator.calculate(100.0, 0.01, 0.0);
        assertThat(result).isLessThan(100.0)
                          .isGreaterThan(99.98);
    }

    /** Boundary: discountRate == 100 (on-point upper).
     *  Expected: full discount wipes the price to 0, regardless of tax. */
    @ParameterizedTest(name = "base={0}, disc=100, tax={1} => 0")
    @CsvSource({
            "100,   0",
            "100,  50",
            "500, 100",
            " 99,  18"
    })
    void hundredPercentDiscountAlwaysReturnsZero(double base, double tax) {
        assertThat(calculator.calculate(base, 100.0, tax))
                .isEqualTo(0.0);
    }

    // ===================================================================
    //  taxRate boundaries
    // ===================================================================

    /** Boundary: taxRate == 0 (on-point lower).
     *  Expected: result equals discounted price (no tax added). */
    @Test
    void taxRateZeroAddsNothing() {
        // 200 * 0.75 = 150 ; * 1.0 = 150
        assertThat(calculator.calculate(200.0, 25.0, 0.0))
                .isCloseTo(150.0, within(EPS));
    }

    /** Off-point: taxRate slightly above 0.
     *  Expected: result strictly greater than discounted price. */
    @Test
    void smallTaxSlightlyIncreasesPrice() {
        double result = calculator.calculate(100.0, 0.0, 0.01);
        assertThat(result).isGreaterThan(100.0)
                          .isLessThan(100.02);
    }

    /** Boundary: taxRate == 100 (on-point upper) with zero discount.
     *  Expected: tax doubles the base price. */
    @Test
    void hundredPercentTaxDoublesBaseWhenNoDiscount() {
        assertThat(calculator.calculate(50.0, 0.0, 100.0))
                .isCloseTo(100.0, within(EPS));
    }

    // ===================================================================
    //  Typical-partition values  (parameterised, multi-dimension)
    // ===================================================================

    /** Partition: typical positive inputs in the interior of every dimension.
     *  Verifies the full formula: base * (1 - d/100) * (1 + t/100). */
    @ParameterizedTest(name = "[{index}] base={0}, disc={1}%, tax={2}% => {3}")
    @CsvSource({
            //  base, disc,  tax,  expected
            " 100.0, 10.0, 20.0,  108.0",   // 90 * 1.20 = 108
            " 200.0, 25.0, 10.0,  165.0",   // 150 * 1.10 = 165
            "  50.0, 50.0,  0.0,   25.0",   // half off, no tax
            "1000.0,  5.0, 18.0, 1121.0",   // realistic shopping cart: 950 × 1.18 = 1121.0
            " 100.0,  0.0, 18.0,  118.0"    // VAT-only on full price
    })
    void typicalValuesProduceExpectedFinalPrice(double base, double disc,
                                                double tax, double expected) {
        assertThat(calculator.calculate(base, disc, tax))
                .isCloseTo(expected, within(0.001));
    }

    // ===================================================================
    //  Interaction between dimensions
    // ===================================================================

    /** Interaction: full discount + full tax.
     *  Discount applied first reduces base to 0, so tax of any size
     *  still gives 0. */
    @Test
    void fullDiscountAbsorbsAnyTax() {
        assertThat(calculator.calculate(500.0, 100.0, 100.0))
                .isEqualTo(0.0);
    }

    // ===================================================================
    //  Helper-method consistency
    // ===================================================================

    /** Equivalence: applyDiscountOnly(b,d) must equal calculate(b,d,0). */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 5.0, 50.0, 99.99, 100.0})
    void applyDiscountOnlyIsConsistentWithCalculate(double discount) {
        double viaHelper = calculator.applyDiscountOnly(100.0, discount);
        double viaCalc   = calculator.calculate(100.0, discount, 0.0);
        assertThat(viaHelper).isEqualTo(viaCalc);
    }

    /** Equivalence: applyTaxOnly(b,t) must equal calculate(b,0,t). */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 8.0, 18.0, 99.99, 100.0})
    void applyTaxOnlyIsConsistentWithCalculate(double tax) {
        double viaHelper = calculator.applyTaxOnly(100.0, tax);
        double viaCalc   = calculator.calculate(100.0, 0.0, tax);
        assertThat(viaHelper).isEqualTo(viaCalc);
    }

    // ===================================================================
    //  Invalid / out-of-range partitions
    //
    //  The specification (see PriceCalculator's Javadoc) declares the
    //  input domain as basePrice >= 0 and rates in [0, 100]. Inputs
    //  outside that domain must be rejected. After Task 3 the contract
    //  is enforced by `assert`, so we expect AssertionError here.
    //  Running these tests pre-Task-3 will fail and thereby document
    //  the missing input validation as a spec bug (recorded in the
    //  reflection report).
    // ===================================================================

    /** Invalid partition: discountRate > 100 (above upper bound).
     *  Spec: reject. */
    @Test
    @DisplayName("invalid: discount > 100 must be rejected by the contract")
    void discountAbove100ViolatesContract() {
        assertThatThrownBy(() -> calculator.calculate(100.0, 150.0, 0.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Invalid partition: negative basePrice (below lower bound).
     *  Spec: reject. */
    @Test
    @DisplayName("invalid: negative basePrice must be rejected by the contract")
    void negativeBasePriceViolatesContract() {
        assertThatThrownBy(() -> calculator.calculate(-50.0, 10.0, 20.0))
                .isInstanceOf(AssertionError.class);
    }

    /** Invalid partition: taxRate < 0 (below lower bound).
     *  Spec: reject. */
    @Test
    @DisplayName("invalid: negative taxRate must be rejected by the contract")
    void negativeTaxRateViolatesContract() {
        assertThatThrownBy(() -> calculator.calculate(100.0, 0.0, -10.0))
                .isInstanceOf(AssertionError.class);
    }
}
