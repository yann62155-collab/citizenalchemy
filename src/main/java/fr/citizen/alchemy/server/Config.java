package fr.citizen.alchemy.server;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.api.Ecus;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Settings;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Fichiers de config/citizenalchemy. Un fichier incorrect n'est jamais appliqué ni écrasé. */
public final class Config {
    private static volatile Catalog catalogue;

    private Config() {}

    public static Catalog catalogue() { return catalogue; }
    public static Settings reglages() { return catalogue.reglages; }

    public static Settings.Plante plante(String id) { return reglages().plantes.getOrDefault(id, new Settings.Plante()); }

    private static Path dossier() { return FMLPaths.CONFIGDIR.get().resolve(CitizenAlchemy.MOD_ID); }

    public static void demarrer() {
        Ecus.enregistrer("pieces", new PiecesPhysiques());
        String erreur = recharger();
        if (erreur == null) return;
        CitizenAlchemy.LOGGER.error("Configuration refusée ({}). Les valeurs d'origine sont utilisées, tes fichiers sont intacts.", erreur);
        try {
            catalogue = Catalog.lire(Catalog.GSON.toJson(new Settings()), origine("recettes"), origine("ingredients"));
        } catch (IOException e) {
            throw new IllegalStateException("Fichiers d'origine introuvables dans le mod", e);
        }
    }

    /** @return message d'erreur, ou null si tout est appliqué */
    public static String recharger() {
        try {
            Files.createDirectories(dossier());
            catalogue = Catalog.lire(lire("reglages"), lire("recettes"), lire("ingredients"));
            return null;
        } catch (IOException | RuntimeException e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    static Path mettreDeCote(byte[] octets) {
        Path f = dossier().resolve("sauvegarde-illisible-" + System.currentTimeMillis() + ".json");
        try {
            Files.write(f, octets);
        } catch (IOException e) {
            CitizenAlchemy.LOGGER.error("Copie de secours impossible", e);
        }
        return f;
    }

    private static String lire(String nom) throws IOException {
        Path f = dossier().resolve(nom + ".json");
        if (!Files.exists(f)) Files.writeString(f, nom.equals("reglages") ? Catalog.GSON.toJson(new Settings()) : origine(nom));
        return Files.readString(f);
    }

    private static String origine(String nom) throws IOException {
        try (InputStream in = Config.class.getResourceAsStream("/defaults/" + nom + ".json")) {
            if (in == null) throw new IOException("defaults/" + nom + ".json absent");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
