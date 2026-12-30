package net.borisshoes.ancestralarchetypes.misc;

import net.borisshoes.borislib.events.Event;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.archetypesId;

public class EcholocationEntityGlowEvent extends Event {
   
   private static final Map<GlowKey, EcholocationEntityGlowEvent> ACTIVE = new HashMap<>();
   
   final Entity entity;
   final ServerPlayer player;
   
   public EcholocationEntityGlowEvent(Entity entity, ServerPlayer player){
      super(archetypesId("echolocation_glow"), 60);
      this.entity = entity;
      this.player = player;
   }
   
   static void addOrRefresh(ServerPlayer player, Entity entity){
      GlowKey key = new GlowKey(player.getUUID(), entity.getUUID());
      EcholocationEntityGlowEvent active = ACTIVE.get(key);
      if(active != null && active.player == player && active.entity == entity && !active.isExpired()){
         active.timeAlive = 0;
         return;
      }
      EcholocationEntityGlowEvent event = new EcholocationEntityGlowEvent(entity, player);
      ACTIVE.put(key, event);
      Event.addEvent(event);
   }
   
   public static void clearActive(){
      ACTIVE.clear();
   }
   
   @Override
   public void onExpiry(){
      super.onExpiry();
      if(ACTIVE.remove(new GlowKey(player.getUUID(), entity.getUUID()), this)){
         ArchetypeUtils.removeGlow(player, entity);
      }
   }
   
   private record GlowKey(UUID player, UUID entity){}
}
