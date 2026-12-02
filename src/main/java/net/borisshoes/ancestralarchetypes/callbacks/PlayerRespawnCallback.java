package net.borisshoes.ancestralarchetypes.callbacks;

import net.borisshoes.ancestralarchetypes.ArchetypeConfig;
import net.borisshoes.ancestralarchetypes.ArchetypeRegistry;
import net.borisshoes.ancestralarchetypes.PlayerArchetypeData;
import net.borisshoes.ancestralarchetypes.items.DirectionalTeleportItem;
import net.borisshoes.ancestralarchetypes.misc.CreakingRespawnManager;
import net.minecraft.server.level.ServerPlayer;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.profile;

public class PlayerRespawnCallback {
   
   public static void onRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive){
      PlayerArchetypeData profile = profile(newPlayer);
      if(profile.hasAbility(ArchetypeRegistry.GIANT_SIZED) ||
            profile.hasAbility(ArchetypeRegistry.MASSIVE_SIZED) ||
            profile.hasAbility(ArchetypeRegistry.MOONLIT_FROG) ||
            profile.hasAbility(ArchetypeRegistry.SLIME_TOTEM) ||
            profile.hasAbility(ArchetypeRegistry.MAGMA_TOTEM) ||
            profile.hasAbility(ArchetypeRegistry.SULFUR_TOTEM)){
         if(alive){
            profile.setHealthUpdate(oldPlayer.getHealth());
         }else{
            profile.setHealthUpdate(oldPlayer.getMaxHealth());
         }
      }
      
      DirectionalTeleportItem.clearAllPlayerCaches(newPlayer.getUUID());
      
      // Drive the Creaking Heart anchored-respawn flow the moment the player leaves the death screen.
      if(!alive){
         profile.clearOxidationTimers();
         if(ArchetypeConfig.getBoolean(profile, ArchetypeRegistry.OXIDATION_RESET_ON_DEATH)) profile.setOxidation(0.0);
         CreakingRespawnManager.onRespawn(newPlayer);
      }
   }
}
