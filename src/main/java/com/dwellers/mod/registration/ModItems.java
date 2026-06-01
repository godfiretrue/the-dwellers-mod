package com.dwellers.mod.registration;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.item.AncientPageItem;
import com.dwellers.mod.item.CaveFlareItem;
import com.dwellers.mod.item.ClawTalismanItem;
import com.dwellers.mod.item.DwellerDiaryItem;
import com.dwellers.mod.item.EchoBellItem;
import com.dwellers.mod.item.RootCharmItem;
import com.dwellers.mod.item.RootTotemItem;
import com.dwellers.mod.item.SaltWardItem;
import com.dwellers.mod.item.TooltipItem;
import com.dwellers.mod.item.VeilLanternItem;
import com.dwellers.mod.item.WardTotemItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DwellersMod.MOD_ID);

    public static final RegistryObject<ForgeSpawnEggItem> FRANCISCO_SPAWN_EGG =
            ITEMS.register("francisco_dweller_spawn_egg",
                    () -> new ForgeSpawnEggItem(ModEntities.FRANCISCO_DWELLER, 0x4a4a4a, 0x8b0000,
                            new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> KAUAN_SPAWN_EGG =
            ITEMS.register("kauan_dweller_spawn_egg",
                    () -> new ForgeSpawnEggItem(ModEntities.KAUAN_DWELLER, 0x2f2f2f, 0x00ff00,
                            new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> ENZO_SPAWN_EGG =
            ITEMS.register("enzo_dweller_spawn_egg",
                    () -> new ForgeSpawnEggItem(ModEntities.ENZO_DWELLER, 0x3a3a3a, 0xff6600,
                            new Item.Properties()));

    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_1 =
            ITEMS.register("ancient_page_1", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 0));
    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_2 =
            ITEMS.register("ancient_page_2", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 1));
    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_3 =
            ITEMS.register("ancient_page_3", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 2));
    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_4 =
            ITEMS.register("ancient_page_4", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 3));
    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_5 =
            ITEMS.register("ancient_page_5", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 4));
    public static final RegistryObject<AncientPageItem> ANCIENT_PAGE_6 =
            ITEMS.register("ancient_page_6", () -> new AncientPageItem(new Item.Properties().stacksTo(1), 5));

    public static final RegistryObject<DwellerDiaryItem> DWELLER_DIARY =
            ITEMS.register("dweller_diary", () -> new DwellerDiaryItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<WardTotemItem> WARD_TOTEM =
            ITEMS.register("ward_totem", () -> new WardTotemItem(new Item.Properties().stacksTo(16)));

    // Counterplay items
    public static final RegistryObject<SaltWardItem> SALT_WARD =
            ITEMS.register("salt_ward", () -> new SaltWardItem(new Item.Properties().stacksTo(8)));

    public static final RegistryObject<EchoBellItem> ECHO_BELL =
            ITEMS.register("echo_bell", () -> new EchoBellItem(new Item.Properties().durability(16)));

    public static final RegistryObject<RootCharmItem> ROOT_CHARM =
            ITEMS.register("root_charm", () -> new RootCharmItem(new Item.Properties().stacksTo(4)));

    public static final RegistryObject<CaveFlareItem> CAVE_FLARE =
            ITEMS.register("cave_flare", () -> new CaveFlareItem(new Item.Properties().stacksTo(8)));

    public static final RegistryObject<RootTotemItem> ROOT_TOTEM =
            ITEMS.register("root_totem", () -> new RootTotemItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<VeilLanternItem> VEIL_LANTERN =
            ITEMS.register("veil_lantern", () -> new VeilLanternItem(new Item.Properties().durability(12)));

    public static final RegistryObject<ClawTalismanItem> CLAW_TALISMAN =
            ITEMS.register("claw_talisman", () -> new ClawTalismanItem(new Item.Properties().stacksTo(1)));

    // Loot drop items
    public static final RegistryObject<TooltipItem> ENZO_CLAW_SHARD =
            ITEMS.register("enzo_claw_shard", () -> new TooltipItem(
                    new Item.Properties(),
                    "item.the_dwellers.enzo_claw_shard.desc",
                    "item.the_dwellers.enzo_claw_shard.hint"));

    public static final RegistryObject<TooltipItem> KAUAN_VEIL_FRAGMENT =
            ITEMS.register("kauan_veil_fragment", () -> new TooltipItem(
                    new Item.Properties(),
                    "item.the_dwellers.kauan_veil_fragment.desc",
                    "item.the_dwellers.kauan_veil_fragment.hint"));

    public static final RegistryObject<TooltipItem> FRANCISCO_ROOT_HEART =
            ITEMS.register("francisco_root_heart", () -> new TooltipItem(
                    new Item.Properties(),
                    "item.the_dwellers.francisco_root_heart.desc",
                    "item.the_dwellers.francisco_root_heart.hint"));
}
