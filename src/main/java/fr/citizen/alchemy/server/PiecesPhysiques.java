package fr.citizen.alchemy.server;

import fr.citizen.alchemy.api.FournisseurEcus;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.item.Donnees;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/** Paiement avec les pièces d'écus déjà en circulation, listées dans reglages.json. */
public final class PiecesPhysiques implements FournisseurEcus {
    private record Pieces(Item[] items, int[] valeurs) {}

    /** Null si une pièce manque ou s'il n'existe pas de pièce de 1 : la monnaie ne pourrait pas être rendue juste. */
    private static Pieces pieces() {
        List<Map.Entry<String, Integer>> l = Config.reglages().pieces.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).toList();
        if (l.isEmpty() || l.get(l.size() - 1).getValue() != 1) return null;
        Item[] items = new Item[l.size()];
        int[] valeurs = new int[l.size()];
        for (int i = 0; i < items.length; i++) {
            items[i] = Donnees.objet(l.get(i).getKey());
            valeurs[i] = l.get(i).getValue();
            if (items[i] == null) return null;
        }
        return new Pieces(items, valeurs);
    }

    private static long[] compter(ServerPlayer joueur, Pieces p) {
        long[] n = new long[p.items.length];
        Inventory inv = joueur.getInventory();
        for (int s = 0; s < inv.getContainerSize(); s++)
            for (int i = 0; i < n.length; i++) if (inv.getItem(s).is(p.items[i])) n[i] += inv.getItem(s).getCount();
        return n;
    }

    @Override
    public boolean disponible() { return pieces() != null; }

    @Override
    public long solde(ServerPlayer joueur) {
        Pieces p = pieces();
        if (p == null) return 0;
        long total = 0;
        long[] n = compter(joueur, p);
        for (int i = 0; i < n.length; i++) total += n[i] * p.valeurs[i];
        return total;
    }

    @Override
    public boolean retirer(ServerPlayer joueur, long montant, String motif) {
        Pieces p = pieces();
        long[] plan = p == null ? null : Rules.payer(p.valeurs, compter(joueur, p), montant);
        if (plan == null) return false;
        Inventory inv = joueur.getInventory();
        for (int i = 0; i < p.items.length; i++) {
            long reste = plan[i];
            for (int s = 0; s < inv.getContainerSize() && reste > 0; s++) {
                ItemStack st = inv.getItem(s);
                if (!st.is(p.items[i])) continue;
                int n = (int) Math.min(reste, st.getCount());
                st.shrink(n);
                reste -= n;
            }
        }
        long rendu = plan[p.items.length];
        if (rendu > 0) donner(joueur, rendu, motif);
        joueur.containerMenu.broadcastChanges();
        return true;
    }

    @Override
    public boolean donner(ServerPlayer joueur, long montant, String motif) {
        Pieces p = pieces();
        if (p == null || montant < 0) return false;
        long[] n = Rules.monnaie(p.valeurs, montant);
        for (int i = 0; i < n.length; i++) Service.donner(joueur, new ItemStack(p.items[i]), n[i]);
        return true;
    }
}
