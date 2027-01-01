package net.kaleidoscope.cookery.item;

import java.util.List;

/** Select from a snapshot so an effect or inventory callback cannot restart the meal. */
final class MealPlan {
    private MealPlan() {}

    record Slot(int amount, int nutrition, boolean potion) {}

    static int[] select(int hunger, List<Slot> slots) {
        int[] take = new int[slots.size()];
        boolean full = hunger >= 20;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.amount <= 0) continue;
            if (slot.potion) {
                take[i] = 1;
                if (full) break;
            } else if (!full) {
                int food = Math.clamp(slot.nutrition, 0, 20);
                take[i] = food == 0 ? slot.amount : Math.min(slot.amount, (19 - hunger) / food + 1);
                hunger += take[i] * food;
                if (hunger >= 20) break;
            }
        }
        return take;
    }
}
