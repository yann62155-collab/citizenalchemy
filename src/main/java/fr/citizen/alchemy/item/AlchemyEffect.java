package fr.citizen.alchemy.item;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.ObjIntConsumer;

public class AlchemyEffect extends MobEffect {
    private int periode;
    private ObjIntConsumer<LivingEntity> action;

    public AlchemyEffect(MobEffectCategory categorie, int couleur) { super(categorie, couleur); }

    public AlchemyEffect chaque(int ticks, ObjIntConsumer<LivingEntity> action) {
        this.periode = ticks;
        this.action = action;
        return this;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duree, int niveau) { return action != null && duree % periode == 0; }

    @Override
    public boolean applyEffectTick(LivingEntity entite, int niveau) {
        if (action != null && !entite.level().isClientSide) action.accept(entite, niveau);
        return true;
    }
}
