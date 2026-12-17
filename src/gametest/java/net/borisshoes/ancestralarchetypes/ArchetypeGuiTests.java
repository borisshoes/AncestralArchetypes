package net.borisshoes.ancestralarchetypes;

import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.borisshoes.ancestralarchetypes.gui.ArchetypeEditorGui;
import net.borisshoes.ancestralarchetypes.gui.ArchetypeSelectionGui;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.impl.networking.context.PacketContextImpl;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

import static net.borisshoes.ancestralarchetypes.TestUtil.*;

public class ArchetypeGuiTests {

   // 26.4 clients wrap long tooltip lines, but the abilities' lore has its own line breaks, so every Archetypes item a
   // vanilla client is sent turns the wrapping off
   @GameTest
   public void itemLoreKeepsItsLineBreaksOnClients(GameTestHelper helper){
      RegistryAccess registries = helper.getLevel().registryAccess();
      List<String> problems = new ArrayList<>();
      PacketContext.runWithContext(new Connection(PacketFlow.SERVERBOUND), () -> {
         for(Item item : ArchetypeRegistry.ITEMS){
            ItemStack client = PolymerItemUtils.getPolymerItemStack(item.getDefaultInstance(), PacketContext.get(), registries);
            if(client.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).splitLines()) problems.add(ArchetypeRegistry.ITEMS.getKey(item).toString());
         }
      });
      helper.assertFalse(ArchetypeRegistry.ITEMS.size() == 0, "No Archetypes items to check");
      helper.assertTrue(problems.isEmpty(), "Lore would be wrapped on clients for: " + String.join(", ", problems));
      helper.succeed();
   }
   
   // Some abilities add lore lines to vanilla items, like Fish Lover's regeneration line on Raw Cod, and 26.4 clients wrapped them
   @GameTest
   public void abilityLoreOnVanillaItemsKeepsItsLineBreaks(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         SubArchetype subArchetype = customArchetype("gui_fish", customClass("gui_fish_class"), ArchetypeRegistry.FISH_LOVER);
         AncestralArchetypes.profile(player).changeArchetype(player, subArchetype, false);
         // Fabric fills in the game profile during login, which mock players skip
         player.connection.getPacketContext().set(PacketContextImpl.GAME_PROFILE, player.getGameProfile());
         ItemStack[] client = new ItemStack[1];
         PacketContext.runWithContext(player.connection, () -> client[0] = PolymerItemUtils.getPolymerItemStack(new ItemStack(Items.COD), PacketContext.get(), helper.getLevel().registryAccess()));
         
         ItemLore lore = client[0].getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
         helper.assertTrue(lore.lines().stream().anyMatch(line -> line.getString().contains("regenerates")), "Raw Cod was sent without the Fish Lover line: " + lore.lines());
         
         // The defaults heal exactly 5 HP over 3 seconds; 0.0834 HP per tick showed 2.502 hearts. Read from the defaults, since
         // a config file saved before the change keeps the old value
         double regenRate = Double.parseDouble(ArchetypeRegistry.FISH_LOVER_REGENERATION.makeConfigValue().getDefaultValueString());
         int regenTime = Integer.parseInt(ArchetypeRegistry.FISH_LOVER_DURATION.makeConfigValue().getDefaultValueString());
         assertEquals(helper, new DecimalFormat("0.###").format(regenRate * regenTime / 2.0), "2.5", "default Fish Lover hearts");
         helper.assertFalse(client[0].getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).splitLines(), "The Fish Lover line would be wrapped on the client");
      }finally{
         removePlayer(player);
         cleanUp(server, "gui_fish", "gui_fish_class");
      }
      helper.succeed();
   }
   
   // The detail screen had room for 28 abilities and dropped the rest
   @GameTest
   public void abilityListIsPaged(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      try{
         List<ArchetypeAbility> all = new ArrayList<>();
         ArchetypeRegistry.ABILITIES.forEach(all::add);
         SubArchetype subArchetype = customArchetype("gui_paged", customClass("gui_paged_class"), all.toArray(ArchetypeAbility[]::new));
         int expected = subArchetype.getActualAbilities().size();
         helper.assertTrue(expected > ArchetypeSelectionGui.DetailGui.ABILITIES_PER_PAGE * 2, "enough abilities for several pages");

         ArchetypeSelectionGui.DetailGui gui = new ArchetypeSelectionGui.DetailGui(new ArchetypeSelectionGui(player, true), subArchetype);
         int pages = gui.abilityPages();
         assertEquals(helper, pages, (int) Math.ceil(expected / 28.0), "page count");
         int shown = 0;
         for(int page = 0; page < pages; page++){
            gui.showAbilityPage(page);
            int onPage = countAbilities(gui);
            helper.assertTrue(onPage > 0 && onPage <= 28, "page " + page + " shows " + onPage + " abilities");
            shown += onPage;
         }
         assertEquals(helper, shown, expected, "every ability is on some page");
         gui.showAbilityPage(pages + 5);
         assertEquals(helper, gui.abilityPage(), pages - 1, "pages past the end clamp to the last page");
         gui.showAbilityPage(-1);
         assertEquals(helper, gui.abilityPage(), 0, "pages before the start clamp to the first page");

         SubArchetype small = customArchetype("gui_small", ArchetypeLookup.getArchetype("gui_paged_class"), ArchetypeRegistry.SPEEDY, ArchetypeRegistry.LEAP);
         ArchetypeSelectionGui.DetailGui smallGui = new ArchetypeSelectionGui.DetailGui(new ArchetypeSelectionGui(player, true), small);
         assertEquals(helper, smallGui.abilityPages(), 1, "a short list has one page");
         assertEquals(helper, countAbilities(smallGui), 2, "a short list shows every ability");
      }finally{
         removePlayer(player);
         cleanUp(server, "gui_paged", "gui_small", "gui_paged_class");
      }
      helper.succeed();
   }

   // An archetype whose custom class failed to load has no class, and players could still pick it
   @GameTest
   public void classlessArchetypeCantBePicked(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      ServerPlayer player = player(helper);
      player.addTag("gui_target");
      try{
         SubArchetype classless = new SubArchetype("gui_classless", false, Component.literal("Classless"), Component.empty(),
               null, new ItemStackTemplate(Items.STONE), 0xABCDEF, null, List.of(ArchetypeRegistry.SPEEDY));
         ArchetypeServerData.createArchetype(classless);
         SubArchetype normal = customArchetype("gui_classed", customClass("gui_classed_class"), ArchetypeRegistry.SPEEDY);
         helper.assertTrue(!classless.isSelectable() && normal.isSelectable(), "only archetypes with a class are selectable");

         ArchetypeSelectionGui selection = new ArchetypeSelectionGui(player, false);
         selection.buildPage();
         boolean admin = player.checkPermission(Identifier.fromNamespaceAndPath(AncestralArchetypes.MOD_ID, "enablearchetype"), PermissionLevel.GAMEMASTERS);
         assertEquals(helper, selection.getItemList().contains(classless), admin, "only admins see a classless archetype");
         helper.assertTrue(selection.getItemList().contains(normal), "a normal archetype is listed");

         helper.assertTrue(!hasConfirm(new ArchetypeSelectionGui.DetailGui(selection, classless)), "no confirm button without a class");
         helper.assertTrue(hasConfirm(new ArchetypeSelectionGui.DetailGui(selection, normal)), "confirm button with a class");

         assertEquals(helper, command(helper, "archetypes setArchetype @a[tag=gui_target] gui_classless"), 0, "the command refuses it too");
         helper.assertTrue(AncestralArchetypes.profile(player).getSubArchetypeId().isEmpty(), "player wasn't given it");
      }finally{
         removePlayer(player);
         cleanUp(server, "gui_classless", "gui_classed", "gui_classed_class");
      }
      helper.succeed();
   }

   // The anvil takes 50 characters, and most of this mod's keys are longer
   @GameTest
   public void editorKeysFitTheAnvil(GameTestHelper helper){
      for(SubArchetype subArchetype : ArchetypeLookup.subArchetypes()){
         if(!subArchetype.isBuiltIn()) continue;
         for(Component text : List.of(subArchetype.getName(), subArchetype.getRawDescription())){
            String key = ((TranslatableContents) text.getContents()).getKey();
            String shown = ArchetypeEditorGui.shortenKey(key);
            helper.assertTrue(shown.length() <= 50, "key shown as " + shown + " is too long for the anvil");
            assertEquals(helper, ArchetypeEditorGui.expandKey(shown), key, "shortened key expands back");
         }
      }
      for(Archetype archetype : ArchetypeLookup.archetypes()){
         if(!archetype.isBuiltIn()) continue;
         String key = ((TranslatableContents) archetype.getRawDescription().getContents()).getKey();
         assertEquals(helper, ArchetypeEditorGui.expandKey(ArchetypeEditorGui.shortenKey(key)), key, "class key round trips");
      }
      assertEquals(helper, ArchetypeEditorGui.shortenKey("block.minecraft.stone"), "block.minecraft.stone", "other keys are left alone");
      assertEquals(helper, ArchetypeEditorGui.expandKey("block.minecraft.stone"), "block.minecraft.stone", "other keys aren't prefixed");
      assertEquals(helper, ArchetypeEditorGui.expandKey("ancestralarchetypes.ability.name.leap"), "ancestralarchetypes.ability.name.leap", "full keys still work");
      helper.succeed();
   }

   private static int countAbilities(SimpleGui gui){
      int count = 0;
      for(int slot = 0; slot < gui.getSize(); slot++){
         if(nameKey(gui, slot).startsWith("ancestralarchetypes.ability.name.")) count++;
      }
      return count;
   }

   private static boolean hasConfirm(SimpleGui gui){
      for(int slot = 0; slot < gui.getSize(); slot++){
         if(nameKey(gui, slot).equals("text.ancestralarchetypes.confirm_selection")) return true;
      }
      return false;
   }

   private static String nameKey(SimpleGui gui, int slot){
      GuiElement element = gui.getGuiElement(slot);
      if(element == null) return "";
      Component name = element.getItemStack().get(DataComponents.CUSTOM_NAME);
      return name != null && name.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
   }
}
