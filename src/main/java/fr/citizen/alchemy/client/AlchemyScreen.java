package fr.citizen.alchemy.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Plantes;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Texte;
import fr.citizen.alchemy.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Interface du potionniste. Elle affiche ce que le serveur envoie et ne décide de rien. */
public class AlchemyScreen extends Screen {
    private static final ResourceLocation BOIS = CitizenAlchemy.id("textures/gui/bois.png");
    private static final ResourceLocation PARCHEMIN = CitizenAlchemy.id("textures/gui/parchemin.png");
    private static final ResourceLocation COIN = CitizenAlchemy.id("textures/gui/coin.png");
    private static final ResourceLocation POLICE = CitizenAlchemy.id("titre");

    private static final int OR = 0xFFD9A93F, OR_CLAIR = 0xFFF6D98A, OR_SOMBRE = 0xFF7A5520, ENCRE = 0xFF3A2614, ENCRE_PALE = 0xFF6A4F30,
            ROUGE = 0xFF8E2A1C, VERT = 0xFF3F6B2A, NOIR = 0xFF160E08;
    private static final int[] RARETES = {0xFF6E5C48, 0xFF3F6B2A, 0xFF2F5C94, 0xFF76358F, 0xFFB0661A};

    private static final String[][] ONGLETS = {
            {"fabrication", "Fabrication", "citizenalchemy:chaudron_alchimique"}, {"grimoire", "Grimoire", "citizenalchemy:grimoire"},
            {"ingredients", "Ingrédients", "citizenalchemy:herbe_medicinale"}, {"recherche", "Recherche", "citizenalchemy:notes_de_recherche"},
            {"progression", "Progression", "citizenalchemy:essence_lunaire"}, {"laboratoire", "Laboratoire", "citizenalchemy:distillateur"},
            {"contrats", "Commandes", "citizenalchemy:parchemin_recette"}};

    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean dans(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private JsonObject vue = new JsonObject();
    private long recu = System.currentTimeMillis();
    private long message;
    private String onglet = "grimoire";
    private String choix = "";
    private String variante = "";
    private int lot = 1;
    private boolean meilleurs;
    private int categorie = -1;
    private int rarete = -1;
    private final Set<String> melange = new LinkedHashSet<>();
    private boolean nouvelle;
    private int qualiteVoulue = 1;

    private EditBox recherche, quantite, recompense, jours;
    private final String[] saisie = {"", "5", "100", "3"};
    private final List<Zone> zones = new ArrayList<>();
    private List<Component> bulle;
    private ItemStack bulleObjet = ItemStack.EMPTY;
    private int x0, y0, w, h, cx, cy, cw, ch, listeW;
    private int defileListe, defileDetail, maxListe, maxDetail;
    private int mx, my;
    private int attente;

    public AlchemyScreen() { super(Component.literal("Alchimie")); }

    /** Appelé sur le thread du client pour chaque réponse du serveur. */
    public static void recevoir(String json) {
        JsonObject v = JsonParser.parseString(json).getAsJsonObject();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AlchemyScreen s) {
            s.appliquer(v);
        } else if (v.has("ouvrir")) {
            AlchemyScreen s = new AlchemyScreen();
            s.appliquer(v);
            mc.setScreen(s);
        }
    }

    void appliquer(JsonObject v) {
        vue = v;
        recu = System.currentTimeMillis();
        if (v.has("message")) message = recu;
        if (v.has("ouvrir")) aller(v.get("ouvrir").getAsString());
        if (!bool(v, "potionniste")) onglet = "contrats";
        lot = Math.max(1, Math.min(lot, entier(v, "lotMax")));
        Set<String> dispo = new LinkedHashSet<>();
        if (v.has("recherche")) for (JsonElement e : v.getAsJsonObject("recherche").getAsJsonArray("disponibles")) dispo.add(e.getAsString());
        melange.retainAll(dispo);
        champs();
    }

    private void aller(String o) {
        if (!o.equals(onglet)) {
            choix = "";
            variante = "";
            defileListe = 0;
            nouvelle = false;
        }
        onglet = o;
        defileDetail = 0;
        champs();
    }

    // ---------------------------------------------------------------- écran

    @Override
    protected void init() {
        w = Math.min(width - 8, 430);
        h = Math.min(height - 8, 256);
        x0 = (width - w) / 2;
        y0 = (height - h) / 2;
        cx = x0 + 97;
        cy = y0 + 24;
        cw = w - 105;
        ch = h - 44;
        listeW = cw * 44 / 100;
        recherche = champ(cx + 5, cy + 5, listeW - 10, 0, 40, "Rechercher...");
        int dx = cx + listeW + 8 + 70;
        quantite = champ(dx, cy + 34, Math.min(40, cx + cw - 7 - dx), 1, 3, "");
        recompense = champ(dx, cy + 66, Math.min(60, cx + cw - 7 - dx), 2, 7, "");
        jours = champ(dx, cy + 82, Math.min(40, cx + cw - 7 - dx), 3, 2, "");
        champs();
    }

    private EditBox champ(int x, int y, int largeur, int i, int max, String aide) {
        EditBox b = new EditBox(font, x, y, largeur, 13, Component.literal(aide));
        b.setMaxLength(max);
        if (!aide.isEmpty()) b.setHint(Component.literal(aide));
        else b.setFilter(s -> s.matches("[0-9]*"));
        b.setValue(saisie[i]);
        b.setResponder(s -> {
            saisie[i] = s;
            if (i == 0) defileListe = 0;
        });
        addRenderableWidget(b);
        return b;
    }

