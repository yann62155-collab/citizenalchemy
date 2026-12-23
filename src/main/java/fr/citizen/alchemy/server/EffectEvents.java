package fr.citizen.alchemy.server;

import fr.citizen.alchemy.Registre;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Effets propres au mod qui réagissent aux combats. */
public final class EffectEvents {
    private EffectEvents() {}

    /** Élixir de l'Ombre : les créatures ne te prennent plus pour cible, sauf si tu les as frappées. */
    @SubscribeEvent
    public static void cible(LivingChangeTargetEvent e) {
        LivingEntity cible = e.getNewAboutToBeSetTarget();
        if (cible != null && cible.hasEffect(Registre.OMBRE) && e.getEntity().getLastHurtByMob() != cible) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void degats(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity attaquant) || attaquant == e.getEntity()) return;
        MobEffectInstance precision = attaquant.getEffect(Registre.PRECISION);
        if (precision != null && e.getSource().getDirectEntity() instanceof AbstractArrow)
            e.setAmount(e.getAmount() * (1.2F + 0.2F * precision.getAmplifier()));
        MobEffectInstance dragon = attaquant.getEffect(Registre.SOUFFLE_DU_DRAGON);
        if (dragon != null && e.getSource().getDirectEntity() == attaquant) {
            e.setAmount(e.getAmount() * (1.15F + 0.1F * dragon.getAmplifier()));
            e.getEntity().igniteForSeconds(4 + 2 * dragon.getAmplifier());
        }
    }

    /** Essence de Phoenix : une seule renaissance, sauf face au vide et aux commandes. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mort(LivingDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v.level() instanceof ServerLevel level) || !v.hasEffect(Registre.RENAISSANCE) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        MobEffectInstance i = v.getEffect(Registre.RENAISSANCE);
        e.setCanceled(true);
        v.removeEffect(Registre.RENAISSANCE);
        v.setHealth(Math.min(v.getMaxHealth(), v.getMaxHealth() * (0.4F + 0.2F * i.getAmplifier())));
        v.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        level.sendParticles(ParticleTypes.FLAME, v.getX(), v.getY() + 1, v.getZ(), 80, 0.5, 0.8, 0.5, 0.08);
        level.playSound(null, v.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1, 1);
    }
}
