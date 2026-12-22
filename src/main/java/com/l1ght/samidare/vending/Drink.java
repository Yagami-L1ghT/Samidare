package com.l1ght.samidare.vending;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.Optional;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.registries.DeferredItem;

/** The same item is shown on the button, ejected through the flap and consumed by the player. */
public enum Drink {
    MINERAL_WATER("drink_mineral_water"), GREEN_TEA("drink_green_tea"), OOLONG_TEA("drink_oolong_tea"),
    CANNED_COFFEE("drink_canned_coffee"), SODA("drink_soda"), SPORTS_DRINK("drink_sports_drink");

    private static final FoodProperties SERVING = new FoodProperties.Builder().nutrition(1).saturationMod(0).alwaysEat().build();
    private final String id;
    private DeferredItem<Item> item;

    Drink(String id) { this.id = id; }

    public Item item() { return item.get(); }

    public static void register() {
        for (Drink drink : values()) {
            drink.item = SamidareContent.ITEMS.register(drink.id, () -> new Item(new Item.Properties().food(SERVING)) {
                @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
                @Override public int getUseDuration(ItemStack stack) { return 60; }
                @Override public SoundEvent getEatingSound() { return getDrinkingSound(); }
            });
            SamidareContent.ITEMS_BY_ID.put(drink.id, drink.item);
            SamidareContent.TAB_ITEMS.get("municipal").add(drink.item);
        }
    }
}