    private void champs() {
        if (recherche == null) return;
        recherche.visible = onglet.equals("fabrication") || onglet.equals("grimoire") || onglet.equals("ingredients") || onglet.equals("contrats") && nouvelle;
        quantite.visible = recompense.visible = jours.visible = onglet.equals("contrats") && nouvelle && !choix.isEmpty();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** Tient à jour le laboratoire et l'inventaire affichés tant que l'écran est ouvert. */
    @Override
    public void tick() {
        if (++attente >= 60) envoyer("voir", new JsonObject());
    }

    private void envoyer(String action, JsonObject args) {
        attente = 0;
        PacketDistributor.sendToServer(new Net.Action(action, Catalog.COMPACT.toJson(args)));
    }

    private static JsonObject args(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1] instanceof Number n) o.addProperty((String) kv[i], n);
            else if (kv[i + 1] instanceof Boolean b) o.addProperty((String) kv[i], b);
            else if (kv[i + 1] instanceof JsonElement e) o.add((String) kv[i], e);
            else o.addProperty((String) kv[i], String.valueOf(kv[i + 1]));
        }
        return o;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xA0080503);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, NOIR);
        g.blit(BOIS, x0, y0, 0, 0, w, h, 64, 64);
        cadre(g, x0, y0, w, h, OR);
        cadre(g, x0 + 2, y0 + 2, w - 4, h - 4, OR_SOMBRE);
        coins(g);
        panneau(g, cx, cy, cw, ch);
    }

    private void coins(GuiGraphics g) {
        g.blit(COIN, x0 - 3, y0 - 3, 0, 0, 16, 16, 32, 32);
        g.blit(COIN, x0 + w - 13, y0 - 3, 16, 0, 16, 16, 32, 32);
        g.blit(COIN, x0 - 3, y0 + h - 13, 0, 16, 16, 16, 32, 32);
        g.blit(COIN, x0 + w - 13, y0 + h - 13, 16, 16, 16, 16, 32, 32);
    }

    private static void cadre(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private static void panneau(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, NOIR);
        g.blit(PARCHEMIN, x, y, 0, 0, w, h, 128, 128);
        cadre(g, x, y, w, h, 0xFF8A6A3C);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        mx = mouseX;
        my = mouseY;
        zones.clear();
        bulle = null;
        bulleObjet = ItemStack.EMPTY;
        super.render(g, mouseX, mouseY, partialTick);
        entete(g);
        onglets(g);
        switch (onglet) {
            case "fabrication", "grimoire" -> recettes(g);
            case "ingredients" -> ingredients(g);
            case "recherche" -> recherche(g);
            case "progression" -> progression(g);
            case "laboratoire" -> laboratoire(g);
            default -> contrats(g);
        }
        pied(g);
        if (bulle != null) g.renderComponentTooltip(font, bulle, mx, my);
        else if (!bulleObjet.isEmpty()) g.renderTooltip(font, bulleObjet, mx, my);
    }

    private Component titre(String s) { return Component.literal(s).withStyle(x -> x.withFont(POLICE)); }

    private void entete(GuiGraphics g) {
        g.drawString(font, titre("Grimoire d'alchimie"), x0 + 12, y0 + 8, OR_CLAIR, true);
        if (!bool(vue, "potionniste")) return;
        String r = texte(vue, "rangNom") + "  " + entier(vue, "xp") + " xp";
        g.drawString(font, r, x0 + w - 14 - font.width(r), y0 + 10, OR, true);
    }

    private void onglets(GuiGraphics g) {
        boolean pot = bool(vue, "potionniste");
        int y = cy;
        for (String[] o : ONGLETS) {
            if (!pot && !o[0].equals("contrats")) continue;
            boolean actif = o[0].equals(onglet), dessus = sur(x0 + 7, y, 87, 22);
            g.fill(x0 + 7, y, x0 + 94, y + 22, actif ? 0xFF4A2F18 : dessus ? 0xE0382312 : 0xC0201209);
            cadre(g, x0 + 7, y, 87, 22, actif ? OR : OR_SOMBRE);
            g.renderItem(objet(o[2]), x0 + 10, y + 3);
            g.drawString(font, coupe(o[1], 64), x0 + 28, y + 7, actif ? OR_CLAIR : 0xFFCDB48A, false);
            zone(x0 + 7, y, 87, 22, () -> aller(o[0]));
            y += 25;
        }
    }

    private void pied(GuiGraphics g) {
        if (!vue.has("message") || System.currentTimeMillis() - message > 8000) return;
        g.drawString(font, coupe(texte(vue, "message"), w - 24), x0 + 12, y0 + h - 14, bool(vue, "ok") ? 0xFFB9E08A : 0xFFFF9C82, true);
    }

    // ---------------------------------------------------------------- outils de dessin

    private boolean sur(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private void zone(int x, int y, int w, int h, Runnable r) { zones.add(new Zone(x, y, w, h, r)); }

    private String coupe(String s, int largeur) {
        return font.width(s) <= largeur ? s : font.plainSubstrByWidth(s, Math.max(0, largeur - font.width("..."))) + "...";
    }

    private int paragraphe(GuiGraphics g, String s, int x, int y, int largeur, int couleur) {
        for (FormattedCharSequence l : font.split(Component.literal(s), largeur)) {
            g.drawString(font, l, x, y, couleur, false);
            y += 10;
        }
        return y;
    }

    private int ligne(GuiGraphics g, String nom, String valeur, int x, int y, int largeur) {
        g.drawString(font, nom, x, y, ENCRE_PALE, false);
        String v = coupe(valeur, largeur - font.width(nom) - 6);
        g.drawString(font, v, x + largeur - font.width(v), y, ENCRE, false);
        return y + 11;
    }

    private void bouton(GuiGraphics g, String s, int x, int y, int largeur, boolean actif, int haut, int bas, Runnable r) {
        boolean dessus = actif && sur(x, y, largeur, 15) && my >= haut && my < bas;
        g.fill(x, y, x + largeur, y + 15, !actif ? 0xFF8F7F66 : dessus ? 0xFF6B4320 : 0xFF4A2D14);
        cadre(g, x, y, largeur, 15, actif ? OR : 0xFF6E604C);
        String t = coupe(s, largeur - 4);
        g.drawString(font, t, x + (largeur - font.width(t)) / 2, y + 4, actif ? OR_CLAIR : 0xFF4F4434, false);
        if (actif && y + 15 > haut && y < bas) zone(x, Math.max(y, haut), largeur, Math.min(y + 15, bas) - Math.max(y, haut), r);
    }

    private void barre(GuiGraphics g, int x, int y, int largeur, double p, int couleur) {
        g.fill(x, y, x + largeur, y + 7, NOIR);
        g.fill(x + 1, y + 1, x + 1 + (int) ((largeur - 2) * Math.max(0, Math.min(1, p))), y + 6, couleur);
    }

    static ItemStack objet(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(rl));
    }

    private static ItemStack fiole(int icone) {
        ItemStack s = objet("citizenalchemy:elixir");
        if (icone > 0) s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(icone));
        return s;
    }

    private static ItemStack icone(JsonObject r) { return bool(r, "potion") ? fiole(entier(r, "icone")) : objet(texte(r, "resultat")); }

    private void objet(GuiGraphics g, ItemStack s, int x, int y) {
        g.renderItem(s, x, y);
        if (sur(x, y, 16, 16) && bulle == null && my >= cy && my < cy + ch) bulleObjet = s;
    }

    private static String texte(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static int entier(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsInt() : 0; }
    private static boolean bool(JsonObject o, String k) { return o.has(k) && o.get(k).getAsBoolean(); }
    private static JsonArray liste(JsonObject o, String k) { return o.has(k) ? o.getAsJsonArray(k) : new JsonArray(); }

    private interface Dessin { void ligne(JsonObject o, int x, int y, int largeur, boolean choisi); }

    /** Liste de gauche, défilante. */
    private void liste(GuiGraphics g, List<JsonObject> l, String cle, int haut, int pas, Dessin d) {
        int bas = cy + ch - 4, x = cx + 4, largeur = listeW - 8;
        maxListe = Math.max(0, l.size() * pas - (bas - haut));
        defileListe = Math.min(defileListe, maxListe);
        g.enableScissor(x, haut, x + largeur, bas);
        int y = haut - defileListe;
        for (JsonObject o : l) {
            if (y + pas > haut && y < bas) {
                String id = texte(o, cle);
                boolean choisi = id.equals(choix);
                if (choisi || sur(x, y, largeur, pas - 1) && my >= haut && my < bas)
                    g.fill(x, y, x + largeur, y + pas - 1, choisi ? 0x60B07A2A : 0x30B07A2A);
                d.ligne(o, x, y, largeur, choisi);
                int zy = Math.max(y, haut);
                zone(x, zy, largeur, Math.min(y + pas, bas) - zy, () -> {
                    choix = id;
                    variante = "";
                    defileDetail = 0;
                    champs();
                });
            }
            y += pas;
        }
        g.disableScissor();
        glissiere(g, cx + listeW - 4, haut, bas, defileListe, maxListe);
        g.fill(cx + listeW, cy + 4, cx + listeW + 1, cy + ch - 4, 0x807A5520);
    }

    private void glissiere(GuiGraphics g, int x, int haut, int bas, int pos, int max) {
        if (max <= 0) return;
        int t = bas - haut, k = Math.max(12, t * t / (t + max));
        int y = haut + (t - k) * pos / max;
        g.fill(x, haut, x + 2, bas, 0x407A5520);
        g.fill(x, y, x + 2, y + k, OR_SOMBRE);
    }

    private JsonObject choisi(List<JsonObject> l, String cle) {
        for (JsonObject o : l) if (texte(o, cle).equals(choix)) return o;
        return null;
    }

    private static List<JsonObject> objets(JsonArray a) {
        List<JsonObject> l = new ArrayList<>();
        a.forEach(e -> l.add(e.getAsJsonObject()));
        return l;
    }

    // ---------------------------------------------------------------- fabrication et grimoire

    private void filtre(GuiGraphics g, String s, int x, int y, int largeur, Runnable r) {
        boolean dessus = sur(x, y, largeur, 12);
        g.fill(x, y, x + largeur, y + 12, dessus ? 0xFF6B4320 : 0xFF4A2D14);
        String t = coupe(s, largeur - 4);
        g.drawString(font, t, x + (largeur - font.width(t)) / 2, y + 2, OR_CLAIR, false);
        zone(x, y, largeur, 12, r);
    }

    private void recettes(GuiGraphics g) {
        boolean grimoire = onglet.equals("grimoire");
        List<String> cats = new ArrayList<>(Catalog.CATEGORIES.values());
        int fw = (listeW - 12) / 2;
        filtre(g, categorie < 0 ? "Catégories" : cats.get(categorie), cx + 5, cy + 21, fw, () -> { categorie = categorie + 1 >= cats.size() ? -1 : categorie + 1; defileListe = 0; });
        filtre(g, rarete < 0 ? "Raretés" : Catalog.RARETES.get(rarete), cx + 7 + fw, cy + 21, fw, () -> { rarete = rarete >= 4 ? -1 : rarete + 1; defileListe = 0; });
        String q = Texte.simple(saisie[0]);
        List<JsonObject> l = new ArrayList<>();
        for (JsonObject r : objets(liste(vue, "recettes"))) {
            if (!grimoire && !bool(r, "connue")) continue;
            if (categorie >= 0 && !texte(r, "categorie").equals(cats.get(categorie))) continue;
            if (rarete >= 0 && entier(r, "rarete") != rarete) continue;
            if (!Texte.simple(texte(r, "nom")).contains(q)) continue;
            l.add(r);
        }
        liste(g, l, "id", cy + 36, 19, (r, x, y, largeur, c) -> {
            boolean connue = bool(r, "connue");
            g.renderItem(icone(r), x + 1, y + 1);
            if (!connue) g.fill(x + 1, y + 1, x + 17, y + 17, 0x90E2CFA2);
            g.drawString(font, coupe(texte(r, "nom"), largeur - 24), x + 20, y + 5,
                    !connue ? ENCRE_PALE : !grimoire && !texte(r, "bloque").isEmpty() ? 0xFF6E5C48 : ENCRE, false);
        });
        JsonObject r = choisi(l, "id");
        int x = cx + listeW + 7, largeur = cw - listeW - 14;
        if (r == null) {
            paragraphe(g, l.isEmpty() ? "Aucune recette ne correspond." : grimoire ? "Choisis une recette. Celles que tu ignores gardent leurs secrets : cherche-les à la table de recherche, dans les donjons ou auprès d'un confrère."
                    : "Choisis ce que tu veux préparer. Un équipement libre doit se trouver près de toi.", x, cy + 10, largeur, ENCRE_PALE);
            return;
        }
        int haut = cy + 4, bas = cy + ch - (grimoire ? 4 : 24);
        if (!grimoire) {
            String bloque = texte(r, "bloque");
            bouton(g, bloque.isEmpty() ? "Fabriquer" : bloque, x, cy + ch - 20, largeur, bloque.isEmpty(), cy, cy + ch,
                    () -> envoyer("fabriquer", args("id", texte(r, "id"), "variante", variante, "lot", lot, "meilleurs", meilleurs)));
        }
        g.enableScissor(x - 2, haut, x + largeur + 4, bas);
        int y = detail(g, r, x, haut + 3 - defileDetail, largeur, haut, bas, grimoire);
        g.disableScissor();
        maxDetail = Math.max(0, y + defileDetail - bas + 4);
        defileDetail = Math.min(defileDetail, maxDetail);
        glissiere(g, cx + cw - 4, haut, bas, defileDetail, maxDetail);
    }

    private int detail(GuiGraphics g, JsonObject r, int x, int y, int largeur, int haut, int bas, boolean grimoire) {
        boolean connue = bool(r, "connue");
        g.renderItem(icone(r), x, y);
        for (FormattedCharSequence l : font.split(titre(texte(r, "nom")), largeur - 20)) {
            g.drawString(font, l, x + 20, y + 1, ENCRE, false);
            y += 12;
        }
        g.drawString(font, coupe(Catalog.RARETES.get(entier(r, "rarete")) + ", " + texte(r, "categorie").toLowerCase(), largeur - 20), x + 20, y, RARETES[entier(r, "rarete")], false);
        y += 14;
        y = paragraphe(g, texte(r, "description"), x, y, largeur, ENCRE_PALE) + 3;

        int ix = x;
        for (JsonObject i : objets(liste(r, "ingredients"))) {
            if (ix + 34 > x + largeur) {
                ix = x;
                y += 20;
            }
            String id = texte(i, "item");
            g.fill(ix, y, ix + 18, y + 18, 0x50402810);
            if (id.isEmpty()) {
                g.drawString(font, "?", ix + 7, y + 5, ROUGE, false);
            } else {
                objet(g, objet(id), ix + 1, y + 1);
                if (connue) {
                    int n = entier(i, "n") * (grimoire ? 1 : lot), a = entier(i, "a");
                    g.drawString(font, "x" + n, ix + 20, y + 5, a >= n || grimoire ? VERT : ROUGE, false);
                }
            }
            ix += connue ? 40 : 21;
        }
        y += 23;
        if (!connue) {
            y = paragraphe(g, "Rang conseillé : " + texte(r, "rangNom"), x, y, largeur, ENCRE);
            return paragraphe(g, "Comment l'apprendre : " + texte(r, "obtention") + ".", x, y + 2, largeur, ENCRE);
        }
        for (JsonElement e : liste(r, "effets")) y = paragraphe(g, "✦ " + e.getAsString(), x, y, largeur, 0xFF2F5C94);
        y += 2;
        y = ligne(g, "Équipement", texte(r, "station"), x, y, largeur);
        y = ligne(g, "Temps", Texte.duree(Math.max(1, Math.round(entier(r, "secondes") * (grimoire || bool(r, "fixe") ? 1 : 1 + 0.5 * (lot - 1))))), x, y, largeur);
        y = ligne(g, "Valeur", entier(r, "valeur") + " écus", x, y, largeur);
        y = ligne(g, "Maîtrise", entier(r, "maitrise") + "/5" + (r.has("prochaine") ? " (" + entier(r, "faites") + "/" + entier(r, "prochaine") + ")" : ""), x, y, largeur);
        List<String> var = new ArrayList<>();
        liste(r, "variantes").forEach(e -> var.add(e.getAsString()));
        if (grimoire) {
            if (!bool(r, "variantesPossibles")) return y;
            y += 3;
            for (String v : List.of(Rules.FORTE, Rules.LONGUE)) {
                String nom = v.equals(Rules.FORTE) ? "Version concentrée" : "Version prolongée";
                if (var.contains(v)) {
                    g.drawString(font, nom + " : connue", x, y + 3, VERT, false);
                } else {
                    bouton(g, "Étudier : " + nom.toLowerCase(), x, y, largeur, entier(r, "maitrise") >= 3, haut, bas,
                            () -> envoyer("etudier", args("id", texte(r, "id"), "variante", v)));
                }
                y += 18;
            }
            return paragraphe(g, "Étude : maîtrise 3, table de recherche et " + entier(vue.getAsJsonObject("recherche"), "notesVariante") + " notes.", x, y, largeur, ENCRE_PALE);
        }

        // qualité possible
        y += 2;
        JsonArray p = liste(r, "chances");
        int bx = x;
        for (int i = 0; i < 4 && i < p.size(); i++) {
            int bw = i == 3 ? x + largeur - bx : largeur * p.get(i).getAsInt() / 100;
            if (p.get(i).getAsInt() == 0) continue;
            g.fill(bx, y, bx + bw, y + 7, NOIR);
            g.fill(bx, y + 1, bx + bw - 1, y + 6, Quality.of(i).couleur);
            bx += bw;
        }
        if (sur(x, y, largeur, 8) && my >= haut && my < bas) {
            bulle = new ArrayList<>();
            for (int i = 0; i < p.size(); i++) {
                int c = Quality.of(i).couleur & 0xFFFFFF;
                bulle.add(Component.literal(Quality.of(i).nom + " : " + p.get(i).getAsInt() + " %").withStyle(s -> s.withColor(c)));
            }
            bulle.add(Component.literal("Des ingrédients plus purs améliorent ces chances."));
        }
        y += 10;
        int mieux = 0;
        for (int i = 0; i < p.size(); i++) if (p.get(i).getAsInt() > 0) mieux = i;
        y = ligne(g, "Qualité possible", "jusqu'à " + Quality.of(mieux).nom, x, y, largeur) + 2;

        int demi = (largeur - 4) / 2, max = entier(vue, "lotMax");
        bouton(g, "Lot : " + lot + "/" + max, x, y, demi, max > 1, haut, bas, () -> lot = lot >= max ? 1 : lot + 1);
        bouton(g, meilleurs ? "Purs d'abord" : "Purs à la fin", x + demi + 4, y, demi, true, haut, bas, () -> meilleurs = !meilleurs);
        y += 18;
        if (!var.isEmpty()) {
            String v = variante.equals(Rules.FORTE) ? "Concentrée" : variante.equals(Rules.LONGUE) ? "Prolongée" : "Simple";
            bouton(g, "Version : " + v, x, y, largeur, true, haut, bas, () -> {
                int i = variante.isEmpty() ? 0 : var.indexOf(variante) + 1;
                variante = i >= var.size() ? "" : var.get(i);
            });
            y += 18;
        }
        return y;
    }

    // ---------------------------------------------------------------- ingrédients

    private void ingredients(GuiGraphics g) {
        String q = Texte.simple(saisie[0]);
        List<JsonObject> l = objets(liste(vue, "ingredients"));
        l.removeIf(i -> !Texte.simple(texte(i, "nom")).contains(q));
        liste(g, l, "item", cy + 22, 19, (i, x, y, largeur, c) -> {
            g.renderItem(objet(texte(i, "item")), x + 1, y + 1);
            int a = entier(i, "a");
            String n = a > 0 ? "x" + a : "";
            g.drawString(font, coupe(texte(i, "nom"), largeur - 26 - font.width(n)), x + 20, y + 5, ENCRE, false);
            g.drawString(font, n, x + largeur - 4 - font.width(n), y + 5, VERT, false);
        });
        JsonObject i = choisi(l, "item");
        int x = cx + listeW + 7, y = cy + 7, largeur = cw - listeW - 14;
        if (i == null) {
            paragraphe(g, "Choisis un ingrédient pour savoir où le trouver et à quoi il sert.", x, y + 3, largeur, ENCRE_PALE);
            return;
        }
        int haut = cy + 4, bas = cy + ch - 4;
        g.enableScissor(x - 2, haut, x + largeur + 4, bas);
        y -= defileDetail;
        objet(g, objet(texte(i, "item")), x, y);
        g.drawString(font, titre(texte(i, "nom")), x + 20, y, ENCRE, false);
        g.drawString(font, Catalog.RARETES.get(entier(i, "rarete")), x + 20, y + 11, RARETES[entier(i, "rarete")], false);
        y = paragraphe(g, texte(i, "description"), x, y + 25, largeur, ENCRE_PALE) + 4;
        y = ligne(g, "Valeur", entier(i, "valeur") + " écus", x, y, largeur) + 3;
        int facilite = entier(i, "facilite");
        if (facilite > 0) {
            g.drawString(font, "Bienfait médicinal", x, y, ROUGE, false);
            y = paragraphe(g, texte(i, "bienfait"), x, y + 11, largeur, VERT) + 4;
            y = ligne(g, "Préparation", Plantes.FACILITES.get(facilite - 1), x, y, largeur);
            for (int k = 0; k < 5; k++) {
                int px = x + k * (largeur + 2) / 5, pw = (largeur + 2) / 5 - 2;
                g.fill(px, y, px + pw, y + 5, NOIR);
                g.fill(px + 1, y + 1, px + pw - 1, y + 4, k < facilite ? 0xFF6FA83C : 0xFFB8A47C);
            }
            y += 11;
        }
        g.drawString(font, "Où le trouver", x, y, ROUGE, false);
        y = paragraphe(g, texte(i, "lieux"), x, y + 11, largeur, ENCRE) + 4;
        g.drawString(font, "Usage", x, y, ROUGE, false);
        y = paragraphe(g, texte(i, "utilisation"), x, y + 11, largeur, ENCRE) + 4;
        g.drawString(font, "Tes recettes", x, y, ROUGE, false);
        y += 11;
        for (JsonElement r : liste(i, "recettes")) y = paragraphe(g, "✦ " + r.getAsString(), x, y, largeur, ENCRE);
        int inc = entier(i, "inconnues");
        if (inc > 0) y = paragraphe(g, "+ " + inc + (inc > 1 ? " recettes que tu ignores" : " recette que tu ignores"), x, y, largeur, ENCRE_PALE);
        g.disableScissor();
        maxDetail = Math.max(0, y + defileDetail - bas + 4);
        defileDetail = Math.min(defileDetail, maxDetail);
        glissiere(g, cx + cw - 4, haut, bas, defileDetail, maxDetail);
    }

    // ---------------------------------------------------------------- recherche

    private void recherche(GuiGraphics g) {
        JsonObject re = vue.has("recherche") ? vue.getAsJsonObject("recherche") : new JsonObject();
        int x = cx + 8, y = cy + 7, largeur = cw - 16, bas = cy + ch;
        maxListe = maxDetail = 0;
        g.drawString(font, titre("Expériences"), x, y, ENCRE, false);
        String n = "Notes : " + entier(re, "notes") + "   Essais : " + entier(re, "essais");
        g.drawString(font, n, x + largeur - font.width(n), y + 2, ENCRE_PALE, false);
        y = paragraphe(g, bool(re, "table") ? "Choisis de 2 à 4 ingrédients de ton sac et observe ce qu'ils font ensemble." : "Approche-toi d'une table de recherche pour mener des expériences.",
                x, y + 14, largeur, bool(re, "table") ? ENCRE_PALE : ROUGE) + 3;

        int k = 0;
        for (String id : melange) {
            int px = x + k * 24;
            g.fill(px, y, px + 20, y + 20, 0x70402810);
            cadre(g, px, y, 20, 20, OR_SOMBRE);
            objet(g, objet(id), px + 2, y + 2);
            zone(px, y, 20, 20, () -> melange.remove(id));
            k++;
        }
        for (; k < 4; k++) {
            g.fill(x + k * 24, y, x + k * 24 + 20, y + 20, 0x30402810);
            cadre(g, x + k * 24, y, 20, 20, 0x807A5520);
        }
        int attendre = (int) Math.max(0, entier(re, "attente") - (System.currentTimeMillis() - recu) / 1000);
        boolean ok = bool(re, "table") && bool(re, "ouverte") && melange.size() >= 2 && attendre == 0;
        bouton(g, attendre > 0 ? "Encore " + attendre + " s" : "Expérimenter", x + 102, y + 3, Math.min(120, largeur - 102), ok, cy, bas, () -> {
            JsonArray a = new JsonArray();
            melange.forEach(a::add);
            envoyer("experimenter", args("items", a));
        });
        y += 26;
        int px = x;
        for (JsonElement e : liste(re, "disponibles")) {
            String id = e.getAsString();
            if (y + 20 > bas - 48) break;
            boolean pris = melange.contains(id);
            g.fill(px, y, px + 18, y + 18, pris ? 0x90B07A2A : 0x40402810);
            objet(g, objet(id), px + 1, y + 1);
            zone(px, y, 18, 18, () -> {
                if (!melange.remove(id) && melange.size() < 4) melange.add(id);
            });
            px += 20;
            if (px + 18 > x + largeur) {
                px = x;
                y += 20;
            }
        }
        if (liste(re, "disponibles").isEmpty()) paragraphe(g, "Aucun ingrédient sur toi.", x, y + 4, largeur, ENCRE_PALE);

        int connues = 0, total = 0, pistes = 0;
        for (JsonObject r : objets(liste(vue, "recettes"))) {
            if (!bool(r, "potion")) continue;
            total++;
            if (bool(r, "connue")) connues++;
            else for (JsonObject i : objets(liste(r, "ingredients"))) if (!texte(i, "item").isEmpty()) {
                pistes++;
                break;
            }
        }
        y = bas - 42;
        g.fill(x, y - 4, x + largeur, y - 3, 0x807A5520);
        y = ligne(g, "Potions découvertes", connues + " sur " + total, x, y, largeur);
        barre(g, x, y, largeur, total == 0 ? 0 : connues / (double) total, OR);
        ligne(g, "Pistes dans le grimoire", String.valueOf(pistes), x, y + 11, largeur);
    }

    // ---------------------------------------------------------------- progression

    private void progression(GuiGraphics g) {
        int x = cx + 10, y = cy + 8, largeur = cw - 20;
        maxListe = maxDetail = 0;
        int rang = entier(vue, "rang"), xp = entier(vue, "xp");
        g.drawString(font, titre(texte(vue, "rangNom")), x, y, ENCRE, false);
        String r = "Rang " + rang + " sur 5";
        g.drawString(font, r, x + largeur - font.width(r), y + 2, ENCRE_PALE, false);
        y += 16;
        if (vue.has("xpSuivant")) {
            int de = entier(vue, "xpRang"), a = entier(vue, "xpSuivant");
            barre(g, x, y, largeur, (xp - de) / (double) (a - de), OR);
            y = ligne(g, xp + " / " + a + " xp", "Prochain rang : " + texte(vue, "suivantNom"), x, y + 11, largeur);
            y = paragraphe(g, "Débloque : " + texte(vue, "suivantDebloque") + ".", x, y, largeur, ENCRE_PALE);
        } else {
            barre(g, x, y, largeur, 1, OR);
            y = paragraphe(g, xp + " xp. Tu as atteint le sommet de l'art.", x, y + 11, largeur, ENCRE);
        }
        y += 6;
        g.drawString(font, "Statistiques", x, y, ROUGE, false);
        y += 13;
        if (!vue.has("stats")) return;
        boolean deux = largeur >= 260;
        int col = deux ? (largeur - 14) / 2 : largeur, i = 0, haut = y;
        for (Map.Entry<String, JsonElement> e : vue.getAsJsonObject("stats").entrySet()) {
            int c = deux ? i % 2 : 0, l = deux ? i / 2 : i;
            ligne(g, e.getKey(), e.getValue().getAsString(), x + c * (col + 14), haut + l * 13, col);
            i++;
        }
    }

    // ---------------------------------------------------------------- laboratoire

    private void laboratoire(GuiGraphics g) {
        int x = cx + 8, largeur = cw - 16, haut = cy + 22, bas = cy + ch - 4;
        maxListe = 0;
        g.drawString(font, titre("Laboratoire"), x, cy + 7, ENCRE, false);
        List<JsonObject> l = objets(liste(vue, "labo"));
        if (l.isEmpty()) {
            paragraphe(g, "Aucun équipement à proximité. Fabrique d'abord un établi alchimique, puis le reste depuis l'onglet Fabrication.", x, haut + 4, largeur, ENCRE_PALE);
            maxDetail = 0;
            return;
        }
        maxDetail = Math.max(0, l.size() * 30 - (bas - haut));
        defileDetail = Math.min(defileDetail, maxDetail);
        g.enableScissor(x, haut, x + largeur, bas);
        int y = haut - defileDetail;
        long ecoule = (System.currentTimeMillis() - recu) / 50;
        for (JsonObject s : l) {
            g.fill(x, y, x + largeur, y + 27, 0x30402810);
            g.renderItem(objet(texte(s, "item")), x + 4, y + 5);
            g.drawString(font, coupe(texte(s, "nom") + ", niveau " + entier(s, "niveau"), largeur - 100), x + 26, y + 4, ENCRE, false);
            if (!s.has("recette")) {
                g.drawString(font, "Libre", x + 26, y + 15, VERT, false);
            } else {
                long reste = Math.max(0, s.get("reste").getAsLong() - ecoule);
                boolean mien = bool(s, "mien");
                g.drawString(font, coupe(texte(s, "recette") + (mien ? "" : ", par " + texte(s, "par")), largeur - 120), x + 26, y + 15, ENCRE_PALE, false);
                if (reste > 0) {
                    barre(g, x + largeur - 86, y + 5, 80, 1 - reste / s.get("total").getAsDouble(), OR);
                    String t = Texte.duree((reste + 19) / 20);
                    g.drawString(font, t, x + largeur - 6 - font.width(t), y + 15, ENCRE, false);
                } else if (mien) {
                    bouton(g, "Récupérer", x + largeur - 78, y + 6, 72, true, haut, bas, () -> envoyer("recuperer", args("x", entier(s, "x"), "y", entier(s, "y"), "z", entier(s, "z"))));
                } else {
                    g.drawString(font, "Prêt", x + largeur - 30, y + 9, VERT, false);
                }
            }
            y += 30;
        }
        g.disableScissor();
        glissiere(g, cx + cw - 4, haut, bas, defileDetail, maxDetail);
    }

    // ---------------------------------------------------------------- commandes

    private void contrats(GuiGraphics g) {
        if (nouvelle) {
            commander(g);
            return;
        }
        JsonObject b = vue.has("boite") ? vue.getAsJsonObject("boite") : new JsonObject();
        long ecus = b.has("ecus") ? b.get("ecus").getAsLong() : 0;
        int fioles = entier(b, "fioles"), bas = cy + ch;
        boolean aRetirer = ecus > 0 || fioles > 0;
        bouton(g, "Passer commande", cx + 5, cy + 5, listeW - 10, bool(vue, "contrats"), cy, bas, () -> {
            nouvelle = true;
            choix = "";
            defileListe = 0;
            champs();
        });
        List<JsonObject> l = objets(liste(vue, "commandes"));
        if (l.isEmpty()) paragraphe(g, "Aucune commande pour l'instant.", cx + 7, cy + 28, listeW - 12, ENCRE_PALE);
        liste(g, l, "id", cy + 24, 24, (c, x, y, largeur, ch) -> {
            g.renderItem(fiole(entier(c, "icone")), x + 1, y + 3);
            g.drawString(font, coupe(entier(c, "quantite") + " x " + texte(c, "potion"), largeur - 24), x + 20, y + 3, bool(c, "royal") ? ROUGE : ENCRE, false);
            g.drawString(font, coupe(texte(c, "recompense") + " écus, " + texte(c, "statut").toLowerCase(), largeur - 24), x + 20, y + 13, ENCRE_PALE, false);
        });
        int x = cx + listeW + 7, y = cy + 7, largeur = cw - listeW - 14;
        maxDetail = 0;
        JsonObject c = choisi(l, "id");
        if (c == null) {
            y = paragraphe(g, bool(vue, "potionniste") ? "Choisis une commande pour l'accepter ou la livrer. Les écus du client sont déjà mis de côté."
                    : "Commande tes potions ici : tes écus sont mis de côté et te sont rendus si personne ne livre à temps.", x, y + 3, largeur, ENCRE_PALE);
        } else {
            for (FormattedCharSequence s : font.split(titre(entier(c, "quantite") + " x " + texte(c, "potion")), largeur)) {
                g.drawString(font, s, x, y, ENCRE, false);
                y += 12;
            }
            y += 3;
            y = ligne(g, "Client", texte(c, "de"), x, y, largeur);
            y = ligne(g, "Qualité au moins", texte(c, "qualite"), x, y, largeur);
            y = ligne(g, "Récompense", texte(c, "recompense") + " écus", x, y, largeur);
            y = ligne(g, "Livrées", entier(c, "livre") + "/" + entier(c, "quantite"), x, y, largeur);
            if (c.get("reste").getAsLong() > 0) y = ligne(g, "Temps restant", Texte.duree(c.get("reste").getAsLong()), x, y, largeur);
            y = ligne(g, "Statut", texte(c, "statut"), x, y, largeur);
            if (!texte(c, "par").isEmpty()) y = ligne(g, "Préparée par", texte(c, "par"), x, y, largeur);
            y += 4;
            JsonObject id = args("id", entier(c, "id"));
            switch (texte(c, "action")) {
                case "annuler" -> bouton(g, "Annuler ma commande", x, y, largeur, true, cy, bas, () -> envoyer("contrat_annuler", id));
                case "accepter" -> bouton(g, "Accepter", x, y, largeur, true, cy, bas, () -> envoyer("contrat_accepter", id));
                case "livrer" -> {
                    bouton(g, "Livrer mes fioles", x, y, largeur, true, cy, bas, () -> envoyer("contrat_livrer", id));
                    bouton(g, "Abandonner", x, y + 18, largeur, true, cy, bas, () -> envoyer("contrat_abandonner", id));
                }
                default -> { if (texte(c, "statut").equals("Ouverte")) paragraphe(g, "Tu ne connais pas encore cette recette.", x, y, largeur, ENCRE_PALE); }
            }
        }
        String r = aRetirer ? "Retirer" + (ecus > 0 ? " " + ecus + " écus" : "") + (fioles > 0 ? (ecus > 0 ? "," : "") + " " + fioles + " fioles" : "") : "Rien à retirer";
        bouton(g, r, x, bas - 20, largeur, aRetirer, cy, bas, () -> envoyer("boite", new JsonObject()));
    }

    private void commander(GuiGraphics g) {
        String q = Texte.simple(saisie[0]);
        List<JsonObject> l = objets(liste(vue, "recettes"));
        l.removeIf(r -> !bool(r, "potion") || bool(r, "secrete") || !Texte.simple(texte(r, "nom")).contains(q));
        liste(g, l, "id", cy + 22, 19, (r, x, y, largeur, c) -> {
            g.renderItem(icone(r), x + 1, y + 1);
            g.drawString(font, coupe(texte(r, "nom"), largeur - 24), x + 20, y + 5, ENCRE, false);
        });
        maxDetail = 0;
        int x = cx + listeW + 8, largeur = cw - listeW - 15, bas = cy + ch;
        JsonObject r = choisi(l, "id");
        if (r == null) {
            paragraphe(g, "Quelle potion veux-tu commander ?", x, cy + 10, largeur, ENCRE_PALE);
        } else {
            g.drawString(font, coupe(texte(r, "nom"), largeur), x, cy + 8, ENCRE, false);
            long solde = vue.get("solde").getAsLong();
            g.drawString(font, solde < 0 ? "Aucune monnaie reliée" : "Sur toi : " + solde + " écus", x, cy + 20, solde < 0 ? ROUGE : ENCRE_PALE, false);
            g.drawString(font, "Quantité", x, cy + 37, ENCRE, false);
            g.drawString(font, "Qualité min.", x, cy + 54, ENCRE, false);
            bouton(g, Quality.of(qualiteVoulue).nom, x + 70, cy + 49, Math.max(20, largeur - 70), true, cy, bas, () -> qualiteVoulue = (qualiteVoulue + 1) % 4);
            g.drawString(font, "Récompense", x, cy + 69, ENCRE, false);
            g.drawString(font, "Jours", x, cy + 85, ENCRE, false);
            paragraphe(g, "La récompense est prélevée maintenant, puis rendue si la commande n'est pas livrée à temps.", x, cy + 100, largeur, ENCRE_PALE);
            boolean ok = solde >= 0 && nombre(1) > 0 && nombre(2) > 0 && nombre(3) > 0;
            bouton(g, "Afficher la commande", x, bas - 38, largeur, ok, cy, bas, () -> {
                envoyer("contrat_creer", args("recette", texte(r, "id"), "quantite", nombre(1), "qualite", qualiteVoulue, "recompense", nombre(2), "jours", nombre(3)));
                nouvelle = false;
                choix = "";
                champs();
            });
        }
        bouton(g, "Retour", x, bas - 20, largeur, true, cy, bas, () -> {
            nouvelle = false;
            choix = "";
            champs();
        });
    }

    private int nombre(int i) { return saisie[i].isEmpty() ? 0 : Integer.parseInt(saisie[i]); }

    // ---------------------------------------------------------------- souris

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        for (Zone z : List.copyOf(zones)) {
            if (!z.dans(mouseX, mouseY)) continue;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            z.action.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int d = (int) (scrollY * 19);
        if (mouseX < cx + listeW && maxListe > 0) defileListe = Math.max(0, Math.min(maxListe, defileListe - d));
        else defileDetail = Math.max(0, Math.min(maxDetail, defileDetail - d));
        return true;
    }
}
