package net.borisshoes.ancestralarchetypes.callbacks;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.borisshoes.ancestralarchetypes.AncestralArchetypes;
import net.borisshoes.ancestralarchetypes.Archetype;
import net.borisshoes.ancestralarchetypes.gui.ArchetypeEditorGui;
import net.borisshoes.ancestralarchetypes.ArchetypeCommands;
import net.borisshoes.ancestralarchetypes.SubArchetype;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ComponentArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.equine.Variant;

import java.util.Locale;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.DEV_MODE;
import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.MOD_ID;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.arguments.EntityArgument.getPlayers;
import static net.minecraft.commands.arguments.EntityArgument.players;

public class CommandRegisterCallback {
   public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandRegistryAccess, Commands.CommandSelection registrationEnvironment){
      dispatcher.register(literal("archetypes")
            .then(literal("setArchetype").requires(Permissions.require(MOD_ID + ".setarchetype", PermissionLevel.GAMEMASTERS))
                  .then(argument("targets", players()).then(argument("archetype_id", word()).suggests(ArchetypeCommands::getEnabledSubArchetypeSuggestions)
                        .executes(context -> ArchetypeCommands.setSubArchetype(context, getPlayers(context, "targets"), getString(context, "archetype_id"))))))
            .then(literal("addChanges").requires(Permissions.require(MOD_ID + ".addchanges", PermissionLevel.GAMEMASTERS))
                  .then(argument("targets", players()).then(argument("changes", integer())
                        .executes(context -> ArchetypeCommands.addChanges(context, getPlayers(context, "targets"), getInteger(context, "changes"))))))
            .then(literal("resetCooldowns").requires(Permissions.require(MOD_ID + ".resetcooldowns", PermissionLevel.GAMEMASTERS)).executes(ArchetypeCommands::resetAbilityCooldowns)
                  .then(argument("targets", players()).executes(context -> ArchetypeCommands.resetAbilityCooldowns(context, getPlayers(context, "targets")))))
            .then(literal("setGliderColor").requires(Permissions.require(MOD_ID + ".setglidercolor", PermissionLevel.ALL))
                  .then(argument("color", word()).executes(context -> ArchetypeCommands.setGliderColor(context, getString(context, "color"), ""))
                        .then(argument("trim_color", word()).suggests(ArchetypeCommands::getTrimSuggestions)
                              .executes(context -> ArchetypeCommands.setGliderColor(context, getString(context, "color"), getString(context, "trim_color"))))))
            .then(literal("setHelmetColor").requires(Permissions.require(MOD_ID + ".sethelmetcolor", PermissionLevel.ALL))
                  .then(argument("color", word()).executes(context -> ArchetypeCommands.setHelmetColor(context, getString(context, "color"), ""))
                        .then(argument("trim_color", word()).suggests(ArchetypeCommands::getTrimSuggestions)
                              .executes(context -> ArchetypeCommands.setHelmetColor(context, getString(context, "color"), getString(context, "trim_color"))))))
            .then(literal("setMountName").requires(Permissions.require(MOD_ID + ".setmountname", PermissionLevel.ALL))
                  .executes(context -> ArchetypeCommands.setMountName(context, null))
                  .then(argument("name", greedyString()).executes(context -> ArchetypeCommands.setMountName(context, getString(context, "name")))))
            .then(literal("setHorseVariant").requires(Permissions.require(MOD_ID + ".sethorsevariant", PermissionLevel.ALL))
                  .then(argument("color", word()).suggests((context, builder) -> ArchetypeCommands.getEnumSuggestions(context, builder, Variant.class))
                        .then(argument("markings", word()).suggests((context, builder) -> ArchetypeCommands.getEnumSuggestions(context, builder, Markings.class))
                              .executes(context -> ArchetypeCommands.setHorseVariant(context, getString(context, "color"), getString(context, "markings"))))))
            .then(literal("items").requires(Permissions.require(MOD_ID + ".items", PermissionLevel.ALL)).executes(ArchetypeCommands::getItems))
            .then(literal("toggleReminders").requires(Permissions.require(MOD_ID + ".togglereminders", PermissionLevel.ALL)).executes(ArchetypeCommands::toggleReminders))
            .then(literal("toggleOxidationBar").requires(Permissions.require(MOD_ID + ".toggleoxidationbar", PermissionLevel.ALL)).executes(ArchetypeCommands::toggleOxidationBar))
            .then(literal("changeArchetype").requires(Permissions.require(MOD_ID + ".changearchetype", PermissionLevel.ALL)).executes(ArchetypeCommands::changeArchetype))
            .then(literal("abilities").requires(Permissions.require(MOD_ID + ".abilities", PermissionLevel.ALL))
                  .executes(context -> ArchetypeCommands.getAbilities(context, null))
                  .then(argument("archetype_id", word()).suggests(ArchetypeCommands::getEnabledSubArchetypeSuggestions)
                        .executes(context -> ArchetypeCommands.getAbilities(context, getString(context, "archetype_id")))))
            .then(literal("list").requires(Permissions.require(MOD_ID + ".list", PermissionLevel.ALL)).executes(ArchetypeCommands::archetypeList))
            .then(literal("distribution").requires(Permissions.require(MOD_ID + ".distribution", PermissionLevel.GAMEMASTERS)).executes(ArchetypeCommands::getDistribution))
            .then(literal("getPlayersOfArchetype").requires(Permissions.require(MOD_ID + ".getplayersofarchetype", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests(ArchetypeCommands::getSubArchetypeSuggestions)
                        .executes(context -> ArchetypeCommands.getPlayersOfArchetype(context, getString(context, "archetype_id")))))
            .then(literal("getAllPlayerArchetypes").requires(Permissions.require(MOD_ID + ".getallplayerarchetypes", PermissionLevel.GAMEMASTERS)).executes(ArchetypeCommands::getAllPlayerArchetypes))
            .then(literal("getArchetype").requires(Permissions.require(MOD_ID + ".getarchetype", PermissionLevel.GAMEMASTERS))
                  .then(argument("target", word()).suggests(MinecraftUtils::getPlayerSuggestions)
                        .executes(context -> ArchetypeCommands.getArchetype(context, getString(context, "target")))))
            .then(literal("enableArchetype").requires(Permissions.require(MOD_ID + ".enablearchetype", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests((context, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> !sub.isEnabled(), false))
                        .executes(context -> ArchetypeCommands.setArchetypeEnabled(context, getString(context, "archetype_id"), true))))
            .then(literal("disableArchetype").requires(Permissions.require(MOD_ID + ".disablearchetype", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests((context, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, SubArchetype::isEnabled, false))
                        .executes(context -> ArchetypeCommands.setArchetypeEnabled(context, getString(context, "archetype_id"), false))))
            .then(literal("resetArchetypeAbilities").requires(Permissions.require(MOD_ID + ".resetarchetypeabilities", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests((context, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, SubArchetype::isBuiltIn, false))
                        .executes(context -> ArchetypeCommands.resetAbilities(context, getString(context, "archetype_id")))))
            .then(literal("addArchetypeAbility").requires(Permissions.require(MOD_ID + ".addarchetypeability", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests(ArchetypeCommands::getSubArchetypeSuggestions)
                        .then(argument("ability_id", word()).suggests((context, builder) -> ArchetypeCommands.getAbilitySuggestions(context, builder, getString(context, "archetype_id"), true, true))
                              .executes(context -> ArchetypeCommands.addAbility(context, getString(context, "archetype_id"), getString(context, "ability_id"))))))
            .then(literal("removeArchetypeAbility").requires(Permissions.require(MOD_ID + ".removearchetypeability", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests(ArchetypeCommands::getSubArchetypeSuggestions)
                        .then(argument("ability_id", word()).suggests((context, builder) -> ArchetypeCommands.getAbilitySuggestions(context, builder, getString(context, "archetype_id"), true, false))
                              .executes(context -> ArchetypeCommands.removeAbility(context, getString(context, "archetype_id"), getString(context, "ability_id"))))))
            .then(literal("customClass").requires(Permissions.require(MOD_ID + ".customclass", PermissionLevel.GAMEMASTERS))
                  .then(literal("create").executes(ctx -> ArchetypeCommands.openEditor(ctx, ArchetypeEditorGui::createClass))
                        .then(argument("class_id", word())
                              .then(argument("name", ComponentArgument.textComponent(commandRegistryAccess))
                                    .then(argument("color", string()).suggests(ArchetypeCommands::suggestColors)
                                          .then(argument("item", ItemArgument.item(commandRegistryAccess)).executes(ctx -> ArchetypeCommands.createClass(ctx, false)))
                                          .then(literal("hand").executes(ctx -> ArchetypeCommands.createClass(ctx, true)))))))
                  .then(literal("modify").executes(ctx -> ArchetypeCommands.openEditor(ctx, ArchetypeEditorGui::pickClassToEdit))
                        .then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, archetype -> true))
                              .executes(ArchetypeCommands::editClass)
                              .then(literal("name").then(argument("name", ComponentArgument.textComponent(commandRegistryAccess))
                                    .executes(ctx -> ArchetypeCommands.modifyClass(ctx, "name", archetype -> {
                                       archetype.setName(ComponentArgument.getRawComponent(ctx, "name"));
                                       return true;
                                    }))))
                              .then(literal("description").then(argument("description", ComponentArgument.textComponent(commandRegistryAccess))
                                    .executes(ctx -> ArchetypeCommands.modifyClass(ctx, "description", archetype -> {
                                       archetype.setDescription(ComponentArgument.getRawComponent(ctx, "description"));
                                       return true;
                                    }))))
                              .then(literal("color").then(argument("color", string()).suggests(ArchetypeCommands::suggestColors)
                                    .executes(ctx -> ArchetypeCommands.modifyClass(ctx, "color", archetype -> {
                                       Integer color = ArchetypeCommands.parseColor(ctx);
                                       if(color == null) return false;
                                       archetype.setColor(color);
                                       return true;
                                    }))))
                              .then(literal("item")
                                    .then(argument("item", ItemArgument.item(commandRegistryAccess)).executes(ctx -> ArchetypeCommands.modifyClassItem(ctx, false)))
                                    .then(literal("hand").executes(ctx -> ArchetypeCommands.modifyClassItem(ctx, true))))))
                  .then(literal("delete")
                        .then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, archetype -> !archetype.isBuiltIn()))
                              .executes(ArchetypeCommands::deleteClass)))
                  .then(literal("reset")
                        .then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, Archetype::isBuiltIn))
                              .executes(ArchetypeCommands::resetClass)))
                  .then(literal("export")
                        .then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, archetype -> true))
                              .executes(ArchetypeCommands::exportClass)))
                  .then(literal("import")
                        .then(argument("source", word()).suggests(ArchetypeCommands::suggestImportFiles)
                              .executes(ctx -> ArchetypeCommands.importClass(ctx, false))
                              .then(literal("overwrite").executes(ctx -> ArchetypeCommands.importClass(ctx, true))))))
            .then(literal("customArchetype").requires(Permissions.require(MOD_ID + ".customarchetype", PermissionLevel.GAMEMASTERS))
                  .then(literal("create").executes(ctx -> ArchetypeCommands.openEditor(ctx, ArchetypeEditorGui::createArchetype))
                        .then(argument("archetype_id", word())
                              .then(argument("name", ComponentArgument.textComponent(commandRegistryAccess))
                                    .then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, archetype -> true))
                                          .then(argument("color", string()).suggests(ArchetypeCommands::suggestColors)
                                                .then(withEntityType(argument("item", ItemArgument.item(commandRegistryAccess)), commandRegistryAccess, false))
                                                .then(withEntityType(literal("hand"), commandRegistryAccess, true)))))))
                  .then(literal("modify").executes(ctx -> ArchetypeCommands.openEditor(ctx, ArchetypeEditorGui::pickArchetypeToEdit))
                        .then(argument("archetype_id", word()).suggests((ctx, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> true, false))
                              .executes(ArchetypeCommands::editArchetype)
                              .then(literal("name").then(argument("name", ComponentArgument.textComponent(commandRegistryAccess))
                                    .executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "name", sub -> {
                                       sub.setName(ComponentArgument.getRawComponent(ctx, "name"));
                                       return true;
                                    }))))
                              .then(literal("description").then(argument("description", ComponentArgument.textComponent(commandRegistryAccess))
                                    .executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "description", sub -> {
                                       sub.setDescription(ComponentArgument.getRawComponent(ctx, "description"));
                                       return true;
                                    }))))
                              .then(literal("color").then(argument("color", string()).suggests(ArchetypeCommands::suggestColors)
                                    .executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "color", sub -> {
                                       Integer color = ArchetypeCommands.parseColor(ctx);
                                       if(color == null) return false;
                                       sub.setColor(color);
                                       return true;
                                    }))))
                              .then(literal("item")
                                    .then(argument("item", ItemArgument.item(commandRegistryAccess)).executes(ctx -> ArchetypeCommands.modifyArchetypeItem(ctx, false)))
                                    .then(literal("hand").executes(ctx -> ArchetypeCommands.modifyArchetypeItem(ctx, true))))
                              .then(literal("class").then(argument("class_id", word()).suggests((ctx, builder) -> ArchetypeCommands.suggestClasses(builder, archetype -> true))
                                    .executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "class", sub -> {
                                       Archetype archetype = ArchetypeCommands.findClass(ctx.getSource(), getString(ctx, "class_id"));
                                       if(archetype == null) return false;
                                       sub.setArchetype(archetype);
                                       return true;
                                    }))))
                              .then(literal("entityType")
                                    .then(argument("entity_type", ResourceArgument.resource(commandRegistryAccess, Registries.ENTITY_TYPE))
                                          .executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "entity_type", sub -> {
                                             sub.setEntityType(ResourceArgument.getResource(ctx, "entity_type", Registries.ENTITY_TYPE).value());
                                             return true;
                                          })))
                                    .then(literal("none").executes(ctx -> ArchetypeCommands.modifyArchetype(ctx, "entity_type", sub -> {
                                       sub.setEntityType(null);
                                       return true;
                                    }))))))
                  .then(literal("delete")
                        .then(argument("archetype_id", word()).suggests((ctx, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> !sub.isBuiltIn(), false))
                              .executes(ArchetypeCommands::deleteArchetype)))
                  .then(literal("reset")
                        .then(argument("archetype_id", word()).suggests((ctx, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, SubArchetype::isBuiltIn, false))
                              .executes(ArchetypeCommands::resetArchetype)))
                  .then(literal("export")
                        .then(argument("archetype_id", word()).suggests((ctx, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> true, false))
                              .executes(ArchetypeCommands::exportArchetype)))
                  .then(literal("import")
                        .then(argument("source", word()).suggests(ArchetypeCommands::suggestImportFiles)
                              .executes(ctx -> ArchetypeCommands.importArchetype(ctx, false))
                              .then(literal("overwrite").executes(ctx -> ArchetypeCommands.importArchetype(ctx, true))))))
            .then(literal("exportAll").requires(Permissions.require(MOD_ID + ".exportall", PermissionLevel.GAMEMASTERS)).executes(ArchetypeCommands::exportAll))
            .then(literal("importAll").requires(Permissions.require(MOD_ID + ".importall", PermissionLevel.GAMEMASTERS))
                  .then(argument("source", word()).suggests(ArchetypeCommands::suggestImportFiles).executes(ArchetypeCommands::importAll)))
      );
      
      dispatcher.register(AncestralArchetypes.CONFIG.generateCommand("archetypes", "config"));
      dispatcher.register(literal("archetypes")
            .then(literal("config")
                  .then(argument("archetype_id", word()).requires(Permissions.require(MOD_ID + ".config.archetype", PermissionLevel.GAMEMASTERS))
                        .suggests((context, builder) -> ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> true, false))
                        .executes(context -> ArchetypeCommands.getArchetypeConfigs(context, getString(context, "archetype_id")))
                        .then(argument("config_name", word()).suggests((context, builder) -> ArchetypeCommands.getArchetypeConfigSuggestions(builder, getString(context, "archetype_id")))
                              .executes(context -> ArchetypeCommands.getArchetypeConfig(context, getString(context, "archetype_id"), getString(context, "config_name")))
                              .then(argument("value", word()).suggests((context, builder) -> ArchetypeCommands.getArchetypeConfigValueSuggestions(context, builder, getString(context, "config_name")))
                                    .executes(context -> ArchetypeCommands.setArchetypeConfig(context, getString(context, "archetype_id"), getString(context, "config_name"), getString(context, "value")))))))
            .then(literal("resetArchetypeConfigs").requires(Permissions.require(MOD_ID + ".resetarchetypeconfigs", PermissionLevel.GAMEMASTERS))
                  .then(argument("archetype_id", word()).suggests((context, builder) -> {
                           if("all".startsWith(builder.getRemaining().toLowerCase(Locale.ROOT))) builder.suggest("all");
                           return ArchetypeCommands.getSubArchetypeSuggestions(builder, sub -> !sub.getAdminConfigs().isEmpty(), false);
                        })
                        .executes(context -> ArchetypeCommands.resetArchetypeConfigs(context, getString(context, "archetype_id")))))
      );
      
      if(DEV_MODE){
         dispatcher.register(literal("archetypes")
               .then(literal("test").requires(Permissions.require(MOD_ID + ".test", PermissionLevel.GAMEMASTERS)).executes(ArchetypeCommands::test))
         );
      }
   }
   
   private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withEntityType(T node, CommandBuildContext context, boolean hand){
      return node.executes(ctx -> ArchetypeCommands.createArchetype(ctx, hand, null))
            .then(argument("entity_type", ResourceArgument.resource(context, Registries.ENTITY_TYPE))
                  .executes(ctx -> ArchetypeCommands.createArchetype(ctx, hand, ResourceArgument.getResource(ctx, "entity_type", Registries.ENTITY_TYPE).value())));
   }
}
