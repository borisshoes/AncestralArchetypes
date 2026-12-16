package net.borisshoes.ancestralarchetypes.callbacks;

import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.borislib.utils.SoundUtils;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.feline.CatSoundVariant;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

public class BlockUseCallback {
   private static final int MEOW_COOLDOWN = 40;
   
   public static InteractionResult useBlock(Player playerEntity, Level world, InteractionHand hand, BlockHitResult hitResult){
      meow(playerEntity, hand);
      return InteractionResult.PASS;
   }
   
   private static void meow(Player playerEntity, InteractionHand hand){
      if(!(playerEntity instanceof ServerPlayer player) || hand != InteractionHand.MAIN_HAND) return;
      if(player.isSpectator() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;

      PlayerArchetypeData profile = profile(player);
      if(profile.getArchetype() != ArchetypeRegistry.FELID || profile.getMeowCooldown() > 0) return;

      List<SoundEvent> meows = new ArrayList<>();
      CatSoundVariant.CatSoundSet cat = SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds();
      meows.add(cat.ambientSound().orElseThrow().value());
      meows.add(cat.strayAmbientSound().orElseThrow().value());
      meows.add(cat.purreowSound().orElseThrow().value());
      meows.add(SoundEvents.BABY_CAT_SOUND_SET.ambientSound().orElseThrow().value());
      if(profile.getSubArchetype() == ArchetypeRegistry.OCELOT){
         meows.add(SoundEvents.OCELOT_AMBIENT);
         meows.add(SoundEvents.OCELOT_AMBIENT);
      }

      SoundEvent meow = meows.get(player.getRandom().nextInt(meows.size()));
      SoundUtils.playSound(player.level(), player.blockPosition(), meow, SoundSource.PLAYERS, 1.0f, Mth.randomBetween(player.getRandom(), 0.85f, 1.2f));
      profile.setMeowCooldown(MEOW_COOLDOWN);
   }
}
