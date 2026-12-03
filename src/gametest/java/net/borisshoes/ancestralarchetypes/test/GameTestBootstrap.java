package net.borisshoes.ancestralarchetypes.test;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.gametest.framework.GameTestServer;

// BorisLib starts its data storage from dedicated and integrated server mixins, which the game test server doesn't run
public class GameTestBootstrap implements ModInitializer {
   @Override
   public void onInitialize(){
      ServerLifecycleEvents.SERVER_STARTING.register(server -> {
         if(!(server instanceof GameTestServer)) return;
         BorisLib.SERVER = server;
         DataAccess.onServerStarted(server);
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
         if(server instanceof GameTestServer) DataAccess.onServerStop(server);
      });
   }
}
