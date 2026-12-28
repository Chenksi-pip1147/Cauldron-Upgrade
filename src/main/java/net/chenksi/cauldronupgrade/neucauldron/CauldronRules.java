package net.chenksi.cauldronupgrade.neucauldron;

import java.util.Arrays;
import java.util.function.IntUnaryOperator;

/** Percentages used by failed brewing only. A null maximum fixes the chance at the minimum. */
public record CauldronRules(int trigger, int minimum, Integer maximum, int batch, boolean dropIron) {
    public static final CauldronRules DEFAULTS = new CauldronRules(25, 15, 25, 50, true);

    public CauldronRules {
        if (!percent(trigger) || !percent(minimum) || !percent(batch)
                || maximum != null && (!percent(maximum) || maximum < minimum)) {
            throw new IllegalArgumentException("Invalid cauldron percentages");
        }
    }

    public static boolean percent(int n) {
        return n >= 0 && n <= 100;
    }

    // Empty is a valid intermediate edit. Only the maximum may stay empty at save time.
    public static boolean editable(String s) {
        return s.isEmpty() || s.matches("[0-9]{1,3}") && percent(Integer.parseInt(s));
    }

    public static boolean validMaximum(Object value) {
        return "".equals(value) || value instanceof Integer n && percent(n);
    }

    public boolean destroysIngredient(IntUnaryOperator nextInt) {
        return nextInt.applyAsInt(100) < trigger;
    }

    public boolean breaksCauldron(IntUnaryOperator nextInt) {
        int chance = minimum;
        if (maximum != null && maximum > minimum) {
            chance += nextInt.applyAsInt(maximum - minimum + 1);
        }
        return nextInt.applyAsInt(100) < chance;
    }

    public int loss(int total) {
        if (total == 0) return 0;
        return Math.max(1, (int) ((total * (long) batch + 99) / 100));
    }

    /** Uniform sampling without replacement across individual items, not across stacks. */
    public int[] survivors(int[] sizes, IntUnaryOperator nextInt) {
        int total = Arrays.stream(sizes).sum(), remaining = loss(total);
        int[] left = sizes.clone();
        for (int i = 0; i < sizes.length && remaining > 0; i++) {
            for (int j = 0; j < sizes[i] && remaining > 0; j++) {
                if (nextInt.applyAsInt(total--) < remaining) {
                    left[i]--;
                    remaining--;
                }
            }
        }
        return left;
    }
}
