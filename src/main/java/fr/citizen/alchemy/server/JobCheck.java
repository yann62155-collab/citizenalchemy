package fr.citizen.alchemy.server;

import fr.citizen.alchemy.CitizenAlchemy;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * L'alchimie est réservée au patron et aux employés d'une entreprise de potionniste (emblème POT de Citizen Economy),
 * reconnue par Citizen Métiers. Si l'un de ces deux mods manque, personne n'est potionniste : seuls les admins passent.
 */
public final class JobCheck {
    /** Réservé aux tests en jeu. */
    public static volatile Predicate<UUID> pourTests;
    private static volatile boolean prevenu;

    private JobCheck() {}

    public static boolean potionniste(ServerPlayer joueur) {
        Predicate<UUID> t = pourTests;
        if (t != null) return t.test(joueur.getUUID());
        if (admin(joueur)) return true;
        try {
            Object metiers = Class.forName("fr.citizen.metiers.Jobs").getMethod("of", UUID.class).invoke(null, joueur.getUUID());
            if (metiers instanceof Collection<?> c) return contient(c, Config.reglages().metier);
            prevenir("Citizen Economy est indisponible");
        } catch (ClassNotFoundException absent) {
            prevenir("Citizen Métiers est absent");
        } catch (ReflectiveOperationException | LinkageError e) {
            CitizenAlchemy.LOGGER.warn("Métier de {} illisible", joueur.getGameProfile().getName(), e);
        }
        return false;
    }

    public static boolean contient(Collection<?> metiers, String voulu) {
        for (Object m : metiers) if (voulu.equalsIgnoreCase(String.valueOf(m))) return true;
        return false;
    }

    /** Vérifie et prévient le joueur en cas de refus. */
    public static boolean exiger(ServerPlayer joueur) {
        if (potionniste(joueur)) return true;
        joueur.displayClientMessage(Component.literal("Seuls le patron et les employés d'une entreprise de potionniste pratiquent l'alchimie.")
                .withStyle(ChatFormatting.RED), true);
        return false;
    }

    /** Même règle que Citizen Métiers, y compris son mode test. */
    private static boolean admin(ServerPlayer joueur) {
        if (!Config.reglages().adminsPassent || !joueur.hasPermissions(2)) return false;
        try {
            Object test = Class.forName("fr.citizen.metiers.Guard").getField("TEST_MODE").get(null);
            return !(test instanceof Set<?> s && s.contains(joueur.getUUID()));
        } catch (ReflectiveOperationException | LinkageError e) {
            return true;
        }
    }

    private static void prevenir(String raison) {
        if (prevenu) return;
        prevenu = true;
        CitizenAlchemy.LOGGER.warn("{} : personne n'est reconnu potionniste, sauf les admins.", raison);
    }
}
