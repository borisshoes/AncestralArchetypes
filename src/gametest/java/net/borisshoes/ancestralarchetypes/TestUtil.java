package net.borisshoes.ancestralarchetypes;

import com.mojang.brigadier.context.ContextChain;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Game tests share the server and the static archetype lookup, so every test removes what it adds before it ends.
// Tests run their checks synchronously in the test method so no other test can see the state in between.
final class TestUtil {

   private TestUtil(){}

   static Archetype customClass(String id){
      Archetype archetype = new Archetype(id, false, Component.literal("Class " + id), Component.literal("A test class"), new ItemStackTemplate(Items.DIRT), 0x123456);
      if(!ArchetypeServerData.createClass(archetype)) throw new IllegalStateException("Couldn't create test class " + id);
      return archetype;
   }

   static SubArchetype customArchetype(String id, Archetype parent, ArchetypeAbility... abilities){
      SubArchetype subArchetype = new SubArchetype(id, false, Component.literal("Archetype " + id), Component.literal("A test archetype of %s"),
            EntityTypes.PIG, new ItemStackTemplate(Items.STONE), 0x654321, parent, List.of(abilities));
      if(!ArchetypeServerData.createArchetype(subArchetype)) throw new IllegalStateException("Couldn't create test archetype " + id);
      return subArchetype;
   }

   // Removes custom entries and edits made by a test, without the side effects of a full ArchetypeLookup reset
   static void cleanUp(MinecraftServer server, String... ids){
      for(String id : ids){
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(id);
         if(subArchetype != null && !subArchetype.isBuiltIn()) ArchetypeServerData.deleteArchetype(server, subArchetype);
      }
      for(String id : ids){
         Archetype archetype = ArchetypeLookup.getArchetype(id);
         if(archetype != null && !archetype.isBuiltIn()) ArchetypeServerData.deleteClass(archetype);
      }
   }

   static void resetBuiltIn(MinecraftServer server, String... ids){
      for(String id : ids){
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(id);
         if(subArchetype != null && subArchetype.isBuiltIn()){
            ArchetypeServerData.resetToDefaults(server, subArchetype);
            ArchetypeServerData.setEnabled(server, subArchetype, true);
         }
         Archetype archetype = ArchetypeLookup.getArchetype(id);
         if(archetype != null && archetype.isBuiltIn()) ArchetypeServerData.resetToDefaults(archetype);
      }
   }

   @SuppressWarnings("removal")
   static ServerPlayer player(GameTestHelper helper){
      return helper.makeMockServerPlayerInLevel();
   }

   static void removePlayer(ServerPlayer player){
      player.level().getServer().getPlayerList().remove(player);
   }

   // Runs a command as the server console and returns its result, failing the test on a syntax error
   static int command(GameTestHelper helper, String command){
      MinecraftServer server = helper.getLevel().getServer();
      CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
      try{
         // 26.4 no longer exposes the dispatcher, this parses like Commands#performPrefixedCommand but runs the command directly for its result
         ContextChain<CommandSourceStack> chain = server.getCommands().parseBox().parse(command, ParseContext.of(source)).unpack();
         return chain.executeAll(source, (context, success, result) -> {});
      }catch(CommandSyntaxException e){
         throw new GameTestAssertException(Component.literal("Command '" + command + "' failed to parse: " + e.getMessage()), 0);
      }
   }

   static List<Component> notes(){
      return new ArrayList<>();
   }

   static boolean hasNote(List<Component> notes, String key){
      return notes.stream().anyMatch(note -> note.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents
            && contents.getKey().equals("text.ancestralarchetypes.data." + key));
   }

   static <T> void assertEquals(GameTestHelper helper, T actual, T expected, String what){
      helper.assertValueEqual(actual, expected, what);
   }

   static void assertSetEquals(GameTestHelper helper, Set<?> actual, Set<?> expected, String what){
      helper.assertTrue(actual.equals(expected), what + ": expected " + expected + " but was " + actual);
   }
}
