package dev.inertiahands;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class InertiaHands implements ModInitializer {
    public static final Item KARAMBIT = new SwordItem(ToolMaterials.IRON, 1000, -2.0f, new Item.Settings()) /* убивает с одного удара */;

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier("inertiahands", "karambit"), KARAMBIT);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(KARAMBIT));
    }
}
