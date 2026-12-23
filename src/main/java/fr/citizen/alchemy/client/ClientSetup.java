package fr.citizen.alchemy.client;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.net.Net;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = CitizenAlchemy.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void demarrage(FMLClientSetupEvent event) {
        Net.affichage = json -> Minecraft.getInstance().execute(() -> AlchemyScreen.recevoir(json));
    }
}
