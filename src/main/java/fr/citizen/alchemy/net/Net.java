package fr.citizen.alchemy.net;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.server.Service;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.Consumer;

/** Deux paquets : le client demande une action, le serveur répond par ce que le joueur a le droit de voir. */
public final class Net {
    /** Renseigné côté client uniquement. */
    public static volatile Consumer<String> affichage;

    public record Vue(String json) implements CustomPacketPayload {
        public static final Type<Vue> TYPE = new Type<>(CitizenAlchemy.id("vue"));
        public static final StreamCodec<ByteBuf, Vue> CODEC = ByteBufCodecs.stringUtf8(1_000_000).map(Vue::new, Vue::json);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Action(String action, String args) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(CitizenAlchemy.id("action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(32), Action::action,
                ByteBufCodecs.stringUtf8(1024), Action::args,
                Action::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private Net() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(Vue.TYPE, Vue.CODEC, (p, ctx) -> {
            Consumer<String> a = affichage;
            if (a != null) a.accept(p.json());
        });
        r.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) Service.recevoir(sp, p.action(), p.args());
        });
    }

    public static void envoyer(ServerPlayer joueur, String json) { PacketDistributor.sendToPlayer(joueur, new Vue(json)); }
}
