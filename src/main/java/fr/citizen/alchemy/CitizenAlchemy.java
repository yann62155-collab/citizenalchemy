package fr.citizen.alchemy;

import com.mojang.logging.LogUtils;
import fr.citizen.alchemy.net.Net;
import fr.citizen.alchemy.server.Commandes;
import fr.citizen.alchemy.server.Config;
import fr.citizen.alchemy.server.EffectEvents;
import fr.citizen.alchemy.server.WorldEvents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(CitizenAlchemy.MOD_ID)
public final class CitizenAlchemy {
    public static final String MOD_ID = "citizenalchemy";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CitizenAlchemy(IEventBus modBus) {
        Config.demarrer();
        Registre.register(modBus);
        modBus.addListener(Net::register);
        NeoForge.EVENT_BUS.addListener(Commandes::register);
        NeoForge.EVENT_BUS.register(WorldEvents.class);
        NeoForge.EVENT_BUS.register(EffectEvents.class);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MOD_ID, path); }
}
