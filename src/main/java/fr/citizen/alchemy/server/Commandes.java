package fr.citizen.alchemy.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.citizen.alchemy.api.Ecus;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Contracts;
import fr.citizen.alchemy.core.PlayerData;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Settings;
import fr.citizen.alchemy.core.Texte;
import fr.citizen.alchemy.item.Donnees;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /alchemy et son équivalent français /alchimie. */
public final class Commandes {
    private static final SuggestionProvider<CommandSourceStack> RECETTES = (c, b) ->
            SharedSuggestionProvider.suggest(Config.catalogue().recettes().stream().map(r -> r.id), b);
    private static final SuggestionProvider<CommandSourceStack> RECETTES_OU_TOUT = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(Stream.of("tout"), Config.catalogue().recettes().stream().map(r -> r.id)), b);
    private static final SuggestionProvider<CommandSourceStack> POTIONS = (c, b) ->
            SharedSuggestionProvider.suggest(Config.catalogue().recettes().stream().filter(Recipe::potion).map(r -> r.id), b);
    private static final SuggestionProvider<CommandSourceStack> QUALITES = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.of(Quality.values()).map(q -> Texte.simple(q.nom)), b);

    private Commandes() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(arbre("alchemy"));
        e.getDispatcher().register(arbre("alchimie"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> arbre(String nom) {
        return literal(nom)
                .executes(c -> ouvrir(c, "grimoire"))
                .then(literal("contrats").executes(c -> ouvrir(c, "contrats")))
                .then(literal("enseigner").then(argument("joueur", EntityArgument.player())
                        .then(argument("recette", StringArgumentType.word()).suggests(RECETTES).executes(Commandes::enseigner))))
                .then(admin("admin").executes(Commandes::etat)
                        .then(literal("joueur").then(argument("joueur", EntityArgument.player()).executes(Commandes::fiche)))
                        .then(literal("evenement").then(argument("minutes", IntegerArgumentType.integer(0, 1440)).executes(Commandes::evenement)))
                        .then(literal("semer").then(argument("rayon", IntegerArgumentType.integer(8, 128)).executes(Commandes::semer)))
                        .then(literal("annuler").then(argument("contrat", IntegerArgumentType.integer(1)).executes(Commandes::annuler)))
                        .then(literal("contrat").then(argument("recette", StringArgumentType.word()).suggests(POTIONS)
                                .then(argument("quantite", IntegerArgumentType.integer(1))
                                        .then(argument("recompense", IntegerArgumentType.integer(1))
                                                .then(argument("jours", IntegerArgumentType.integer(1)).executes(Commandes::contrat)))))))
                .then(admin("reload").executes(Commandes::reload))
                .then(admin("give").then(argument("joueur", EntityArgument.player())
                        .then(argument("recette", StringArgumentType.word()).suggests(RECETTES).executes(c -> give(c, "normale", 1))
                                .then(argument("qualite", StringArgumentType.word()).suggests(QUALITES)
                                        .executes(c -> give(c, StringArgumentType.getString(c, "qualite"), 1))
                                        .then(argument("nombre", IntegerArgumentType.integer(1, 64))
                                                .executes(c -> give(c, StringArgumentType.getString(c, "qualite"), IntegerArgumentType.getInteger(c, "nombre"))))))))
                .then(admin("setlevel").then(argument("joueur", EntityArgument.player())
                        .then(argument("niveau", IntegerArgumentType.integer(1, 5)).executes(Commandes::setlevel))))
                .then(admin("xp").then(argument("joueur", EntityArgument.player())
                        .then(argument("montant", IntegerArgumentType.integer(-1_000_000, 1_000_000)).executes(Commandes::xp))))
                .then(admin("recipe")
                        .then(literal("list").executes(Commandes::liste))
                        .then(literal("parchemin").then(argument("joueur", EntityArgument.player())
                                .then(argument("recette", StringArgumentType.word()).suggests(RECETTES).executes(Commandes::parchemin))))
                        .then(literal("unlock").then(argument("joueur", EntityArgument.player())
                                .then(argument("recette", StringArgumentType.word()).suggests(RECETTES_OU_TOUT).executes(Commandes::unlock)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String nom) { return literal(nom).requires(s -> s.hasPermission(2)); }

    private static int ok(CommandContext<CommandSourceStack> c, String message) {
        c.getSource().sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int non(CommandContext<CommandSourceStack> c, String message) {
        c.getSource().sendFailure(Component.literal(message));
        return 0;
    }

    private static Recipe recette(CommandContext<CommandSourceStack> c) { return Config.catalogue().recette(StringArgumentType.getString(c, "recette")); }

    private static int ouvrir(CommandContext<CommandSourceStack> c, String onglet) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Service.ouvrir(p, JobCheck.potionniste(p) ? onglet : "contrats");
        return 1;
    }

    private static int enseigner(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Recipe r = recette(c);
        if (r == null) return non(c, "Recette inconnue.");
        Service.Reponse x = Service.enseigner(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "joueur"), r);
        if (!x.ok()) return non(c, x.message());
        c.getSource().sendSuccess(() -> Component.literal(x.message()).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int etat(CommandContext<CommandSourceStack> c) {
        Catalog k = Config.catalogue();
        Contracts t = Store.de(c.getSource().getServer()).contrats();
        String fonctions = k.reglages.fonctions.entrySet().stream().map(e -> e.getKey() + (e.getValue() ? " oui" : " non")).collect(Collectors.joining(", "));
        String texte = "CitizenAlchemy\nRecettes : " + k.recettes().size() + ", ingrédients : " + k.ingredients().size()
                + "\nCommandes en cours : " + t.liste.stream().filter(x -> !x.statut.finie()).count()
                + "\nÉcus : " + (Ecus.actuel() == null ? "AUCUNE MONNAIE RELIÉE (" + k.reglages.fournisseurEcus + ")" : "reliés (" + k.reglages.fournisseurEcus + ")")
                + "\nNuit alchimique : " + (Store.de(c.getSource().getServer()).evenement() ? "en cours" : "non")
                + "\nFonctions : " + fonctions + "\nFichiers : config/citizenalchemy, puis /alchemy reload";
        c.getSource().sendSuccess(() -> Component.literal(texte).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int fiche(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        PlayerData d = Store.joueur(p);
        Settings s = Config.reglages();
        String texte = d.nom + " : " + s.rang(s.rangPour(d.xp)).nom + ", " + d.xp + " xp, potionniste : " + (JobCheck.potionniste(p) ? "oui" : "non")
                + "\nRecettes connues : " + Config.catalogue().recettes().stream().filter(r -> r.potion() && d.connait(r)).map(r -> r.id).collect(Collectors.joining(", "))
                + "\nStatistiques : " + d.stats;
        c.getSource().sendSuccess(() -> Component.literal(texte).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int evenement(CommandContext<CommandSourceStack> c) {
        int m = IntegerArgumentType.getInteger(c, "minutes");
        Store.de(c.getSource().getServer()).evenement(m);
        if (m > 0) c.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.literal("⚗ Nuit alchimique ! Pendant " + m
                + " minutes, les plantes et les créatures livrent davantage d'ingrédients.").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return ok(c, m > 0 ? "Événement lancé." : "Événement arrêté.");
    }

    private static int semer(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int rayon = IntegerArgumentType.getInteger(c, "rayon");
        int n = Recolte.semer(p.serverLevel(), p.blockPosition(), 2, rayon, rayon * 4, true);
        return n > 0 ? ok(c, n + " plantes semées.") : non(c, "Aucune plante de ce biome n'a trouvé sa place ici.");
    }

    private static int annuler(CommandContext<CommandSourceStack> c) {
        String e = Store.de(c.getSource().getServer()).contrats().annuler(IntegerArgumentType.getInteger(c, "contrat"), "", true);
        return e == null ? ok(c, "Commande annulée, chacun récupère son dû.") : non(c, e);
    }

    private static int contrat(CommandContext<CommandSourceStack> c) {
        Recipe r = recette(c);
        int q = IntegerArgumentType.getInteger(c, "quantite"), prix = IntegerArgumentType.getInteger(c, "recompense"), j = IntegerArgumentType.getInteger(c, "jours");
        String e = Store.de(c.getSource().getServer()).contrats().verifier(Config.reglages(), "", r, q, 1, prix, j);
        if (e != null) return non(c, e);
        return ok(c, "Commande royale n° " + WorldEvents.royal(c.getSource().getServer(), r, q, prix, j).id + " affichée.");
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        String e = Config.recharger();
        return e == null ? ok(c, "Alchimie rechargée : " + Config.catalogue().recettes().size() + " recettes. Pour les coffres de donjon, fais aussi /reload.")
                : non(c, "Rien n'a changé, fichier refusé : " + e);
    }

    private static int give(CommandContext<CommandSourceStack> c, String qualite, int nombre) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        Recipe r = recette(c);
        Quality q = Quality.parse(qualite);
        if (r == null) return non(c, "Recette inconnue. Liste : /alchemy recipe list");
        if (q == null) return non(c, "Qualité inconnue : mediocre, normale, superieure ou legendaire.");
        Service.donner(p, r.potion() ? Donnees.creer(Config.catalogue(), new Contracts.Fiole(r.id, q.ordinal(), "", "", 1), 1)
                : Donnees.ingredient(r.resultat, 1, Math.max(0, q.ordinal() - 1)), nombre);
        return ok(c, nombre + " x " + r.nom + " (" + q.nom + ") pour " + Service.nom(p) + ".");
    }

    private static int setlevel(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        Settings.Rang r = Config.reglages().rang(IntegerArgumentType.getInteger(c, "niveau"));
        Store.joueur(p).xp = r.xp;
        Service.dire(p, "Ton rang est maintenant : " + r.nom + ".");
        return ok(c, Service.nom(p) + " est maintenant " + r.nom + ".");
    }

    private static int xp(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        PlayerData d = Store.joueur(p);
        Rules.gagner(Config.reglages(), d, IntegerArgumentType.getInteger(c, "montant"));
        return ok(c, Service.nom(p) + " a maintenant " + d.xp + " xp (" + Config.reglages().rang(Config.reglages().rangPour(d.xp)).nom + ").");
    }

    private static int liste(CommandContext<CommandSourceStack> c) {
        String texte = Config.catalogue().recettes().stream().map(r -> r.id + " : " + r.nom + " (rang " + r.rang + ")").collect(Collectors.joining("\n"));
        c.getSource().sendSuccess(() -> Component.literal(texte), false);
        return 1;
    }

    private static int parchemin(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Recipe r = recette(c);
        if (r == null) return non(c, "Recette inconnue.");
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        Service.donner(p, Donnees.parchemin(r), 1);
        return ok(c, "Parchemin « " + r.nom + " » donné à " + Service.nom(p) + ".");
    }

    private static int unlock(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "joueur");
        if (StringArgumentType.getString(c, "recette").equals("tout")) {
            Config.catalogue().recettes().forEach(r -> Store.joueur(p).savoir(r.id).connue = true);
            return ok(c, Service.nom(p) + " connaît toutes les recettes.");
        }
        Recipe r = recette(c);
        if (r == null) return non(c, "Recette inconnue.");
        if (Store.joueur(p).connait(r)) return non(c, Service.nom(p) + " connaît déjà cette recette.");
        Store.joueur(p).savoir(r.id).connue = true;
        Service.dire(p, "Nouvelle recette : " + r.nom + ".");
        return ok(c, r.nom + " débloquée pour " + Service.nom(p) + ".");
    }
}
