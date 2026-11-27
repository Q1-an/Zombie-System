package com.example.modstarter;

import com.example.modstarter.blockhealth.BlockHealth;
import com.example.modstarter.zombie.ZombiePrototype;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ModStarter.MOD_ID)
public final class ModStarter {
    public static final String MOD_ID = "mod_starter";

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    static {
        CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.mod_starter"))
                .withTabsAfter(CreativeModeTabs.SPAWN_EGGS)
                .icon(ZombiePrototype::creativeTabIcon)
                .displayItems((parameters, output) -> ZombiePrototype.addCreativeItems(output))
                .build());
    }

    public ModStarter(IEventBus modBus) {
        CREATIVE_TABS.register(modBus);
        ZombiePrototype.register(modBus);
        BlockHealth.register(modBus);
        LOGGER.info("Zombie System initialized");
    }
}
