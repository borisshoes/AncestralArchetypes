package net.borisshoes.ancestralarchetypes;

import com.google.gson.JsonObject;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.ancestralarchetypes.gui.ArchetypeEditorGui;
import net.borisshoes.ancestralarchetypes.gui.ArchetypeSelectionGui;
import net.borisshoes.borislib.config.ConfigValue;
import net.borisshoes.borislib.config.IConfigSetting;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ComponentArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.minecraft.commands.arguments.StringArgument.getString;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;

public class ArchetypeCommands {
   
   private static void logCommandSuccess(CommandContext<CommandSourceStack> context){
      if(CONFIG.getBoolean(ArchetypeRegistry.LOG_COMMAND_USAGE)){
         String executor = context.getSource().getTextName();
         String command = context.getInput();
         log(0, "[Command] " + executor + " executed: /" + command);
      }
   }
   
   public static CompletableFuture<Suggestions> getAbilitySuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder, String archetypeId, boolean curAbilities, boolean invert){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      Set<String> items = new HashSet<>();
      SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
      if(subArchetype != null && curAbilities){
         if(invert){
            ArchetypeRegistry.ABILITIES.stream().filter(key -> !subArchetype.getRawAbilities().contains(key)).forEach(key -> items.add(key.id().toLowerCase(Locale.ROOT)));
         }else{
            subArchetype.getRawAbilities().forEach(key -> items.add(key.id().toLowerCase(Locale.ROOT)));
         }
      }else{
         ArchetypeRegistry.ABILITIES.registryKeySet().forEach(key -> items.add(key.identifier().getPath().toLowerCase(Locale.ROOT)));
      }
      items.stream().filter(s -> s.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }
   
   public static CompletableFuture<Suggestions> getSubArchetypeSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      return getSubArchetypeSuggestions(builder, sub -> true, true);
   }
   
   public static CompletableFuture<Suggestions> getEnabledSubArchetypeSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      return getSubArchetypeSuggestions(builder, SubArchetype::isSelectable, true);
   }
   
   public static CompletableFuture<Suggestions> getSubArchetypeSuggestions(SuggestionsBuilder builder, Predicate<SubArchetype> filter, boolean includeNone){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      Set<String> items = new HashSet<>();
      ArchetypeLookup.subArchetypes().stream().filter(filter).forEach(sub -> items.add(sub.getId()));
      if(includeNone) items.add("none");
      items.stream().filter(s -> s.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }
   
   public static CompletableFuture<Suggestions> getTrimSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      Set<String> items = new HashSet<>();
      context.getSource().server().registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).listElements().forEach(entry -> items.add(entry.getRegisteredName().replaceAll("^minecraft:", "").toLowerCase(Locale.ROOT)));
      items.add("");
      items.stream().filter(s -> s.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }
   
   public static <E extends Enum<E>> CompletableFuture<Suggestions> getEnumSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder, Class<E> enumClass){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      Set<String> items = new HashSet<>();
      for(E value : enumClass.getEnumConstants()){
         items.add(value.name().toLowerCase(Locale.ROOT));
      }
      items.stream().filter(s -> s.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }
   
   public static int setSubArchetype(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets, String archetypeId){
      try{
         CommandSourceStack source = context.getSource();
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null && !archetypeId.equals("none")){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         if(subArchetype != null && !subArchetype.isEnabled()){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_disabled", subArchetype.getName()));
            return 0;
         }
         if(subArchetype != null && !subArchetype.isSelectable()){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_no_class", subArchetype.getName(), subArchetype.getId()));
            return 0;
         }
         
         for(ServerPlayer target : targets){
            PlayerArchetypeData profile = profile(target);
            if(archetypeId.equals("none")){
               profile.changeArchetype(target, null, true);
            }else{
               profile.changeArchetype(target, subArchetype, true);
            }
         }
         
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.changed_archetypes", targets.size(), archetypeId).withStyle(ChatFormatting.AQUA), true);
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int addChanges(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets, int changes){
      try{
         CommandSourceStack source = context.getSource();
         for(ServerPlayer target : targets){
            PlayerArchetypeData profile = profile(target);
            profile.increaseAllowedChanges(changes);
         }
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.added_changes", changes, targets.size()).withStyle(ChatFormatting.AQUA), true);
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int getAbilities(CommandContext<CommandSourceStack> context, String archetypeId){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         SubArchetype subArchetype;
         boolean personal = false;
         if(archetypeId == null || archetypeId.isEmpty()){
            subArchetype = profile.getSubArchetype();
            personal = true;
            if(subArchetype == null){
               source.sendFailure(Component.literal("You have no archetype"));
               return 0;
            }
         }else{
            subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
            if(subArchetype == null){
               source.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
               return 0;
            }
         }
         
         MutableComponent feedback = Component.empty();
         Archetype archetype = subArchetype.getArchetype();
         MutableComponent className = archetype == null ? Component.translatable("text.ancestralarchetypes.none") : archetype.getName().withColor(archetype.color());
         feedback.append(Component.translatable(personal ? "command.ancestralarchetypes.abilities_get_personal" : "command.ancestralarchetypes.archetype_get",
               subArchetype.getName().withColor(subArchetype.getColor()).withStyle(ChatFormatting.BOLD),
               className.withStyle(ChatFormatting.BOLD)).withStyle(ChatFormatting.AQUA)).append(Component.literal("\n"));
         for(ArchetypeAbility ability : subArchetype.getActualAbilities()){
            feedback.append(ability.getName().withStyle(ChatFormatting.DARK_AQUA)).append(Component.literal("\n"));
            for(IConfigSetting<?> config : ability.reliantConfigs()){
               MutableComponent text = MutableComponent.create(new TranslatableContents(ConfigValue.getTranslation(config.getName(), MOD_ID, "getter_setter"), null,
                     new String[]{ArchetypeConfig.format(ArchetypeConfig.get(subArchetype, config))}));
               feedback.append(Component.translatable("text.ancestralarchetypes.list_item", text).withStyle(ChatFormatting.DARK_GREEN)).append(Component.literal("\n"));
            }
         }
         source.sendSuccess(() -> feedback, false);
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int resetAbilityCooldowns(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         return resetAbilityCooldowns(context, List.of(source.getPlayer()));
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int resetAbilityCooldowns(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets){
      try{
         CommandSourceStack source = context.getSource();
         
         for(ServerPlayer target : targets){
            PlayerArchetypeData profile = profile(target);
            profile.resetAbilityCooldowns();
         }
         
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.reset_cooldowns", targets.size()).withStyle(ChatFormatting.AQUA), false);
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int test(CommandContext<CommandSourceStack> context){
      if(!DEV_MODE)
         return 0;
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         //ArchetypeSelectionGui selectionGui = new ArchetypeSelectionGui(player, null);
         //selectionGui.open();
         
         ItemStack stack = player.getMainHandItem();
         
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int setGliderColor(CommandContext<CommandSourceStack> context, String color, String trimColor){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         try{
            if(color.startsWith("0x")){
               color = color.substring(2);
            }else if(color.startsWith("#")){
               color = color.substring(1);
            }
            
            int parsedColor;
            if(color.matches("[0-9A-Fa-f]{6}")){
               parsedColor = Integer.parseInt(color, 16);
            }else{
               parsedColor = Integer.parseInt(color);
            }
            
            if(trimColor.isEmpty()){
               profile.setGliderTrimMaterial(null);
            }else{
               Optional<Holder.Reference<TrimMaterial>> material = context.getSource().getServer().registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).get(Identifier.parse(trimColor));
               if(material.isEmpty()){
                  source.sendFailure(Component.translatable("command.ancestralarchetypes.trim_error"));
                  return -1;
               }else{
                  profile.setGliderTrimMaterial(material.get());
               }
            }
            
            profile.setGliderColor(parsedColor);
            source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.glider_success", String.format("%06X", parsedColor), trimColor.isEmpty() ? "none" : trimColor), false);
            logCommandSuccess(context);
            return 1;
         }catch(Exception e){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.glider_error"));
            return -1;
         }
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int setHelmetColor(CommandContext<CommandSourceStack> context, String color, String trimColor){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         try{
            if(color.startsWith("0x")){
               color = color.substring(2);
            }else if(color.startsWith("#")){
               color = color.substring(1);
            }
            
            int parsedColor;
            if(color.matches("[0-9A-Fa-f]{6}")){
               parsedColor = Integer.parseInt(color, 16);
            }else{
               parsedColor = Integer.parseInt(color);
            }
            
            if(trimColor.isEmpty()){
               profile.setHelmetTrimMaterial(null);
            }else{
               Optional<Holder.Reference<TrimMaterial>> material = context.getSource().getServer().registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).get(Identifier.parse(trimColor));
               if(material.isEmpty()){
                  source.sendFailure(Component.translatable("command.ancestralarchetypes.trim_error"));
                  return -1;
               }else{
                  profile.setHelmetTrimMaterial(material.get());
               }
            }
            
            profile.setHelmetColor(parsedColor);
            source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.helmet_success", String.format("%06X", parsedColor), trimColor.isEmpty() ? "none" : trimColor), false);
            logCommandSuccess(context);
            return 1;
         }catch(Exception e){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.helmet_error"));
            return -1;
         }
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int setHorseVariant(CommandContext<CommandSourceStack> context, String color, String markings){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         Variant horseColor = Arrays.stream(Variant.values()).filter(value -> value.name().equalsIgnoreCase(color)).findFirst().orElse(null);
         Markings marking = Arrays.stream(Markings.values()).filter(value -> value.name().equalsIgnoreCase(markings)).findFirst().orElse(null);
         
         if(horseColor == null || marking == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.horse_error"));
            return -1;
         }
         
         profile.setHorseVariant(horseColor, marking);
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.horse_success", (horseColor.name() + " " + marking.name())), false);
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int setMountName(CommandContext<CommandSourceStack> context, String name){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         if(name != null){
            String sanitized = StringUtil.filterText(name);
            if(sanitized.length() > 50){
               source.sendFailure(Component.translatable("command.ancestralarchetypes.mount_name_error"));
               return -1;
            }
            name = sanitized;
         }
         
         profile.setMountName(name);
         String finalName = name;
         if(name != null){
            source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.mount_name_success", finalName), false);
         }else{
            source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.mount_name_reset"), false);
         }
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int getItems(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "items"), PermissionLevel.ALL)){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.no_permission").withStyle(ChatFormatting.RED));
            return -1;
         }
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         if(!profile.giveAbilityItems(player, false)){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.ability_items_error"));
            return -1;
         }else{
            source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.ability_items_success"), false);
            logCommandSuccess(context);
            return 1;
         }
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int toggleOxidationBar(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "toggleoxidationbar"), PermissionLevel.ALL)){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.no_permission").withStyle(ChatFormatting.RED));
            return -1;
         }
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }

         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);

         boolean showBar = !profile.showOxidationBar();
         profile.setShowOxidationBar(showBar);
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.oxidation_bar", Boolean.toString(showBar)), false);
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }

   public static int toggleReminders(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "togglereminders"), PermissionLevel.ALL)){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.no_permission").withStyle(ChatFormatting.RED));
            return -1;
         }
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         boolean giveReminders = !profile.giveReminders();
         profile.setReminders(giveReminders);
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.reminders", giveReminders ? "true" : "false"), false);
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int changeArchetype(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "changearchetype"), PermissionLevel.ALL)){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.no_permission").withStyle(ChatFormatting.RED));
            return -1;
         }
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         long tickDiff = profile.getTicksSinceArchetypeChange() - CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN);
         if(tickDiff < 0){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.change_archetype_cooldown", -tickDiff / 20));
            return -1;
         }
         
         if(!profile.canChangeArchetype()){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.change_archetype_error"));
            return -1;
         }
         
         new ArchetypeSelectionGui(player, false).show();
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int archetypeList(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack source = context.getSource();
         if(!source.isPlayer() || source.getPlayer() == null){
            source.sendFailure(Component.translatable("command.ancestralarchetypes.not_player_error"));
            return -1;
         }
         
         ServerPlayer player = context.getSource().getPlayerOrException();
         PlayerArchetypeData profile = profile(player);
         
         new ArchetypeSelectionGui(player, true).show();
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   
   public static int getDistribution(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack src = context.getSource();
         
         HashMap<SubArchetype, Integer> archetypeCounter = new HashMap<>();
         for(SubArchetype subarchetype : ArchetypeLookup.subArchetypes()){
            archetypeCounter.put(subarchetype, 0);
         }
         archetypeCounter.put(null, 0);
         
         for(PlayerArchetypeData profile : DataAccess.allPlayerDataFor(PlayerArchetypeData.KEY).values()){
            if(profile == null){
               log(1, "An error occurred loading a null profile");
            }else{
               SubArchetype subArchetype = profile.getSubArchetype();
               archetypeCounter.compute(subArchetype, (k, count) -> count + 1);
            }
         }
         
         StringBuilder masterString = new StringBuilder(Component.translatable("text.ancestralarchetypes.distribution_header").getString());
         src.sendSuccess(() -> Component.translatable("text.ancestralarchetypes.distribution_header"), false);
         archetypeCounter.forEach((subArchetype, integer) -> {
            int color = subArchetype == null ? 0xFFFFFF : subArchetype.getColor();
            MutableComponent name = subArchetype == null ? Component.translatable("text.ancestralarchetypes.none") : subArchetype.getName();
            Component text = Component.empty().withColor(color).append(name).append(Component.literal(" - ").append(Component.literal(String.format("%,d", integer))));
            src.sendSuccess(() -> text, false);
            masterString.append("\n").append(text.getString());
         });
         src.sendSuccess(() -> Component.translatable("text.ancestralarchetypes.dump_copy").withStyle(s -> s.withClickEvent(new ClickEvent.CopyToClipboard(masterString.toString()))), false);
         
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int getAllPlayerArchetypes(CommandContext<CommandSourceStack> context){
      try{
         CommandSourceStack src = context.getSource();
         
         log(0, Component.translatable("text.ancestralarchetypes.dump_init").getString());
         StringBuilder masterString = new StringBuilder(Component.translatable("text.ancestralarchetypes.dump_header").getString());
         
         DataAccess.allPlayerDataFor(PlayerArchetypeData.KEY).forEach((player, profile) -> {
            SubArchetype subArchetype = profile.getSubArchetype();
            Archetype archetype = profile.getArchetype();
            MutableComponent subName = subArchetype == null ? Component.translatable("text.ancestralarchetypes.none") : subArchetype.getName();
            MutableComponent name = archetype == null ? Component.translatable("text.ancestralarchetypes.none") : archetype.getName();
            String str = "\n" + Component.translatable("text.ancestralarchetypes.archetype_player_get", profile.getUsername(), subName, name).getString();
            masterString.append(str);
         });
         
         src.sendSuccess(() -> Component.translatable("text.ancestralarchetypes.dump_copy").withStyle(s -> s.withClickEvent(new ClickEvent.CopyToClipboard(masterString.toString()))), false);
         log(0, masterString.toString());
         
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int getPlayersOfArchetype(CommandContext<CommandSourceStack> context, String archetypeId){
      try{
         CommandSourceStack src = context.getSource();
         
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null && !archetypeId.equals("none")){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         MutableComponent subName = subArchetype == null ? Component.translatable("text.ancestralarchetypes.none") : subArchetype.getName();
         
         log(0, Component.translatable("text.ancestralarchetypes.type_dump_init", subName).getString());
         StringBuilder masterString = new StringBuilder(Component.translatable("text.ancestralarchetypes.dump_type_header", subName).getString());
         
         DataAccess.allPlayerDataFor(PlayerArchetypeData.KEY).forEach((player, profile) -> {
            SubArchetype playerArchetype = profile.getSubArchetype();
            if(playerArchetype == subArchetype){
               Archetype archetype = profile.getArchetype();
               MutableComponent name = archetype == null ? Component.translatable("text.ancestralarchetypes.none") : archetype.getName();
               String str = "\n" + Component.translatable("text.ancestralarchetypes.archetype_player_get", profile.getUsername(), subName, name).getString();
               masterString.append(str);
            }
         });
         
         src.sendSuccess(() -> Component.translatable("text.ancestralarchetypes.dump_copy").withStyle(s -> s.withClickEvent(new ClickEvent.CopyToClipboard(masterString.toString()))), false);
         log(0, masterString.toString());
         
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int getArchetype(CommandContext<CommandSourceStack> context, String target){
      try{
         CommandSourceStack source = context.getSource();
         MinecraftServer server = source.getServer();
         PlayerList manger = server.getPlayerList();
         ServerPlayer player = manger.getPlayerByName(target);
         
         PlayerArchetypeData profile = DataAccess.allPlayerDataFor(PlayerArchetypeData.KEY).values().stream().filter(data ->
               data.getUsername().toLowerCase(Locale.ROOT).equals(target.toLowerCase(Locale.ROOT)) || data.getPlayerID().toString().equalsIgnoreCase(target)
         ).findAny().orElse(null);
         
         if(profile == null){
            source.sendFailure(Component.translatable("text.ancestralarchetypes.no_player_found"));
            return 0;
         }
         
         SubArchetype subArchetype = profile.getSubArchetype();
         Archetype archetype = profile.getArchetype();
         MutableComponent subName = subArchetype == null ? Component.translatable("text.ancestralarchetypes.none") : subArchetype.getName();
         MutableComponent name = archetype == null ? Component.translatable("text.ancestralarchetypes.none") : archetype.getName();
         int color = subArchetype == null ? 0xFFFFFF : subArchetype.getColor();
         source.sendSuccess(() -> Component.translatable("text.ancestralarchetypes.archetype_player_get", profile.getUsername(), subName, name).withColor(color), false);
         
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int setArchetypeEnabled(CommandContext<CommandSourceStack> context, String archetypeId, boolean enabled){
      try{
         CommandSourceStack src = context.getSource();
         
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         MutableComponent subName = subArchetype.getName();
         int reverted = ArchetypeServerData.setEnabled(src.getServer(), subArchetype, enabled);
         if(reverted < 0){
            src.sendFailure(Component.translatable(enabled ? "command.ancestralarchetypes.archetype_already_enabled" : "command.ancestralarchetypes.archetype_already_disabled", subName));
            return 0;
         }
         if(enabled){
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_enabled", subName).withStyle(ChatFormatting.AQUA), true);
         }else{
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_disabled_succ", subName, reverted).withStyle(ChatFormatting.AQUA), true);
         }
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int resetAbilities(CommandContext<CommandSourceStack> context, String archetypeId){
      try{
         CommandSourceStack src = context.getSource();
         
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         // A custom archetype's defaults are whatever it had when created or last loaded, so a reset isn't meaningful
         if(!subArchetype.isBuiltIn()){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_custom_reset", subArchetype.getName()));
            return 0;
         }
         MutableComponent subName = subArchetype.getName();
         ArchetypeServerData.resetAbilities(src.getServer(), subArchetype);
         src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.reset_abilities", subName), true);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int addAbility(CommandContext<CommandSourceStack> context, String archetypeId, String abilityId){
      try{
         CommandSourceStack src = context.getSource();
         
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
         if(ability == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_ability", abilityId));
            return 0;
         }
         MutableComponent subName = subArchetype.getName();
         MutableComponent abilityName = ability.getName();
         boolean succ = ArchetypeServerData.addAbility(src.getServer(), subArchetype, ability);
         if(succ){
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.add_ability_succ", abilityName, subName), true);
            return 1;
         }else{
            src.sendFailure(Component.translatable("command.ancestralarchetypes.add_ability_fail", abilityName, subName));
            return 0;
         }
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   public static int removeAbility(CommandContext<CommandSourceStack> context, String archetypeId, String abilityId){
      try{
         CommandSourceStack src = context.getSource();
         
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(abilityId));
         if(ability == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_ability", abilityId));
            return 0;
         }
         MutableComponent subName = subArchetype.getName();
         MutableComponent abilityName = ability.getName();
         boolean succ = ArchetypeServerData.removeAbility(src.getServer(), subArchetype, ability);
         if(succ){
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.remove_ability_succ", abilityName, subName), true);
            return 1;
         }else{
            src.sendFailure(Component.translatable("command.ancestralarchetypes.remove_ability_fail", abilityName, subName));
            return 0;
         }
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }

   public static CompletableFuture<Suggestions> getArchetypeConfigSuggestions(SuggestionsBuilder builder, String archetypeId){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
      Set<String> names = new TreeSet<>();
      if(subArchetype != null){
         subArchetype.getRawAbilities().forEach(ability -> Arrays.stream(ability.reliantConfigs()).forEach(setting -> names.add(setting.getName())));
         names.addAll(subArchetype.getAdminConfigs().keySet());
         names.addAll(subArchetype.getDefaultConfigs().keySet());
      }
      if(names.isEmpty()) names.addAll(ArchetypeConfig.overridableSettings().keySet());
      names.stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }

   public static CompletableFuture<Suggestions> getArchetypeConfigValueSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder, String configName){
      if("reset".startsWith(builder.getRemaining().toLowerCase(Locale.ROOT))) builder.suggest("reset");
      IConfigSetting<?> setting = ArchetypeConfig.getOverridable(configName);
      if(setting == null) return builder.buildFuture();
      return setting.makeConfigValue().getSuggestions(context, builder);
   }

   private static IConfigSetting<?> findArchetypeConfig(CommandSourceStack src, String configName){
      IConfigSetting<?> setting = ArchetypeConfig.getOverridable(configName);
      if(setting == null){
         boolean global = CONFIG.getValue(configName) != null;
         src.sendFailure(Component.translatable(global ? "command.ancestralarchetypes.config_not_per_archetype" : "command.ancestralarchetypes.invalid_config", configName));
      }
      return setting;
   }

   private static MutableComponent archetypeConfigLine(SubArchetype subArchetype, IConfigSetting<?> setting){
      String name = setting.getName();
      String source = subArchetype.getAdminConfigs().containsKey(name) ? "admin" : subArchetype.getDefaultConfigs().containsKey(name) ? "archetype_default" : "global";
      return Component.translatable("command.ancestralarchetypes.archetype_config_value",
            Component.literal(name).withStyle(ChatFormatting.AQUA),
            subArchetype.getName(),
            Component.literal(ArchetypeConfig.format(ArchetypeConfig.get(subArchetype, setting))).withStyle(ChatFormatting.GOLD),
            Component.translatable("text.ancestralarchetypes.config_source." + source).withStyle(ChatFormatting.GRAY));
   }

   public static int getArchetypeConfigs(CommandContext<CommandSourceStack> context, String archetypeId){
      try{
         CommandSourceStack src = context.getSource();
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         Set<String> names = new TreeSet<>(subArchetype.getDefaultConfigs().keySet());
         names.addAll(subArchetype.getAdminConfigs().keySet());
         if(names.isEmpty()){
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_config_none", subArchetype.getName()), false);
            return 0;
         }
         src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_config_header", subArchetype.getName()), false);
         for(String name : names){
            IConfigSetting<?> setting = ArchetypeConfig.getOverridable(name);
            if(setting != null) src.sendSuccess(() -> archetypeConfigLine(subArchetype, setting), false);
         }
         return names.size();
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }

   public static int getArchetypeConfig(CommandContext<CommandSourceStack> context, String archetypeId, String configName){
      try{
         CommandSourceStack src = context.getSource();
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         IConfigSetting<?> setting = findArchetypeConfig(src, configName);
         if(setting == null) return 0;
         src.sendSuccess(() -> archetypeConfigLine(subArchetype, setting), false);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   public static int setArchetypeConfig(CommandContext<CommandSourceStack> context, String archetypeId, String configName, String input){
      try{
         CommandSourceStack src = context.getSource();
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         IConfigSetting<?> setting = findArchetypeConfig(src, configName);
         if(setting == null) return 0;

         if(input.equalsIgnoreCase("reset")){
            if(!subArchetype.getAdminConfigs().containsKey(setting.getName())){
               src.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_config_not_set", subArchetype.getName(), setting.getName()));
               return 0;
            }
            ArchetypeServerData.setConfig(subArchetype, setting, null);
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_config_reset").withStyle(ChatFormatting.AQUA).append(" ").append(archetypeConfigLine(subArchetype, setting)), true);
            logCommandSuccess(context);
            return 1;
         }

         Object value;
         try{
            value = ArchetypeConfig.parse(setting, input);
         }catch(CommandSyntaxException e){
            src.sendFailure(ComponentUtils.fromMessage(e.getRawMessage()));
            return 0;
         }catch(IllegalArgumentException e){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.config_invalid_value", input, setting.getName()));
            return 0;
         }
         if(!((ConfigValue) setting.makeConfigValue()).validate(value, context)) return 0;
         ArchetypeServerData.setConfig(subArchetype, setting, value);
         src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_config_set").withStyle(ChatFormatting.AQUA).append(" ").append(archetypeConfigLine(subArchetype, setting)), true);
         logCommandSuccess(context);
         return 1;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }

   public static int resetArchetypeConfigs(CommandContext<CommandSourceStack> context, String archetypeId){
      try{
         CommandSourceStack src = context.getSource();
         if(archetypeId.equalsIgnoreCase("all")){
            int count = 0;
            for(SubArchetype subArchetype : ArchetypeLookup.subArchetypes()){
               if(ArchetypeServerData.resetConfigs(subArchetype)) count++;
            }
            int finalCount = count;
            src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_configs_reset_all", finalCount).withStyle(ChatFormatting.AQUA), true);
            logCommandSuccess(context);
            return count;
         }
         SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
         if(subArchetype == null){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
            return 0;
         }
         int count = subArchetype.getAdminConfigs().size();
         if(!ArchetypeServerData.resetConfigs(subArchetype)){
            src.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_configs_reset_none", subArchetype.getName()));
            return 0;
         }
         src.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_configs_reset", count, subArchetype.getName()).withStyle(ChatFormatting.AQUA), true);
         logCommandSuccess(context);
         return count;
      }catch(Exception e){
         log(2, e.toString());
         return -1;
      }
   }
   
   private static final List<String> COLOR_NAMES = List.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white");

   @FunctionalInterface
   public interface Edit<T> {
      boolean apply(T target) throws CommandSyntaxException;
   }
   
   public static CompletableFuture<Suggestions> suggestClasses(SuggestionsBuilder builder, Predicate<Archetype> filter){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      ArchetypeLookup.archetypes().stream().filter(filter).map(Archetype::id).filter(id -> id.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }

   public static CompletableFuture<Suggestions> suggestColors(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      COLOR_NAMES.stream().filter(name -> name.startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }

   // Accepts #RRGGBB, RRGGBB or a chat color name such as gold
   public static Integer parseColor(CommandContext<CommandSourceStack> context){
      String input = getString(context, "color").trim();
      String normalized = input.matches("[0-9a-fA-F]{6}") ? "#" + input : input;
      Optional<TextColor> color = TextColor.parseColor(normalized.toLowerCase(Locale.ROOT)).result();
      if(color.isEmpty()){
         context.getSource().sendFailure(Component.translatable("command.ancestralarchetypes.invalid_color", input));
         return null;
      }
      return color.get().getValue();
   }

   private static ItemStackTemplate displayItem(CommandContext<CommandSourceStack> context, boolean hand) throws CommandSyntaxException{
      ItemStack stack = hand ? context.getSource().getPlayerOrException().getMainHandItem() : ItemArgument.getItem(context, "item").createItemStack(1);
      if(stack.isEmpty()){
         context.getSource().sendFailure(Component.translatable("command.ancestralarchetypes.invalid_display_item"));
         return null;
      }
      return ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1));
   }

   private static boolean checkNewId(CommandSourceStack source, String id){
      String error = ArchetypeLookup.idError(id);
      if(error != null) source.sendFailure(Component.translatable(error, id));
      return error == null;
   }

   public static Archetype findClass(CommandSourceStack source, String classId){
      Archetype archetype = ArchetypeLookup.getArchetype(classId);
      if(archetype == null) source.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_class", classId));
      return archetype;
   }

   private static SubArchetype findArchetype(CommandSourceStack source, String archetypeId){
      SubArchetype subArchetype = ArchetypeLookup.getSubArchetype(archetypeId);
      if(subArchetype == null) source.sendFailure(Component.translatable("command.ancestralarchetypes.invalid_archetype", archetypeId));
      return subArchetype;
   }

   private static MutableComponent field(String field){
      return Component.translatable("text.ancestralarchetypes.field." + field);
   }

   public static int openEditor(CommandContext<CommandSourceStack> context, Consumer<ServerPlayer> opener) throws CommandSyntaxException{
      opener.accept(context.getSource().getPlayerOrException());
      logCommandSuccess(context);
      return 1;
   }

   public static int editClass(CommandContext<CommandSourceStack> context) throws CommandSyntaxException{
      ServerPlayer player = context.getSource().getPlayerOrException();
      Archetype archetype = findClass(context.getSource(), getString(context, "class_id"));
      if(archetype == null) return 0;
      ArchetypeEditorGui.editClass(player, archetype);
      logCommandSuccess(context);
      return 1;
   }

   public static int editArchetype(CommandContext<CommandSourceStack> context) throws CommandSyntaxException{
      ServerPlayer player = context.getSource().getPlayerOrException();
      SubArchetype subArchetype = findArchetype(context.getSource(), getString(context, "archetype_id"));
      if(subArchetype == null) return 0;
      ArchetypeEditorGui.editArchetype(player, subArchetype);
      logCommandSuccess(context);
      return 1;
   }

   public static int createClass(CommandContext<CommandSourceStack> context, boolean hand) throws CommandSyntaxException{
      CommandSourceStack source = context.getSource();
      String id = getString(context, "class_id");
      if(!checkNewId(source, id)) return 0;
      if(ArchetypeLookup.getArchetype(id) != null){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.class_exists", id));
         return 0;
      }
      Integer color = parseColor(context);
      if(color == null) return 0;
      ItemStackTemplate item = displayItem(context, hand);
      if(item == null) return 0;

      Archetype archetype = new Archetype(id, false, ComponentArgument.getRawComponent(context, "name"), Component.empty(), item, color);
      if(!ArchetypeServerData.createClass(archetype)){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.class_exists", id));
         return 0;
      }
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.class_created", archetype.getName().withColor(archetype.color()), id).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int modifyClass(CommandContext<CommandSourceStack> context, String fieldName, Edit<Archetype> edit) throws CommandSyntaxException{
      CommandSourceStack source = context.getSource();
      Archetype archetype = findClass(source, getString(context, "class_id"));
      if(archetype == null || !edit.apply(archetype)) return 0;
      ArchetypeServerData.edited();
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.class_modified", field(fieldName), archetype.getName().withColor(archetype.color())).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int modifyClassItem(CommandContext<CommandSourceStack> context, boolean hand) throws CommandSyntaxException{
      ItemStackTemplate item = displayItem(context, hand);
      if(item == null) return 0;
      return modifyClass(context, "display_item", archetype -> {
         archetype.setDisplayItem(item);
         return true;
      });
   }

   public static int deleteClass(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      Archetype archetype = findClass(source, getString(context, "class_id"));
      if(archetype == null) return 0;
      MutableComponent name = archetype.getName().withColor(archetype.color());
      if(archetype.isBuiltIn()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.class_builtin_delete", name));
         return 0;
      }
      List<SubArchetype> members = ArchetypeLookup.subArchetypesOf(archetype);
      if(!members.isEmpty()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.class_not_empty", name,
               ComponentUtils.formatList(members, sub -> Component.literal(sub.getId()))));
         return 0;
      }
      if(!ArchetypeServerData.deleteClass(archetype)) return 0;
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.class_deleted", name).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int resetClass(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      Archetype archetype = findClass(source, getString(context, "class_id"));
      if(archetype == null) return 0;
      if(!archetype.isBuiltIn()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.class_custom_reset", archetype.getName()));
         return 0;
      }
      if(!archetype.isModified()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.nothing_to_reset", archetype.getName()));
         return 0;
      }
      ArchetypeServerData.resetToDefaults(archetype);
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.class_reset", archetype.getName().withColor(archetype.color())).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int createArchetype(CommandContext<CommandSourceStack> context, boolean hand, EntityType<?> entityType) throws CommandSyntaxException{
      CommandSourceStack source = context.getSource();
      String id = getString(context, "archetype_id");
      if(!checkNewId(source, id)) return 0;
      if(ArchetypeLookup.getSubArchetype(id) != null){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_exists", id));
         return 0;
      }
      Archetype archetype = findClass(source, getString(context, "class_id"));
      if(archetype == null) return 0;
      Integer color = parseColor(context);
      if(color == null) return 0;
      ItemStackTemplate item = displayItem(context, hand);
      if(item == null) return 0;

      SubArchetype subArchetype = new SubArchetype(id, false, ComponentArgument.getRawComponent(context, "name"), Component.empty(),
            entityType, item, color, archetype, List.of());
      if(!ArchetypeServerData.createArchetype(subArchetype)){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_exists", id));
         return 0;
      }
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_created",
            subArchetype.getName().withColor(subArchetype.getColor()), archetype.getName().withColor(archetype.color()), id).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int modifyArchetype(CommandContext<CommandSourceStack> context, String fieldName, Edit<SubArchetype> edit) throws CommandSyntaxException{
      CommandSourceStack source = context.getSource();
      SubArchetype subArchetype = findArchetype(source, getString(context, "archetype_id"));
      if(subArchetype == null || !edit.apply(subArchetype)) return 0;
      ArchetypeServerData.edited();
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_modified", field(fieldName), subArchetype.getName().withColor(subArchetype.getColor())).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int modifyArchetypeItem(CommandContext<CommandSourceStack> context, boolean hand) throws CommandSyntaxException{
      ItemStackTemplate item = displayItem(context, hand);
      if(item == null) return 0;
      return modifyArchetype(context, "display_item", sub -> {
         sub.setDisplayItem(item);
         return true;
      });
   }

   public static int deleteArchetype(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      SubArchetype subArchetype = findArchetype(source, getString(context, "archetype_id"));
      if(subArchetype == null) return 0;
      MutableComponent name = subArchetype.getName().withColor(subArchetype.getColor());
      if(subArchetype.isBuiltIn()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_builtin_delete", name));
         return 0;
      }
      int reverted = ArchetypeServerData.deleteArchetype(source.getServer(), subArchetype);
      if(reverted < 0) return 0;
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_deleted", name, reverted).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static int resetArchetype(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      SubArchetype subArchetype = findArchetype(source, getString(context, "archetype_id"));
      if(subArchetype == null) return 0;
      if(!subArchetype.isBuiltIn()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.archetype_custom_reset", subArchetype.getName()));
         return 0;
      }
      if(!subArchetype.hasEdits()){
         source.sendFailure(Component.translatable("command.ancestralarchetypes.nothing_to_reset", subArchetype.getName()));
         return 0;
      }
      ArchetypeServerData.resetToDefaults(source.getServer(), subArchetype);
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.archetype_reset", subArchetype.getName().withColor(subArchetype.getColor())).withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   public static CompletableFuture<Suggestions> suggestImportFiles(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      ArchetypeServerData.exportFiles().stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(start)).forEach(builder::suggest);
      return builder.buildFuture();
   }

   public static int exportClass(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      Archetype archetype = findClass(source, getString(context, "class_id"));
      if(archetype == null) return 0;
      return export(context, "class-" + archetype.id(), ArchetypeServerData.exportClass(source.getServer(), archetype), archetype.getName().withColor(archetype.color()));
   }

   public static int exportArchetype(CommandContext<CommandSourceStack> context){
      CommandSourceStack source = context.getSource();
      SubArchetype subArchetype = findArchetype(source, getString(context, "archetype_id"));
      if(subArchetype == null) return 0;
      return export(context, "archetype-" + subArchetype.getId(), ArchetypeServerData.exportArchetype(source.getServer(), subArchetype), subArchetype.getName().withColor(subArchetype.getColor()));
   }

   public static int exportAll(CommandContext<CommandSourceStack> context){
      return export(context, ArchetypeServerData.freeExportName("setup-" + timestamp()), ArchetypeServerData.exportSetup(context.getSource().getServer()), Component.translatable("text.ancestralarchetypes.data.setup"));
   }

   private static int export(CommandContext<CommandSourceStack> context, String fileName, JsonObject json, Component exported){
      CommandSourceStack source = context.getSource();
      try{
         ArchetypeServerData.writeExport(fileName, json);
      }catch(IOException e){
         log(2, "Failed to write archetype export " + fileName + ": " + e);
         source.sendFailure(Component.translatable("command.ancestralarchetypes.export_failed", exported, String.valueOf(e.getMessage())));
         return 0;
      }
      String share = ArchetypeServerData.shareString(json);
      MutableComponent copy = Component.translatable("command.ancestralarchetypes.export_copy").withStyle(style -> style
            .withColor(ChatFormatting.GREEN).withUnderlined(true)
            .withClickEvent(new ClickEvent.CopyToClipboard(share))
            .withHoverEvent(new HoverEvent.ShowText(Component.translatable("command.ancestralarchetypes.export_copy_hover", share.length()))));
      source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.exported", exported, fileName + ".json", copy).withStyle(ChatFormatting.AQUA), false);
      if(source.getPlayer() == null) source.sendSuccess(() -> Component.literal(share), false);
      logCommandSuccess(context);
      return 1;
   }

   public static int importClass(CommandContext<CommandSourceStack> context, boolean overwrite){
      return importData(context, (server, json, notes) -> {
         Archetype archetype = ArchetypeServerData.importClass(server, json, overwrite, notes);
         return Component.translatable("command.ancestralarchetypes.class_imported", archetype.getName().withColor(archetype.color()), archetype.id());
      });
   }

   public static int importArchetype(CommandContext<CommandSourceStack> context, boolean overwrite){
      return importData(context, (server, json, notes) -> {
         SubArchetype subArchetype = ArchetypeServerData.importArchetype(server, json, overwrite, notes);
         return Component.translatable("command.ancestralarchetypes.archetype_imported", subArchetype.getName().withColor(subArchetype.getColor()), subArchetype.getId());
      });
   }

   public static int importAll(CommandContext<CommandSourceStack> context){
      return importData(context, (server, json, notes) -> {
         String backup = ArchetypeServerData.freeExportName("setup-backup-" + timestamp());
         try{
            ArchetypeServerData.writeExport(backup, ArchetypeServerData.exportSetup(server));
         }catch(IOException e){
            log(2, "Failed to back up the archetype setup before an import: " + e);
            throw new ArchetypeServerData.ImportException(Component.translatable("command.ancestralarchetypes.import_backup_failed", String.valueOf(e.getMessage())));
         }
         int reverted = ArchetypeServerData.importSetup(server, json, notes);
         return Component.translatable("command.ancestralarchetypes.setup_imported", backup + ".json", reverted);
      });
   }

   private interface Importer {
      Component run(MinecraftServer server, JsonObject json, Consumer<Component> notes);
   }

   private static final int MAX_IMPORT_NOTES = 8;

   private static int importData(CommandContext<CommandSourceStack> context, Importer importer){
      CommandSourceStack source = context.getSource();
      List<Component> notes = new ArrayList<>();
      Component result;
      try{
         JsonObject json = ArchetypeServerData.readImport(getString(context, "source"));
         result = importer.run(source.getServer(), json, notes::add);
      }catch(ArchetypeServerData.ImportException e){
         sendNotes(source, notes);
         source.sendFailure(Component.translatable("command.ancestralarchetypes.import_failed", e.text()));
         return 0;
      }
      sendNotes(source, notes);
      source.sendSuccess(() -> result.copy().withStyle(ChatFormatting.AQUA), true);
      logCommandSuccess(context);
      return 1;
   }

   private static void sendNotes(CommandSourceStack source, List<Component> notes){
      for(int i = 0; i < notes.size(); i++){
         Component note = notes.get(i);
         log(1, "[Import] " + note.getString());
         if(i < MAX_IMPORT_NOTES) source.sendSuccess(() -> note.copy().withStyle(ChatFormatting.YELLOW), false);
      }
      if(notes.size() > MAX_IMPORT_NOTES){
         int more = notes.size() - MAX_IMPORT_NOTES;
         source.sendSuccess(() -> Component.translatable("command.ancestralarchetypes.import_more_notes", more).withStyle(ChatFormatting.YELLOW), false);
      }
   }

   private static String timestamp(){
      return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
   }
}
