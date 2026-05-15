package shopeasy;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Assume;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.DoubleRange;
import net.jqwik.api.constraints.IntRange;

import static org.assertj.core.api.Assertions.*;

/**
 * Task 4 — Property-Based Testing (Chapter 5)
 *
 * <p>Target classes: {@link PriceCalculator}, {@link ShoppingCart}.
 *
 * <p>We define <strong>four</strong> properties (minimum is three) and
 * supply one custom {@code @Provide} method ({@link #validProducts()}).
 * Each property includes a comment that answers
 * <em>(a) what the property means in plain English</em> and
 * <em>(b) what class of bugs it would catch</em>.
 *
 * <p><strong>Input ranges respect Task 3 contracts.</strong>
 * All generators stay inside the pre-condition domain of the
 * production code (base &gt;= 0, rates in [0,100], quantities &gt; 0).
 * If a property fails it must therefore be a real bug, not a
 * pre-condition violation.
 *
 * <p>Numerical tolerance: doubles are compared within {@value #EPS}
 * to absorb IEEE-754 rounding error. The base price range stays under
 * {@code 10_000}, well below the precision-loss zone of {@code double}.
 */
class ShopEasyPropertyTest {

    private static final double EPS = 1e-9;

    private final PriceCalculator calc = new PriceCalculator();

    // ===================================================================
    //  Property 1 — Monotonicity of discount
    // ===================================================================

    /**
     * For any fixed {@code base} and {@code tax}, raising the discount
     * rate never increases the final price.
     *
     * <p>Plain English: a bigger discount only makes things cheaper.
     *
     * <p>Bugs caught: a sign flip in the discount formula
     * (e.g. {@code (1 + d/100)} instead of {@code (1 - d/100)}); reversed
     * order of discount/tax that would let tax magnify the missing
     * discount; or any branch that special-cases certain rates wrongly.
     */
    @Property
    void monotonicityOfDiscount(
            @ForAll @DoubleRange(min = 0,   max = 10_000) double base,
            @ForAll @DoubleRange(min = 0,   max = 100)    double tax,
            @ForAll @DoubleRange(min = 0,   max = 100)    double d1,
            @ForAll @DoubleRange(min = 0,   max = 100)    double d2) {
        Assume.that(d1 <= d2);            // canonicalise order so d2 is the larger one

        double r1 = calc.calculate(base, d1, tax);
        double r2 = calc.calculate(base, d2, tax);

        assertThat(r2).isLessThanOrEqualTo(r1 + EPS);
    }

    // ===================================================================
    //  Property 2 — Identity at zero rates
    // ===================================================================

    /**
     * {@code calculate(base, 0, 0)} returns exactly {@code base}.
     *
     * <p>Plain English: applying no discount and no tax should leave
     * the price unchanged.
     *
     * <p>Bugs caught: any accidental scaling factor that does not
     * collapse to 1.0 when both rates are zero (e.g. multiplying by
     * {@code 1.01} as a "round-up" tweak, or unintended currency
     * conversion).
     */
    @Property
    void identityAtZeroDiscountAndZeroTax(
            @ForAll @DoubleRange(min = 0, max = 10_000) double base) {
        double result = calc.calculate(base, 0.0, 0.0);
        assertThat(result).isCloseTo(base, within(EPS));
    }

    // ===================================================================
    //  Property 3 — Boundedness
    // ===================================================================

    /**
     * For valid inputs, {@code 0 <= result <= base * (1 + tax/100)}.
     *
     * <p>Plain English: the final price is never negative, and never
     * greater than the base price plus the highest possible tax — i.e.
     * the case where no discount is applied.
     *
     * <p>Bugs caught: anything that lets the price go negative (e.g.
     * mis-clamped discount, applying discount after tax incorrectly),
     * or that explodes the result above the no-discount ceiling
     * (e.g. swapping the discount and tax multipliers).
     */
    @Property
    void finalPriceIsBounded(
            @ForAll @DoubleRange(min = 0, max = 10_000) double base,
            @ForAll @DoubleRange(min = 0, max = 100)    double discount,
            @ForAll @DoubleRange(min = 0, max = 100)    double tax) {

        double result = calc.calculate(base, discount, tax);
        double upper  = base * (1.0 + tax / 100.0);

        assertThat(result).isGreaterThanOrEqualTo(0.0);
        assertThat(result).isLessThanOrEqualTo(upper + EPS);
    }

    // ===================================================================
    //  Property 4 — Cart commutativity under addItem
    // ===================================================================

    /**
     * For any two distinct products and quantities, adding A then B
     * yields the same cart total as adding B then A.
     *
     * <p>Plain English: the order in which items are scanned at the
     * till should not affect the bill.
     *
     * <p>Bugs caught: state-dependent rounding inside {@code addItem},
     * a merge-quantity bug that only triggers when products are added
     * in a particular order, or any subtle field-ordering issue in
     * {@code total()}.
     */
    @Property
    void cartTotalIsCommutativeUnderAdd(
            @ForAll("validProducts") Product a,
            @ForAll("validProducts") Product b,
            @ForAll @IntRange(min = 1, max = 100) int qa,
            @ForAll @IntRange(min = 1, max = 100) int qb) {

        Assume.that(!a.getId().equals(b.getId()));      // make sure they are distinct

        ShoppingCart c1 = new ShoppingCart();
        c1.addItem(a, qa);
        c1.addItem(b, qb);

        ShoppingCart c2 = new ShoppingCart();
        c2.addItem(b, qb);
        c2.addItem(a, qa);

        assertThat(c1.total()).isCloseTo(c2.total(), within(EPS));
    }

    // ===================================================================
    //  Custom provider — valid Products
    // ===================================================================

    /**
     * Builds a valid {@link Product}. The id is prefixed so it is never
     * blank, the name reuses the same alphabetic body, and the unit
     * price is strictly positive but capped so totals stay well within
     * {@code double} precision.
     */
    @Provide
    Arbitrary<Product> validProducts() {
        Arbitrary<String> bodies = Arbitraries.strings()
                .alpha()
                .ofMinLength(1)
                .ofMaxLength(8);

        Arbitrary<Double> prices = Arbitraries.doubles()
                .between(0.01, 999.99);

        return Combinators.combine(bodies, prices)
                .as((body, price) -> new Product("P-" + body, body, price, 100));
    }
}
