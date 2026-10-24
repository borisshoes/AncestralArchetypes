package net.borisshoes.ancestralarchetypes.callbacks;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import net.borisshoes.borislib.timers.TickTimerCallback;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class ChestHighlightCallback extends TickTimerCallback {

   private final List<ElementHolder> holders;

   public ChestHighlightCallback(int time, ServerPlayer player, List<ElementHolder> holders){
      super(time, null, player);
      this.holders = holders;
   }

   @Override
   public void onTimer(){
      holders.forEach(ElementHolder::destroy);
   }
}
